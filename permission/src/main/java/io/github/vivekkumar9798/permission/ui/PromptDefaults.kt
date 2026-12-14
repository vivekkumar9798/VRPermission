package io.github.vivekkumar9798.permission.ui

import android.content.Context
import io.github.vivekkumar9798.permission.R

public object PromptDefaults {
    private fun CharSequence?.orDefault(): CharSequence? = this?.takeIf { it.isNotBlank() }

    @JvmStatic
    @Deprecated("Labels are not translated. Use labels(context, prompt).", ReplaceWith("labels(context, prompt)"))
    public fun labels(prompt: PermissionPrompt): String = prompt.permissions.joinToString(", ") { it.label }

    @JvmStatic
    public fun labels(context: Context, prompt: PermissionPrompt): String = prompt.permissions.joinToString(", ") { it.label(context) }

    @JvmStatic
    public fun title(context: Context, prompt: PermissionPrompt): CharSequence = prompt.texts.title.orDefault() ?: when (prompt) {
        is PermissionPrompt.Rationale -> context.getString(R.string.vrp_rationale_title)
        is PermissionPrompt.Denied -> context.getString(R.string.vrp_denied_title)
        is PermissionPrompt.PermanentlyDenied -> context.getString(R.string.vrp_permanent_title)
        is PermissionPrompt.SettingsRequired -> context.getString(R.string.vrp_settings_required_title, labels(context, prompt))
    }

    @JvmStatic
    public fun message(context: Context, prompt: PermissionPrompt): CharSequence = prompt.texts.message.orDefault() ?: when (prompt) {
        is PermissionPrompt.Rationale -> context.getString(R.string.vrp_rationale_message, labels(context, prompt))
        is PermissionPrompt.Denied -> context.getString(R.string.vrp_denied_message, labels(context, prompt))
        is PermissionPrompt.PermanentlyDenied -> context.getString(R.string.vrp_permanent_message, labels(context, prompt))
        is PermissionPrompt.SettingsRequired -> context.getString(R.string.vrp_settings_required_message, labels(context, prompt))
    }

    @JvmStatic
    public fun positive(context: Context, prompt: PermissionPrompt): CharSequence? = when (prompt) {
        is PermissionPrompt.Rationale -> prompt.texts.positiveButton.orDefault() ?: context.getString(R.string.vrp_continue)
        is PermissionPrompt.Denied ->
            if (prompt.canRetry) prompt.texts.positiveButton.orDefault() ?: context.getString(R.string.vrp_try_again) else null
        is PermissionPrompt.PermanentlyDenied ->
            if (prompt.showSettingsButton) prompt.texts.positiveButton.orDefault() ?: context.getString(R.string.vrp_open_settings) else null
        is PermissionPrompt.SettingsRequired -> prompt.texts.positiveButton.orDefault() ?: context.getString(R.string.vrp_open_settings)
    }

    @JvmStatic
    public fun negative(context: Context, prompt: PermissionPrompt): CharSequence = prompt.texts.negativeButton.orDefault() ?: when (prompt) {
        is PermissionPrompt.Rationale, is PermissionPrompt.SettingsRequired -> context.getString(R.string.vrp_not_now)
        is PermissionPrompt.Denied, is PermissionPrompt.PermanentlyDenied -> context.getString(R.string.vrp_close)
    }

    @JvmStatic
    public fun settings(context: Context, prompt: PermissionPrompt): CharSequence? =
        if (prompt is PermissionPrompt.Denied && prompt.showSettingsButton) {
            prompt.texts.settingsButton.orDefault() ?: context.getString(R.string.vrp_settings)
        } else {
            null
        }

    @JvmStatic
    public fun onPositive(prompt: PermissionPrompt, callback: PromptCallback) {
        if (prompt is PermissionPrompt.PermanentlyDenied) callback.openSettings() else callback.proceed()
    }
}
