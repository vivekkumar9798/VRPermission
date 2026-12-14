package io.github.vivekkumar9798.permission.compose

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.core.PermissionFlowController
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptCallback

@Stable
public class PermissionFlowState internal constructor(
    public val permissions: List<Permission>,
    private val context: Context,
    internal var savedFlow: Bundle?,
) : PermissionFlowController.Host {
    internal var runtimeLauncher: ((Array<String>) -> Unit)? = null
    internal var settingsLauncher: ((Intent) -> Unit)? = null
    internal var onResult: (PermissionResult) -> Unit = {}
    internal var options: PermissionOptions = PermissionOptions.DEFAULT
    internal var activity: android.app.Activity? = null

    init {
        require(permissions.isNotEmpty()) { VRPermissionStrings.Messages.EMPTY_REQUEST }
    }

    private val controller = PermissionFlowController(context, { activity }, this).also { it.restoreState(savedFlow) }
    private var resumePending = savedFlow != null

    public var statuses: Map<Permission, PermissionStatus> by mutableStateOf(evaluate())
        private set

    public var prompt: PermissionPrompt? by mutableStateOf(null)
        private set

    public var promptCallback: PromptCallback? by mutableStateOf(null)
        private set

    public var lastResult: PermissionResult? by mutableStateOf(null)
        private set

    public var isRequesting: Boolean by mutableStateOf(controller.isActive)
        private set

    public val allGranted: Boolean get() = statuses.values.all { it.isGranted }

    public val allUsable: Boolean get() = statuses.values.all { it.isUsable }

    public val status: PermissionStatus get() = statuses.getValue(permissions.first())

    public val shouldShowRationale: Boolean
        get() = statuses.values.any { (it as? PermissionStatus.Denied)?.shouldShowRationale == true }

    public val requiresSettings: Boolean get() = statuses.values.any { it.requiresSettings }

    public fun launchRequest(options: PermissionOptions = this.options, tag: String? = null) {
        if (controller.isBusy) return
        resumePending = false
        controller.start(PermissionRequest(permissions, options, tag))
    }

    public fun cancel() {
        controller.cancel()
        prompt = null
        promptCallback = null
        save()
        refresh()
    }

    public fun openAppSettings(): Boolean = VRPermission.openAppSettings(activity ?: context)

    public fun openSettings(permission: Permission = permissions.first()): Boolean = VRPermission.openSettings(activity ?: context, permission)

    public fun refresh() {
        statuses = evaluate()
    }

    internal fun onRuntimeResult(results: Map<String, Boolean>) {
        resumePending = false
        controller.onRuntimeResult(results)
        refresh()
    }

    internal fun onSettingsReturned() {
        resumePending = false
        controller.onSettingsReturned()
        refresh()
    }

    internal fun resumeIfRestored() {
        if (!resumePending) return
        resumePending = false
        controller.resume()
    }

    internal fun dispose(changingConfigurations: Boolean) {
        if (changingConfigurations) return
        controller.cancel()
        controller.dispose()
        prompt = null
        promptCallback = null
        save()
    }

    private fun save() {
        savedFlow = controller.saveState()
        isRequesting = controller.isActive
    }

    private fun evaluate(): Map<Permission, PermissionStatus> = permissions.associateWith(controller::status)

    override fun launchRuntime(manifestPermissions: Array<String>) {
        runtimeLauncher?.invoke(manifestPermissions) ?: error(VRPermissionStrings.Messages.RUNTIME_LAUNCHER_NOT_READY)
    }

    override fun launchSettings(intent: Intent) {
        settingsLauncher?.invoke(intent) ?: error(VRPermissionStrings.Messages.SETTINGS_LAUNCHER_NOT_READY)
    }

    override fun showPrompt(prompt: PermissionPrompt, callback: PromptCallback) {
        this.prompt = prompt
        this.promptCallback = callback
    }

    override fun dismissPrompt() {
        prompt = null
        promptCallback = null
    }

    override fun onStateChanged() {
        save()
    }

    override fun onFinished(result: PermissionResult) {
        prompt = null
        promptCallback = null
        lastResult = result
        save()
        refresh()
        onResult(result)
    }
}

@Composable
public fun rememberPermissionFlowState(
    permissions: List<Permission>,
    options: PermissionOptions = PermissionOptions.DEFAULT,
    onResult: (PermissionResult) -> Unit = {},
): PermissionFlowState {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val ids = permissions.map { it.id }
    val state = rememberSaveable(
        ids,
        saver = Saver<PermissionFlowState, Bundle>(
            save = { it.savedFlow ?: Bundle.EMPTY },
            restore = { bundle -> PermissionFlowState(permissions, context, bundle.takeUnless { it.isEmpty }) },
        ),
    ) { PermissionFlowState(permissions, context, null) }

    val currentOnResult by rememberUpdatedState(onResult)
    state.activity = activity
    state.options = options
    state.onResult = { currentOnResult(it) }
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { state.onRuntimeResult(it) }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { state.onSettingsReturned() }
    state.runtimeLauncher = { runtime.launch(it) }
    state.settingsLauncher = { settings.launch(it) }

    DisposableEffect(state) {
        state.resumeIfRestored()
        onDispose {
            state.dispose(activity?.isChangingConfigurations == true)
            state.activity = null
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.refresh() }
    return state
}

@Composable
public fun rememberPermissionState(
    permission: Permission,
    options: PermissionOptions = PermissionOptions.DEFAULT,
    onResult: (PermissionResult) -> Unit = {},
): PermissionFlowState = rememberPermissionFlowState(listOf(permission), options, onResult)

@Composable
public fun rememberMultiplePermissionsState(
    permissions: List<Permission>,
    options: PermissionOptions = PermissionOptions.DEFAULT,
    onResult: (PermissionResult) -> Unit = {},
): PermissionFlowState = rememberPermissionFlowState(permissions, options, onResult)

@Composable
public fun rememberPermissionStatus(permission: Permission): PermissionStatus {
    val context = LocalContext.current
    var status by remember(permission.id) { mutableStateOf(VRPermission.getPermissionStatus(context, permission)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = VRPermission.getPermissionStatus(context, permission) }
    return status
}
