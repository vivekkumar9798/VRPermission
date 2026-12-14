package io.github.vivekkumar9798.permission.engine

import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import java.util.UUID

internal sealed class Effect {
    data class LaunchRuntime(val manifestPermissions: List<String>) : Effect()

    data class LaunchSettings(val target: SettingsTarget) : Effect()

    data class ShowPrompt(val prompt: PermissionPrompt) : Effect()

    data class Finish(val result: PermissionResult) : Effect()

    object None : Effect() {
        override fun toString() = "None"
    }
}

internal enum class PromptDecision { PROCEED, OPEN_SETTINGS, CANCEL }

internal enum class StageType { RUNTIME, SETTINGS }

internal data class Stage(val type: StageType, val permissionIds: List<String>) {
    val permissions: List<Permission> get() = permissionIds.mapNotNull(Permission::fromId)
}

internal enum class Phase {
    STARTING,
    RATIONALE_PROMPT,
    AWAITING_RUNTIME,
    DENIED_PROMPT,
    PERMANENT_PROMPT,
    SETTINGS_PROMPT,
    AWAITING_SETTINGS,
}

internal data class FlowSnapshot(
    val request: PermissionRequest,
    val stages: List<Stage>,
    val stageIndex: Int = 0,
    val phase: Phase = Phase.STARTING,
    val retries: Int = 0,
    val launched: List<String> = emptyList(),
    val rationaleBefore: Set<String> = emptySet(),
    val launchedAt: Long = 0L,
    val id: String = UUID.randomUUID().toString(),
)

internal class PermissionFlowEngine(private val env: PermissionEnvironment) {
    private val evaluator = StatusEvaluator(env)

    var snapshot: FlowSnapshot? = null
        private set

    val isActive: Boolean get() = snapshot != null

    fun evaluate(permission: Permission): PermissionStatus = evaluator.evaluate(permission)

    fun start(request: PermissionRequest): Effect {
        check(snapshot == null) { VRPermissionStrings.Messages.FLOW_ALREADY_RUNNING }

        val expanded = LinkedHashSet<Permission>()
        for (permission in request.permissions.distinct()) {
            val prerequisite = (permission as? Permission.Runtime)?.prerequisite
            if (prerequisite != null && prerequisite !in request.permissions && !evaluate(prerequisite).isUsable) {
                expanded += prerequisite
            }
            expanded += permission
        }

        val statuses = expanded.associateWith(::evaluate)
        val needAction = expanded.filter { val s = statuses.getValue(it); !s.isGranted && s !is PermissionStatus.Unavailable }
        val settingsOnly = needAction.filter { it is Permission.Special || statuses[it] == PermissionStatus.SettingsRequired }
        val runtime = needAction.filterIsInstance<Permission.Runtime>().filter { it !in settingsOnly }
        val foreground = runtime.filter { !it.isBackground }
        val background = runtime.filter { it.isBackground }

        val stages = buildList {
            if (request.options.sequential) {
                foreground.forEach { add(Stage(StageType.RUNTIME, listOf(it.id))) }
            } else if (foreground.isNotEmpty()) {
                add(Stage(StageType.RUNTIME, foreground.map { it.id }))
            }
            background.forEach { add(Stage(StageType.RUNTIME, listOf(it.id))) }
            settingsOnly.forEach { add(Stage(StageType.SETTINGS, listOf(it.id))) }
        }

        snapshot = FlowSnapshot(request, stages)
        return enterStage(0)
    }

    fun onRuntimeResult(results: Map<String, Boolean>): Effect {
        val s = snapshot ?: return Effect.None
        if (s.phase != Phase.AWAITING_RUNTIME) return Effect.None
        if (results.isEmpty()) return afterRuntime()

        val answeredWithoutDialog = env.elapsedMillis() - s.launchedAt < AUTO_DENIAL_WINDOW_MS
        for (permission in currentStage(s).permissions.filterIsInstance<Permission.Runtime>()) {
            val resolution = permission.resolve(env.apiLevel)
            if (resolution.partial.any(env::isGranted)) continue
            for (manifest in resolution.required.filter { it in s.launched }) {
                when {
                    env.isGranted(manifest) -> Unit
                    env.shouldShowRationale(manifest) -> env.history.clearPermanentlyDenied(manifest)
                    manifest in s.rationaleBefore || answeredWithoutDialog -> env.history.markPermanentlyDenied(manifest)
                    else -> env.history.clearPermanentlyDenied(manifest)
                }
            }
        }
        return afterRuntime()
    }

