package io.github.vivekkumar9798.permission.model

import io.github.vivekkumar9798.permission.strings.VRPermissionStrings

public data class PermissionTexts(
    val title: CharSequence? = null,
    val message: CharSequence? = null,

    val positiveButton: CharSequence? = null,

    val negativeButton: CharSequence? = null,

    val settingsButton: CharSequence? = null,
)

public enum class RationalePolicy {
    WHEN_SYSTEM_SUGGESTS,

    ALWAYS,

    NEVER,
}

public data class PermissionOptions(
    val rationale: PermissionTexts? = null,
    val denied: PermissionTexts? = null,
    val permanentlyDenied: PermissionTexts? = null,
    val settingsRationale: PermissionTexts? = null,
    val rationalePolicy: RationalePolicy = RationalePolicy.WHEN_SYSTEM_SUGGESTS,
    val sequential: Boolean = false,
    val maxRetries: Int = 1,
    val showSettingsButton: Boolean = true,
) {
    init {
        require(maxRetries in 0..VRPermissionStrings.Messages.MAX_RETRIES_LIMIT) {
            VRPermissionStrings.Messages.invalidMaxRetries(maxRetries)
        }
    }

    internal val effectivePermanentlyDenied: PermissionTexts? get() = permanentlyDenied ?: denied
    internal val effectiveSettingsRationale: PermissionTexts? get() = settingsRationale ?: rationale

    public companion object {
        public val DEFAULT: PermissionOptions = PermissionOptions()

        public val WITH_DEFAULT_PROMPTS: PermissionOptions = PermissionOptions(
            rationale = PermissionTexts(),
            denied = PermissionTexts(),
            permanentlyDenied = PermissionTexts(),
            settingsRationale = PermissionTexts(),
        )
    }
}

public data class PermissionRequest(
    val permissions: List<Permission>,
    val options: PermissionOptions = PermissionOptions.DEFAULT,
    val tag: String? = null,
) {
    init {
        require(permissions.isNotEmpty()) { VRPermissionStrings.Messages.EMPTY_REQUEST }
        require(tag == null || tag.isNotBlank()) { VRPermissionStrings.Messages.INVALID_TAG }
    }
}
