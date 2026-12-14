package io.github.vivekkumar9798.permission.builder

import android.content.Context
import androidx.annotation.StringRes
import io.github.vivekkumar9798.permission.core.PermissionManager
import io.github.vivekkumar9798.permission.core.PermissionRequestHandle
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.strings.VRPermissionStrings
import io.github.vivekkumar9798.permission.ui.PermissionUi

interface PermissionListener {
    fun onPermissionGranted()

    fun onPermissionDenied(deniedPermissions: List<Permission>)
}

class PermissionBuilder internal constructor(
    private val manager: PermissionManager,
    private val context: Context,
) {
    private var listener: PermissionListener? = null
    private var permissions: List<Permission> = emptyList()
    private var rationaleTitle: CharSequence? = null
    private var rationaleMessage: CharSequence? = null
    private var rationaleConfirmText: CharSequence? = null
    private var deniedTitle: CharSequence? = null
    private var deniedMessage: CharSequence? = null
    private var deniedCloseText: CharSequence? = null
    private var settingsButtonText: CharSequence? = null
    private var hasSettingsButton = true
    private var rationalePolicy = RationalePolicy.ALWAYS
    private var sequential = false
    private var ui: PermissionUi? = null
    private var tag: String? = null

    fun setPermissionListener(listener: PermissionListener) = apply { this.listener = listener }

    fun setPermissions(vararg permissions: String) = apply { this.permissions = permissions.map(Permission::fromManifest) }

    fun setPermissions(vararg permissions: Permission) = apply { this.permissions = permissions.toList() }

    fun setPermissions(permissions: List<Permission>) = apply { this.permissions = permissions }

    fun setRationaleTitle(title: CharSequence?) = apply { rationaleTitle = title }

    fun setRationaleTitle(@StringRes title: Int) = setRationaleTitle(text(title))

    fun setRationaleMessage(message: CharSequence?) = apply { rationaleMessage = message }

    fun setRationaleMessage(@StringRes message: Int) = setRationaleMessage(text(message))

    fun setRationaleConfirmText(text: CharSequence?) = apply { rationaleConfirmText = text }

    fun setRationaleConfirmText(@StringRes text: Int) = setRationaleConfirmText(text(text))

    fun setDeniedTitle(title: CharSequence?) = apply { deniedTitle = title }

    fun setDeniedTitle(@StringRes title: Int) = setDeniedTitle(text(title))

    fun setDeniedMessage(message: CharSequence?) = apply { deniedMessage = message }

    fun setDeniedMessage(@StringRes message: Int) = setDeniedMessage(text(message))

    fun setDeniedCloseButtonText(text: CharSequence?) = apply { deniedCloseText = text }

    fun setDeniedCloseButtonText(@StringRes text: Int) = setDeniedCloseButtonText(text(text))

    fun setGotoSettingButton(enabled: Boolean) = apply { hasSettingsButton = enabled }

    fun setGotoSettingButtonText(text: CharSequence?) = apply { settingsButtonText = text }

    fun setGotoSettingButtonText(@StringRes text: Int) = setGotoSettingButtonText(text(text))

    @Suppress("UNUSED_PARAMETER")
    fun setScreenOrientation(requestedOrientation: Int) = this

    fun setRationalePolicy(policy: RationalePolicy) = apply { rationalePolicy = policy }

    fun setSequential(sequential: Boolean) = apply { this.sequential = sequential }

    fun setUi(ui: PermissionUi?) = apply { this.ui = ui }

    fun setTag(tag: String?) = apply { this.tag = tag }

    fun buildRequest(): PermissionRequest {
        require(permissions.isNotEmpty()) { VRPermissionStrings.Messages.BUILDER_NO_PERMISSIONS }
        val rationale = if (rationaleTitle != null || rationaleMessage != null) {
            PermissionTexts(title = rationaleTitle, message = rationaleMessage, positiveButton = rationaleConfirmText)
        } else {
            null
        }
        val denied = if (deniedTitle != null || deniedMessage != null) {
            PermissionTexts(
                title = deniedTitle,
                message = deniedMessage,
                negativeButton = deniedCloseText,
                positiveButton = settingsButtonText,
                settingsButton = settingsButtonText,
            )
        } else {
            null
        }
        val options = PermissionOptions(
            rationale = rationale,
            denied = denied,
            permanentlyDenied = denied,
            settingsRationale = rationale,
            rationalePolicy = rationalePolicy,
            sequential = sequential,
            maxRetries = 0,
            showSettingsButton = hasSettingsButton,
        )
        return PermissionRequest(permissions, options, tag)
    }

    fun check() {
        val target = requireNotNull(listener) { VRPermissionStrings.Messages.BUILDER_NO_LISTENER }
        check { result ->
            if (result.allUsable) target.onPermissionGranted() else target.onPermissionDenied(result.denied)
        }
    }

    fun check(callback: (PermissionResult) -> Unit): PermissionRequestHandle = manager.request(buildRequest(), ui, callback)

    suspend fun await(): PermissionResult = manager.await(buildRequest(), ui)

    private fun text(@StringRes id: Int): CharSequence {
        require(id != 0) { VRPermissionStrings.Messages.INVALID_STRING_RES }
        return context.getText(id)
    }
}