    fun onSettingsReturned(): Effect {
        val s = snapshot ?: return Effect.None
        if (s.phase != Phase.AWAITING_SETTINGS) return Effect.None
        return when (currentStage(s).type) {
            StageType.RUNTIME -> enterStage(s.stageIndex + 1)
            StageType.SETTINGS -> afterSettings()
        }
    }

    fun onPromptDecision(decision: PromptDecision): Effect {
        val s = snapshot ?: return Effect.None
        val stage = currentStage(s)
        return when (s.phase) {
            Phase.RATIONALE_PROMPT ->
                if (decision == PromptDecision.CANCEL) enterStage(s.stageIndex + 1) else startRuntimeStage(allowRationale = false)

            Phase.DENIED_PROMPT -> when (decision) {
                PromptDecision.CANCEL -> enterStage(s.stageIndex + 1)
                PromptDecision.OPEN_SETTINGS -> openSettings(settingsTargetFor(stage))
                PromptDecision.PROCEED -> {
                    if (s.retries >= s.request.options.maxRetries) return enterStage(s.stageIndex + 1)
                    snapshot = s.copy(retries = s.retries + 1)
                    when (stage.type) {
                        StageType.RUNTIME -> startRuntimeStage(allowRationale = false)
                        StageType.SETTINGS -> openSettings(settingsTargetFor(stage))
                    }
                }
            }

            Phase.PERMANENT_PROMPT ->
                if (decision == PromptDecision.CANCEL) enterStage(s.stageIndex + 1) else openSettings(SettingsTarget.AppDetails)

            Phase.SETTINGS_PROMPT ->
                if (decision == PromptDecision.CANCEL) enterStage(s.stageIndex + 1) else openSettings(settingsTargetFor(stage))

            else -> Effect.None
        }
    }

    fun cancel(): Effect.Finish? = if (snapshot == null) null else finish()

    fun restore(restored: FlowSnapshot) {
        snapshot = restored
    }

    fun resume(): Effect {
        val s = snapshot ?: return Effect.None
        val stage = s.stages.getOrNull(s.stageIndex) ?: return finish()
        return when (s.phase) {
            Phase.STARTING -> enterStage(s.stageIndex)
            Phase.RATIONALE_PROMPT -> startRuntimeStage(allowRationale = true)
            Phase.DENIED_PROMPT, Phase.PERMANENT_PROMPT ->
                if (stage.type == StageType.RUNTIME) afterRuntime() else afterSettings()
            Phase.SETTINGS_PROMPT -> startSettingsStage(allowPrompt = true)
            Phase.AWAITING_RUNTIME, Phase.AWAITING_SETTINGS -> Effect.None
        }
    }

    private fun currentStage(s: FlowSnapshot) = s.stages[s.stageIndex]

    private fun enterStage(index: Int): Effect {
        val s = snapshot ?: return Effect.None
        if (index >= s.stages.size) return finish()
        snapshot = s.copy(stageIndex = index, phase = Phase.STARTING, retries = 0, launched = emptyList())
        return when (s.stages[index].type) {
            StageType.RUNTIME -> startRuntimeStage(allowRationale = true)
            StageType.SETTINGS -> startSettingsStage(allowPrompt = true)
        }
    }

    private fun startRuntimeStage(allowRationale: Boolean): Effect {
        val s = snapshot!!
        val permissions = currentStage(s).permissions.filterIsInstance<Permission.Runtime>()

        val blocked = permissions.any { p -> p.prerequisite?.let { !evaluate(it).isUsable } == true }
        if (blocked) return enterStage(s.stageIndex + 1)

        val statuses = permissions.associateWith(::evaluate)
        val pending = permissions.filter {
            val status = statuses.getValue(it)
            !status.isGranted && status !is PermissionStatus.Unavailable && status != PermissionStatus.SettingsRequired
        }
        if (pending.isEmpty()) return enterStage(s.stageIndex + 1)

        val askable = pending.filter { statuses[it] != PermissionStatus.PermanentlyDenied }

        val options = s.request.options
        val texts = options.rationale
        val wantsRationale = askable.isNotEmpty() && when (options.rationalePolicy) {
            RationalePolicy.NEVER -> false
            RationalePolicy.ALWAYS -> true
            RationalePolicy.WHEN_SYSTEM_SUGGESTS -> askable.any { (statuses[it] as? PermissionStatus.Denied)?.shouldShowRationale == true }
        }
        if (allowRationale && texts != null && wantsRationale) {
            snapshot = s.copy(phase = Phase.RATIONALE_PROMPT)
            return Effect.ShowPrompt(PermissionPrompt.Rationale(askable, texts))
        }
        return launch(pending)
    }

