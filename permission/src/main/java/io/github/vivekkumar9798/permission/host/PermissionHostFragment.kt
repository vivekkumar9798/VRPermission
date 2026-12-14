package io.github.vivekkumar9798.permission.host

import io.github.vivekkumar9798.permission.strings.BundleKeys
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.core.PermissionFlowController
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.platform.FlowBundles
import io.github.vivekkumar9798.permission.platform.PendingCallbacks
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PermissionUi
import io.github.vivekkumar9798.permission.ui.PromptCallback
import io.github.vivekkumar9798.permission.ui.PromptHandle
import java.util.UUID

public class PermissionHostFragment : Fragment(), PermissionFlowController.Host {
    internal class Pending(
        val request: PermissionRequest,
        var callback: ((PermissionResult) -> Unit)?,
        val ui: PermissionUi?,
        val id: String = UUID.randomUUID().toString(),
    )

    private val runtimeLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        controller?.onRuntimeResult(it)
    }

    private val settingsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        controller?.onSettingsReturned()
    }

    private var controller: PermissionFlowController? = null
    private val queue = ArrayDeque<Pending>()
    private var active: Pending? = null
    private val undelivered = ArrayList<PermissionResult>()
    private val observers = LinkedHashSet<(PermissionResult) -> Unit>()
    private var resultListener: ((PermissionResult) -> Unit)? = null
    private var promptHandle: PromptHandle? = null
    private var resumeOnStart = false
    internal var defaultUi: PermissionUi? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val flow = PermissionFlowController(requireContext(), { activity }, this)
        controller = flow
        if (savedInstanceState != null) {
            flow.restoreState(savedInstanceState.getBundle(KEY_FLOW))
            val activeId = savedInstanceState.getString(KEY_ACTIVE_ID) ?: UUID.randomUUID().toString()
            flow.currentRequest?.let { active = Pending(it, PendingCallbacks.take(activeId), null, activeId) }
            val ids = savedInstanceState.getStringArrayList(KEY_QUEUE_IDS).orEmpty()
            savedInstanceState.getParcelableArrayListCompat(KEY_QUEUE).forEachIndexed { index, bundle ->
                val request = FlowBundles.decodeRequest(bundle) ?: return@forEachIndexed
                val id = ids.getOrNull(index) ?: UUID.randomUUID().toString()
                queue.addLast(Pending(request, PendingCallbacks.take(id), null, id))
            }
            savedInstanceState.getParcelableArrayListCompat(KEY_UNDELIVERED)
                .mapNotNull(FlowBundles::decodeResult)
                .let(undelivered::addAll)
            resumeOnStart = true
        }
    }

    override fun onStart() {
        super.onStart()
        if (resumeOnStart) {
            resumeOnStart = false
            val flow = controller
            if (flow?.isActive == true) flow.resume() else active = null
        }
        startNextIfIdle()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        controller?.saveState()?.let { outState.putBundle(KEY_FLOW, it) }
        active?.let { outState.putString(KEY_ACTIVE_ID, it.id) }
        outState.putParcelableArrayList(KEY_QUEUE, ArrayList(queue.map { FlowBundles.encodeRequest(it.request) }))
        outState.putStringArrayList(KEY_QUEUE_IDS, ArrayList(queue.map { it.id }))
        outState.putParcelableArrayList(KEY_UNDELIVERED, ArrayList(undelivered.map(FlowBundles::encodeResult)))
    }

    override fun onDestroy() {
        promptHandle?.dismiss()
        promptHandle = null
        val flow = controller
        controller = null
        if (activity?.isChangingConfigurations == true) {
            active?.let { PendingCallbacks.park(it.id, it.callback) }
            queue.forEach { PendingCallbacks.park(it.id, it.callback) }
        } else if (!isStateSaved && flow != null) {
            val cancelled = flow.cancel()
            flow.dispose()
            val finished = active
            active = null
            val waiting = queue.toList()
            queue.clear()
            cancelled?.let { result -> finished?.callback?.invoke(result) }
            waiting.forEach { pending -> pending.callback?.invoke(currentResult(flow, pending.request)) }
        }
        observers.clear()
        resultListener = null
        super.onDestroy()
    }

    internal fun enqueue(pending: Pending) {
        queue.addLast(pending)
        startNextIfIdle()
    }

    internal fun cancel(pending: Pending) {
        pending.callback = null
        if (queue.remove(pending)) return
        if (active === pending) {
            active = null
            controller?.cancel()
            startNextIfIdle()
        }
    }

    internal fun addObserver(observer: (PermissionResult) -> Unit) {
        observers += observer
    }

    internal fun removeObserver(observer: (PermissionResult) -> Unit) {
        observers -= observer
    }

    internal fun setResultListener(listener: ((PermissionResult) -> Unit)?) {
        resultListener = listener
        if (listener != null && undelivered.isNotEmpty()) {
            val pending = undelivered.toList()
            undelivered.clear()
            pending.forEach(listener)
        }
    }

    private fun startNextIfIdle() {
        val flow = controller ?: return
        if (active != null || flow.isBusy || resumeOnStart) return
        val next = queue.removeFirstOrNull() ?: return
        active = next
        flow.start(next.request)
    }

    private fun currentResult(flow: PermissionFlowController, request: PermissionRequest): PermissionResult =
        PermissionResult(request.permissions.distinct().associateWith(flow::status), request.tag)

    override fun launchRuntime(manifestPermissions: Array<String>) {
        runtimeLauncher.launch(manifestPermissions)
    }

    override fun launchSettings(intent: Intent) {
        settingsLauncher.launch(intent)
    }

    override fun showPrompt(prompt: PermissionPrompt, callback: PromptCallback) {
        val activity = activity
        if (activity == null || activity.isFinishing) return callback.cancel()
        val ui = active?.ui ?: defaultUi ?: VRPermission.defaultUi
        promptHandle?.dismiss()
        promptHandle = ui.show(activity, prompt, callback)
    }

    override fun dismissPrompt() {
        promptHandle?.dismiss()
        promptHandle = null
    }

    override fun onIdle() {
        startNextIfIdle()
    }

    override fun onFinished(result: PermissionResult) {
        val finished = active
        active = null
        VRPermission.log { VRPermissionStrings.Messages.finished(result) }
        try {
            val callback = finished?.callback
            val listener = resultListener
            when {
                callback != null -> callback(result)
                listener != null -> listener(result)
                else -> {
                    undelivered += result
                    while (undelivered.size > MAX_UNDELIVERED) undelivered.removeAt(0)
                }
            }
            observers.toList().forEach { it(result) }
        } finally {
            startNextIfIdle()
        }
    }

    @Suppress("DEPRECATION")
    private fun Bundle.getParcelableArrayListCompat(key: String): List<Bundle> =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayList(key, Bundle::class.java).orEmpty()
        } else {
            getParcelableArrayList<Bundle>(key).orEmpty()
        }

    internal companion object {
        const val TAG = BundleKeys.HOST_TAG
        private const val KEY_FLOW = BundleKeys.HOST_FLOW
        private const val KEY_QUEUE = BundleKeys.HOST_QUEUE
        private const val KEY_QUEUE_IDS = BundleKeys.HOST_QUEUE_IDS
        private const val KEY_ACTIVE_ID = BundleKeys.HOST_ACTIVE_ID
        private const val KEY_UNDELIVERED = BundleKeys.HOST_UNDELIVERED
        private const val MAX_UNDELIVERED = 16
    }
}
