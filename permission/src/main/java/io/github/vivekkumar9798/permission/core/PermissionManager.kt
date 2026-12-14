package io.github.vivekkumar9798.permission.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.engine.StatusEvaluator
import io.github.vivekkumar9798.permission.host.PermissionHostFragment
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.UnavailableReason
import io.github.vivekkumar9798.permission.platform.AndroidPermissionEnvironment
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionUi
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

public fun interface PermissionRequestHandle {
    public fun cancel()
}

public class PermissionManager private constructor(
    private val activity: FragmentActivity?,
    private val fragment: Fragment?,
) {
    public var ui: PermissionUi? = null

    private val context: Context? get() = fragment?.context ?: activity

    private val attached: Boolean get() = fragment?.isAdded ?: (activity?.isDestroyed == false)

    private val lifecycleOwner: LifecycleOwner get() = fragment ?: activity!!

    private val fragmentManager: FragmentManager get() = fragment?.childFragmentManager ?: activity!!.supportFragmentManager

    private val evaluator: StatusEvaluator?
        get() = context?.let { c -> StatusEvaluator(AndroidPermissionEnvironment(c) { fragment?.activity ?: activity }) }

    public fun request(
        request: PermissionRequest,
        ui: PermissionUi? = null,
        callback: (PermissionResult) -> Unit,
    ): PermissionRequestHandle {
        var cancelled = false
        var targetHost: PermissionHostFragment? = null
        var queued: PermissionHostFragment.Pending? = null
        onMain {
            if (cancelled) return@onMain
            val target = if (attached) findOrCreateHost() else null
            if (target == null) {
                VRPermission.log { VRPermissionStrings.Messages.requestAfterStateSaved(request) }
                callback(failedResult(request))
                return@onMain
            }
            this.ui?.let { target.defaultUi = it }
            val entry = PermissionHostFragment.Pending(request, callback, ui)
            targetHost = target
            queued = entry
            target.enqueue(entry)
        }
        return PermissionRequestHandle {
            onMain {
                cancelled = true
                val entry = queued ?: return@onMain
                targetHost?.cancel(entry)
            }
        }
    }

    @JvmOverloads
    public fun requestPermission(
        permission: Permission,
        options: PermissionOptions = PermissionOptions.DEFAULT,
        tag: String? = null,
        callback: (PermissionResult) -> Unit,
    ): PermissionRequestHandle = request(PermissionRequest(listOf(permission), options, tag), callback = callback)

    @JvmOverloads
    public fun requestMultiplePermissions(
        permissions: List<Permission>,
        options: PermissionOptions = PermissionOptions.DEFAULT,
        tag: String? = null,
        callback: (PermissionResult) -> Unit,
    ): PermissionRequestHandle = request(PermissionRequest(permissions, options, tag), callback = callback)

    public suspend fun awaitPermission(
        permission: Permission,
        options: PermissionOptions = PermissionOptions.DEFAULT,
    ): PermissionResult = await(PermissionRequest(listOf(permission), options))

    public suspend fun awaitPermissions(
        permissions: List<Permission>,
        options: PermissionOptions = PermissionOptions.DEFAULT,
    ): PermissionResult = await(PermissionRequest(permissions, options))

    public suspend fun await(request: PermissionRequest, ui: PermissionUi? = null): PermissionResult =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val handle = request(request, ui) { if (continuation.isActive) continuation.resume(it) }
                continuation.invokeOnCancellation { handle.cancel() }
            }
        }

    public fun checkPermission(permission: Permission): Boolean = getPermissionStatus(permission).isGranted

    public fun checkPermissions(permissions: List<Permission>): Boolean = permissions.all(::checkPermission)

    public fun getPermissionStatus(permission: Permission): PermissionStatus =
        evaluator?.evaluate(permission) ?: PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED)

    public fun getPermissionStatuses(permissions: List<Permission>): Map<Permission, PermissionStatus> {
        val e = evaluator ?: return permissions.associateWith { PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED) }
        return permissions.associateWith(e::evaluate)
    }

    public fun shouldShowRationale(permission: Permission): Boolean =
        (getPermissionStatus(permission) as? PermissionStatus.Denied)?.shouldShowRationale == true

    public fun openAppSettings(): Boolean = context?.let(VRPermission::openAppSettings) ?: false

    public fun openSettings(permission: Permission): Boolean = context?.let { VRPermission.openSettings(it, permission) } ?: false

    public fun setResultListener(listener: (PermissionResult) -> Unit) {
        if (!attached) return
        val host = findOrCreateHost() ?: return
        host.setResultListener(listener)
        lifecycleOwner.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) host.setResultListener(null)
        })
    }

    public fun observePermissionChanges(permissions: List<Permission>): Flow<Map<Permission, PermissionStatus>> = callbackFlow {
        val emit = { trySend(getPermissionStatuses(permissions)); Unit }
        emit()
        val lifecycle = lifecycleOwner.lifecycle
        if (lifecycle.currentState == Lifecycle.State.DESTROYED || !attached) {
            close()
            return@callbackFlow
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> emit()
                Lifecycle.Event.ON_DESTROY -> close()
                else -> Unit
            }
        }
        lifecycle.addObserver(lifecycleObserver)
        val host = findOrCreateHost()
        val resultObserver: (PermissionResult) -> Unit = { emit() }
        host?.addObserver(resultObserver)
        awaitClose {
            lifecycle.removeObserver(lifecycleObserver)
            host?.removeObserver(resultObserver)
        }
    }.flowOn(Dispatchers.Main.immediate).distinctUntilChanged()

    public fun observePermissionChanges(vararg permissions: Permission): Flow<Map<Permission, PermissionStatus>> =
        observePermissionChanges(permissions.toList())

    public fun observePermission(permission: Permission): Flow<PermissionStatus> =
        observePermissionChanges(listOf(permission)).map { it.getValue(permission) }.distinctUntilChanged()

    private fun findOrCreateHost(): PermissionHostFragment? {
        val manager = fragmentManager
        (manager.findFragmentByTag(PermissionHostFragment.TAG) as? PermissionHostFragment)?.let { return it }
        if (manager.isStateSaved || manager.isDestroyed) return null
        val host = PermissionHostFragment()
        manager.beginTransaction().add(host, PermissionHostFragment.TAG).commitNow()
        return host
    }

    private fun failedResult(request: PermissionRequest): PermissionResult {
        val e = evaluator
        val statuses = LinkedHashMap<Permission, PermissionStatus>()
        request.permissions.forEach { p ->
            val status = e?.evaluate(p) ?: PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED)
            statuses[p] = if (status.isUsable) status else PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED)
        }
        return PermissionResult(statuses, request.tag)
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else Handler(Looper.getMainLooper()).post(block)
    }

    public companion object {
        @JvmStatic
        public fun from(activity: FragmentActivity): PermissionManager = PermissionManager(activity, null)

        @JvmStatic
        public fun from(fragment: Fragment): PermissionManager = PermissionManager(null, fragment)
    }
}

public fun FragmentActivity.permissionManager(): PermissionManager = PermissionManager.from(this)

public fun Fragment.permissionManager(): PermissionManager = PermissionManager.from(this)
