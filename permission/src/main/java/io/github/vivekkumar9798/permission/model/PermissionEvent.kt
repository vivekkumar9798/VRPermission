package io.github.vivekkumar9798.permission.model

import io.github.vivekkumar9798.permission.ui.PermissionPrompt

/**
 * Something that happened during a permission request, for analytics.
 * Set [io.github.vivekkumar9798.permission.VRPermission.eventListener] to receive them.
 *
 * Every event names the permissions involved and the request's [PermissionRequest.tag], so you
 * can tell features apart, for example "scan" and "avatar" both asking for the camera.
 */
public sealed class PermissionEvent {
    public abstract val permissions: List<Permission>
    public abstract val tag: String?

    /** A request began. */
    public data class RequestStarted(
        override val permissions: List<Permission>,
        override val tag: String?,
    ) : PermissionEvent()

    /** The library showed one of its own prompts: a rationale, denied, permanently denied or Settings prompt. */
    public data class PromptShown(
        override val permissions: List<Permission>,
        override val tag: String?,
        val prompt: PermissionPrompt,
    ) : PermissionEvent()

    /** The user answered a prompt. */
    public data class PromptAnswered(
        override val permissions: List<Permission>,
        override val tag: String?,
        val prompt: PermissionPrompt,
        val answer: PromptAnswer,
    ) : PermissionEvent()

    /** The system permission dialog was requested for these manifest permissions. */
    public data class SystemDialogShown(
        override val permissions: List<Permission>,
        override val tag: String?,
        val manifestPermissions: List<String>,
    ) : PermissionEvent()

    /** A Settings screen was opened, either the app's details page or a special-access page. */
    public data class SettingsOpened(
        override val permissions: List<Permission>,
        override val tag: String?,
        val settingsAction: String?,
    ) : PermissionEvent()

    /** The request ended, by completing or by being cancelled. [result] holds each permission's final status. */
    public data class RequestFinished(
        override val permissions: List<Permission>,
        override val tag: String?,
        val result: PermissionResult,
    ) : PermissionEvent()
}

public enum class PromptAnswer {
    /** Continue or Try again. */
    PROCEED,

    /** Open Settings. */
    OPEN_SETTINGS,

    /** Not now, Close, back, or a tap outside the prompt. */
    CANCEL,
}

/** Receives [PermissionEvent]s. Called on the main thread. */
public fun interface PermissionEventListener {
    public fun onEvent(event: PermissionEvent)

    public companion object {
        public val NONE: PermissionEventListener = PermissionEventListener { }
    }
}
