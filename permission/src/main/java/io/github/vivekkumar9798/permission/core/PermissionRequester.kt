package io.github.vivekkumar9798.permission.core

import android.content.Context
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.ui.PermissionUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Requests permissions from a ViewModel.
 *
 * A ViewModel cannot show the system dialog, because it has no Activity. Create the requester
 * in the ViewModel and call [request] from a coroutine. The screen calls [bind] (or
 * `BindPermissionRequester` in Compose), and runs the requests while it is started. A request
 * made while no screen is bound waits for one. A request that is running when the screen
 * rotates continues, and its result still reaches the ViewModel.
 *
 * ```
 * class ScanViewModel(app: Application) : AndroidViewModel(app) {
 *     val permissions = PermissionRequester(app, watched = listOf(Permission.CAMERA))
 *
 *     fun onScanClicked() = viewModelScope.launch {
 *         if (permissions.request(Permission.CAMERA).allGranted) startScanning()
 *     }
 * }
 *
 * // In the Activity or Fragment:
 * viewModel.permissions.bind(this)
 * ```
 *
 * Cancelling the calling coroutine, for example when the ViewModel is cleared, cancels the request.
 *
 * @param watched permissions whose status [statuses] keeps up to date.
 */
public class PermissionRequester @JvmOverloads constructor(
    context: Context,
    public val watched: List<Permission> = emptyList(),
) {
    private val appContext = context.applicationContext
    private val ids = AtomicLong()

    private val _statuses = MutableStateFlow(evaluate())

    /** The current status of each [watched] permission. Updated after each request and whenever a bound screen resumes. */
    public val statuses: StateFlow<Map<Permission, PermissionStatus>> = _statuses.asStateFlow()

    private val _pending = MutableStateFlow<List<Pending>>(emptyList())

    /** Requests waiting for, or being run by, a bound screen. Screens use this to run them; apps rarely need it. */
    public val pending: StateFlow<List<Pending>> = _pending.asStateFlow()

    public fun status(permission: Permission): PermissionStatus = VRPermission.getPermissionStatus(appContext, permission)

    /** Re-reads the status of the [watched] permissions. */
    public fun refresh() {
        _statuses.value = evaluate()
    }

    /** Requests the permissions and suspends until the request finishes. If no screen is bound, it first waits for one. */
    public suspend fun request(request: PermissionRequest): PermissionResult {
        val pending = Pending(ids.incrementAndGet(), request)
        _pending.update { it + pending }
        try {
            return pending.result.await()
        } finally {
            if (!pending.result.isCompleted) pending.cancel()
            _pending.update { list -> list.filterNot { it === pending } }
        }
    }

    public suspend fun request(
        permission: Permission,
        options: PermissionOptions = PermissionOptions.DEFAULT,
        tag: String? = null,
    ): PermissionResult = request(PermissionRequest(listOf(permission), options, tag))

    public suspend fun request(
        permissions: List<Permission>,
        options: PermissionOptions = PermissionOptions.DEFAULT,
        tag: String? = null,
    ): PermissionResult = request(PermissionRequest(permissions, options, tag))

    /** Runs this requester's requests with [activity] while it is started. Call it in `onCreate`. */
    @JvmOverloads
    public fun bind(activity: FragmentActivity, ui: PermissionUi? = null) {
        bind(activity, PermissionManager.from(activity), ui)
    }

    /** Runs this requester's requests with [fragment] while it is started. Call it in `onCreate` or `onViewCreated`. */
    @JvmOverloads
    public fun bind(fragment: Fragment, ui: PermissionUi? = null) {
        bind(fragment, PermissionManager.from(fragment), ui)
    }

    private fun bind(owner: LifecycleOwner, manager: PermissionManager, ui: PermissionUi?) {
        owner.lifecycle.addObserver(LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() })
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                _pending.collect { list ->
                    list.filter(Pending::claim).forEach { pending ->
                        pending.handle = manager.request(pending.request, ui) { pending.complete(it) }
                    }
                }
            }
        }
    }

    private fun evaluate(): Map<Permission, PermissionStatus> = VRPermission.getPermissionStatuses(appContext, watched)

    /** One request made with [request]. Screens [claim] it, run it, then [complete] it. */
    public inner class Pending internal constructor(
        /** Unique for the life of this requester. */
        public val id: Long,
        public val request: PermissionRequest,
    ) {
        internal val result = CompletableDeferred<PermissionResult>()
        private val claimed = AtomicBoolean(false)

        @Volatile
        internal var handle: PermissionRequestHandle? = null

        /** True while no screen has claimed it yet. */
        public val isWaiting: Boolean get() = !claimed.get()

        /** Marks it as running. Returns false if another screen already claimed it. */
        public fun claim(): Boolean = claimed.compareAndSet(false, true)

        /** Delivers the result to the ViewModel. Later calls are ignored. */
        public fun complete(result: PermissionResult) {
            if (this.result.complete(result)) refresh()
        }

        internal fun cancel() {
            handle?.cancel()
        }
    }
}
