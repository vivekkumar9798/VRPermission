package io.github.vivekkumar9798.permission.ui

import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionTexts

sealed class PermissionPrompt {
    abstract val permissions: List<Permission>

    abstract val texts: PermissionTexts

    data class Rationale(override val permissions: List<Permission>, override val texts: PermissionTexts) : PermissionPrompt()

    data class Denied(
        override val permissions: List<Permission>,
        override val texts: PermissionTexts,
        val canRetry: Boolean,
        val showSettingsButton: Boolean,
    ) : PermissionPrompt()

    data class PermanentlyDenied(
        override val permissions: List<Permission>,
        override val texts: PermissionTexts,
        val showSettingsButton: Boolean,
    ) : PermissionPrompt()

    data class SettingsRequired(override val permissions: List<Permission>, override val texts: PermissionTexts) : PermissionPrompt()
}

interface PromptCallback {
    fun proceed()

    fun openSettings()

    fun cancel()
}