    private fun launch(permissions: List<Permission.Runtime>): Effect {
        val s = snapshot!!
        val manifest = permissions.flatMap { p ->
            val r = p.resolve(env.apiLevel)
            r.required + (r.partial + r.optional).filter(env::isDeclared)
        }.distinct()

        val rationaleBefore = manifest.filter(env::shouldShowRationale).toSet()
        manifest.forEach(env.history::markRequested)

        snapshot = s.copy(
            phase = Phase.AWAITING_RUNTIME,
            launched = manifest,
            rationaleBefore = rationaleBefore,
            launchedAt = env.elapsedMillis(),
        )
        return Effect.LaunchRuntime(manifest)
    }

    private fun afterRuntime(): Effect {
        val s = snapshot!!
        val permissions = currentStage(s).permissions
        val statuses = permissions.associateWith(::evaluate)
        val failing = permissions.filter {
            when (statuses.getValue(it)) {
                is PermissionStatus.Denied, PermissionStatus.NotRequested, PermissionStatus.PermanentlyDenied -> true
                else -> false
            }
        }
        if (failing.isEmpty()) return enterStage(s.stageIndex + 1)

        val options = s.request.options
        val anyPermanent = failing.any { statuses[it] == PermissionStatus.PermanentlyDenied }
        val permanentTexts = options.effectivePermanentlyDenied
        if (anyPermanent && permanentTexts != null) {
            snapshot = s.copy(phase = Phase.PERMANENT_PROMPT)
            return Effect.ShowPrompt(PermissionPrompt.PermanentlyDenied(failing, permanentTexts, options.showSettingsButton))
        }
        val deniedTexts = options.denied
        if (deniedTexts != null) {
            val canRetry = s.retries < options.maxRetries && failing.any { statuses.getValue(it).canRequest }
            snapshot = s.copy(phase = Phase.DENIED_PROMPT)
            return Effect.ShowPrompt(PermissionPrompt.Denied(failing, deniedTexts, canRetry, options.showSettingsButton))
        }
        return enterStage(s.stageIndex + 1)
    }

    private fun startSettingsStage(allowPrompt: Boolean): Effect {
        val s = snapshot!!
        val stage = currentStage(s)
        val permission = stage.permissions.firstOrNull() ?: return enterStage(s.stageIndex + 1)
        val status = evaluate(permission)
        if (status.isGranted || status is PermissionStatus.Unavailable) return enterStage(s.stageIndex + 1)

        val texts = s.request.options.effectiveSettingsRationale
        if (allowPrompt && texts != null) {
            snapshot = s.copy(phase = Phase.SETTINGS_PROMPT)
            return Effect.ShowPrompt(PermissionPrompt.SettingsRequired(listOf(permission), texts))
        }
        return openSettings(settingsTargetFor(stage))
    }

    private fun afterSettings(): Effect {
        val s = snapshot!!
        val permission = currentStage(s).permissions.firstOrNull() ?: return enterStage(s.stageIndex + 1)
        if (evaluate(permission).isGranted) return enterStage(s.stageIndex + 1)

        val options = s.request.options
        val texts = options.denied
        if (texts != null && s.retries < options.maxRetries) {
            snapshot = s.copy(phase = Phase.DENIED_PROMPT)

            return Effect.ShowPrompt(PermissionPrompt.Denied(listOf(permission), texts, canRetry = true, showSettingsButton = false))
        }
        return enterStage(s.stageIndex + 1)
    }

    private fun openSettings(target: SettingsTarget): Effect {
        snapshot = snapshot!!.copy(phase = Phase.AWAITING_SETTINGS)
        return Effect.LaunchSettings(target)
    }

    private fun settingsTargetFor(stage: Stage): SettingsTarget {
        if (stage.type == StageType.RUNTIME) return SettingsTarget.AppDetails
        return when (val permission = stage.permissions.first()) {
            is Permission.Special -> SettingsTarget.ForSpecial(permission)
            is Permission.Runtime -> when (permission.resolve(env.apiLevel).legacyCheck) {
                Permission.LegacyCheck.NOTIFICATIONS_ENABLED -> SettingsTarget.AppNotifications
                null -> SettingsTarget.AppDetails
            }
        }
    }

    private fun finish(): Effect.Finish {
        val request = snapshot!!.request
        snapshot = null
        val statuses = LinkedHashMap<Permission, PermissionStatus>()
        request.permissions.distinct().forEach { statuses[it] = evaluate(it) }
        return Effect.Finish(PermissionResult(statuses, request.tag))
    }

    companion object {
        const val AUTO_DENIAL_WINDOW_MS = 500L
    }
}
