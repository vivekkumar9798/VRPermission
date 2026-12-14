package io.github.vivekkumar9798.permission.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.engine.Effect
import io.github.vivekkumar9798.permission.engine.Phase
import io.github.vivekkumar9798.permission.engine.PermissionFlowEngine
import io.github.vivekkumar9798.permission.engine.PromptDecision
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionEvent
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PromptAnswer
import io.github.vivekkumar9798.permission.model.UnavailableReason
import io.github.vivekkumar9798.permission.platform.AndroidPermissionEnvironment
import io.github.vivekkumar9798.permission.platform.FlowBundles
import io.github.vivekkumar9798.permission.platform.RuntimeRequestGate
import io.github.vivekkumar9798.permission.platform.SettingsIntents
import io.github.vivekkumar9798.permission.strings.BundleKeys
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptCallback

public class PermissionFlowController(
    context: Context,
    activityProvider: () -> Activity?,
    private val host: Host,
) {
    public interface Host {
        public fun launchRuntime(manifestPermissions: Array<String>)
        public fun launchSettings(intent: Intent)
        public fun showPrompt(prompt: PermissionPrompt, callback: PromptCallback)
        public fun dismissPrompt()
        public fun onFinished(result: PermissionResult)
        public fun onStateChanged() {}
        public fun onIdle() {}
    }

    private enum class Outstanding { RUNTIME, SETTINGS }

    private val appContext = context.applicationContext
    private val engine = PermissionFlowEngine(AndroidPermissionEnvironment(appContext, activityProvider))
    private var promptToken: Any? = null
    private var outstanding: Outstanding? = null
    private var outstandingId: String? = null
    private var draining = false

    public val isActive: Boolean get() = engine.isActive

    public val isBusy: Boolean get() = engine.isActive || draining

    public val currentRequest: PermissionRequest? get() = engine.snapshot?.request

    public fun status(permission: Permission): PermissionStatus = engine.evaluate(permission)

    public fun start(request: PermissionRequest) {
        VRPermission.log { VRPermissionStrings.Messages.start(request) }
        request.permissions.distinct()
            .filter { (engine.evaluate(it) as? PermissionStatus.Unavailable)?.reason == UnavailableReason.NOT_DECLARED }
            .forEach { Log.w(VRPermissionStrings.Messages.LOG_TAG, VRPermissionStrings.Messages.notDeclared(it)) }
        VRPermission.emit { PermissionEvent.RequestStarted(request.permissions, request.tag) }
        execute(engine.start(request))
    }

    public fun onRuntimeResult(results: Map<String, Boolean>) {
        val id = outstandingId
        outstanding = null
        outstandingId = null
        id?.let(RuntimeRequestGate::release)
        if (finishDraining()) return
        execute(engine.onRuntimeResult(results))
    }

    public fun onSettingsReturned() {
        outstanding = null
        outstandingId = null
        if (finishDraining()) return
        execute(engine.onSettingsReturned())
    }

    public fun cancel(): PermissionResult? {
        promptToken = null
        host.dismissPrompt()
        val id = engine.snapshot?.id
        if (id != null && RuntimeRequestGate.isWaiting(id)) RuntimeRequestGate.release(id)
        if (outstanding != null) draining = true
        val result = engine.cancel()?.result
        result?.let(::emitFinished)
        host.onStateChanged()
        return result
    }

    public fun dispose() {
        engine.snapshot?.id?.let(RuntimeRequestGate::release)
        outstandingId?.let(RuntimeRequestGate::release)
    }

    public fun saveState(): Bundle? {
        val snapshot = engine.snapshot
        if (snapshot == null && !draining) return null
        return Bundle().apply {
            snapshot?.let { putBundle(KEY_SNAPSHOT, FlowBundles.encodeSnapshot(it)) }
            putString(KEY_OUTSTANDING, outstanding?.name)
            putString(KEY_OUTSTANDING_ID, outstandingId)
            putBoolean(KEY_DRAINING, draining)
        }
    }

    public fun restoreState(state: Bundle?) {
        if (state == null) return
        state.getBundle(KEY_SNAPSHOT)?.let(FlowBundles::decodeSnapshot)?.let(engine::restore)
        outstanding = state.getString(KEY_OUTSTANDING)?.let { name -> Outstanding.entries.firstOrNull { it.name == name } }
        outstandingId = state.getString(KEY_OUTSTANDING_ID)
        draining = state.getBoolean(KEY_DRAINING)
    }

    public fun resume() {
        val snapshot = engine.snapshot
        if (snapshot != null && outstanding == null) {
            when (snapshot.phase) {
                Phase.AWAITING_RUNTIME -> return execute(Effect.LaunchRuntime(snapshot.launched))
                Phase.AWAITING_SETTINGS -> return execute(engine.onSettingsReturned())
                else -> Unit
            }
        }
        execute(engine.resume())
    }

    private fun finishDraining(): Boolean {
        if (!draining) return false
        draining = false
        host.onStateChanged()
        host.onIdle()
        return true
    }

    private fun execute(effect: Effect) {
        VRPermission.log { VRPermissionStrings.Messages.effect(effect) }
        when (effect) {
            is Effect.LaunchRuntime -> launchRuntime(effect.manifestPermissions)
            is Effect.LaunchSettings -> launchSettings(SettingsIntents.forTarget(appContext, effect.target))
            is Effect.ShowPrompt -> showPrompt(effect.prompt)
            is Effect.Finish -> {
                promptToken = null
                emitFinished(effect.result)
                host.onStateChanged()
                host.onFinished(effect.result)
                return
            }
            Effect.None -> Unit
        }
        host.onStateChanged()
    }

    private fun launchRuntime(manifestPermissions: List<String>) {
        val id = engine.snapshot?.id ?: return
        RuntimeRequestGate.launch(id) {
            if (engine.snapshot?.id != id) {
                RuntimeRequestGate.release(id)
                return@launch
            }
            try {
                outstanding = Outstanding.RUNTIME
                outstandingId = id
                host.launchRuntime(manifestPermissions.toTypedArray())
                VRPermission.emit { PermissionEvent.SystemDialogShown(requestPermissions(), currentRequest?.tag, manifestPermissions) }
                host.onStateChanged()
            } catch (e: RuntimeException) {
                VRPermission.log { VRPermissionStrings.Messages.runtimeLaunchFailed(e) }
                outstanding = null
                outstandingId = null
                RuntimeRequestGate.release(id)
                engine.cancel()?.let {
                    emitFinished(it.result)
                    host.onFinished(it.result)
                }
            }
        }
    }

    private fun launchSettings(intents: List<Intent>) {
        for (intent in intents) {
            try {
                outstanding = Outstanding.SETTINGS
                host.launchSettings(intent)
                VRPermission.emit { PermissionEvent.SettingsOpened(requestPermissions(), currentRequest?.tag, intent.action) }
                return
            } catch (e: RuntimeException) {
                outstanding = null
                VRPermission.log { VRPermissionStrings.Messages.noActivity(intent) }
            }
        }
        execute(engine.onSettingsReturned())
    }

    private fun showPrompt(prompt: PermissionPrompt) {
        val token = Any()
        promptToken = token
        host.showPrompt(prompt, object : PromptCallback {
            override fun proceed() = answer(PromptDecision.PROCEED)
            override fun openSettings() = answer(PromptDecision.OPEN_SETTINGS)
            override fun cancel() = answer(PromptDecision.CANCEL)

            private fun answer(decision: PromptDecision) {
                if (promptToken !== token) return
                promptToken = null
                VRPermission.emit { PermissionEvent.PromptAnswered(prompt.permissions, currentRequest?.tag, prompt, decision.toAnswer()) }
                host.dismissPrompt()
                execute(engine.onPromptDecision(decision))
            }
        })
        VRPermission.emit { PermissionEvent.PromptShown(prompt.permissions, currentRequest?.tag, prompt) }
    }

    private fun requestPermissions(): List<Permission> = currentRequest?.permissions.orEmpty()

    private fun emitFinished(result: PermissionResult) {
        VRPermission.emit { PermissionEvent.RequestFinished(result.statuses.keys.toList(), result.tag, result) }
    }

    private fun PromptDecision.toAnswer(): PromptAnswer = when (this) {
        PromptDecision.PROCEED -> PromptAnswer.PROCEED
        PromptDecision.OPEN_SETTINGS -> PromptAnswer.OPEN_SETTINGS
        PromptDecision.CANCEL -> PromptAnswer.CANCEL
    }

    private companion object {
        const val KEY_SNAPSHOT = BundleKeys.FLOW_SNAPSHOT
        const val KEY_OUTSTANDING = BundleKeys.FLOW_OUTSTANDING
        const val KEY_OUTSTANDING_ID = BundleKeys.FLOW_OUTSTANDING_ID
        const val KEY_DRAINING = BundleKeys.FLOW_DRAINING
    }
}
