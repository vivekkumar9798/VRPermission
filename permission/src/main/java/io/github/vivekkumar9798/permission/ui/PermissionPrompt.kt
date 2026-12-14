package io.github.vivekkumar9798.permission.ui

import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionTexts

public sealed class PermissionPrompt {
    public abstract val permissions: List<Permission>

    public abstract val texts: PermissionTexts

    public data class Rationale(override val permissions: List<Permission>, override val texts: PermissionTexts) : PermissionPrompt()

    public data class Denied(
        override val permissions: List<Permission>,
        override val texts: PermissionTexts,
        val canRetry: Boolean,
        val showSettingsButton: Boolean,
    ) : PermissionPrompt()

    public data class PermanentlyDenied(
        override val permissions: List<Permission>,
        override val texts: PermissionTexts,
        val showSettingsButton: Boolean,
    ) : PermissionPrompt()

    public data class SettingsRequired(override val permissions: List<Permission>, override val texts: PermissionTexts) : PermissionPrompt()
}

public interface PromptCallback {
    public fun proceed()

    public fun openSettings()

    public fun cancel()
}
