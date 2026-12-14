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

public interface PermissionListener {
    public fun onPermissionGranted()

    public fun onPermissionDenied(deniedPermissions: List<Permission>)
}

public class PermissionBuilder internal constructor(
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

    public fun setPermissionListener(listener: PermissionListener): PermissionBuilder = apply { this.listener = listener }

    public fun setPermissions(vararg permissions: String): PermissionBuilder = apply { this.permissions = permissions.map(Permission::fromManifest) }

    public fun setPermissions(vararg permissions: Permission): PermissionBuilder = apply { this.permissions = permissions.toList() }

    public fun setPermissions(permissions: List<Permission>): PermissionBuilder = apply { this.permissions = permissions }

    public fun setRationaleTitle(title: CharSequence?): PermissionBuilder = apply { rationaleTitle = title }

    public fun setRationaleTitle(@StringRes title: Int): PermissionBuilder = setRationaleTitle(text(title))

    public fun setRationaleMessage(message: CharSequence?): PermissionBuilder = apply { rationaleMessage = message }

    public fun setRationaleMessage(@StringRes message: Int): PermissionBuilder = setRationaleMessage(text(message))

    public fun setRationaleConfirmText(text: CharSequence?): PermissionBuilder = apply { rationaleConfirmText = text }

    public fun setRationaleConfirmText(@StringRes text: Int): PermissionBuilder = setRationaleConfirmText(text(text))

    public fun setDeniedTitle(title: CharSequence?): PermissionBuilder = apply { deniedTitle = title }

    public fun setDeniedTitle(@StringRes title: Int): PermissionBuilder = setDeniedTitle(text(title))

    public fun setDeniedMessage(message: CharSequence?): PermissionBuilder = apply { deniedMessage = message }

    public fun setDeniedMessage(@StringRes message: Int): PermissionBuilder = setDeniedMessage(text(message))

    public fun setDeniedCloseButtonText(text: CharSequence?): PermissionBuilder = apply { deniedCloseText = text }

    public fun setDeniedCloseButtonText(@StringRes text: Int): PermissionBuilder = setDeniedCloseButtonText(text(text))

    public fun setGotoSettingButton(enabled: Boolean): PermissionBuilder = apply { hasSettingsButton = enabled }

    public fun setGotoSettingButtonText(text: CharSequence?): PermissionBuilder = apply { settingsButtonText = text }

    public fun setGotoSettingButtonText(@StringRes text: Int): PermissionBuilder = setGotoSettingButtonText(text(text))

    @Suppress("UNUSED_PARAMETER")
    public fun setScreenOrientation(requestedOrientation: Int): PermissionBuilder = this

    public fun setRationalePolicy(policy: RationalePolicy): PermissionBuilder = apply { rationalePolicy = policy }

    public fun setSequential(sequential: Boolean): PermissionBuilder = apply { this.sequential = sequential }

    public fun setUi(ui: PermissionUi?): PermissionBuilder = apply { this.ui = ui }

    public fun setTag(tag: String?): PermissionBuilder = apply { this.tag = tag }

    public fun buildRequest(): PermissionRequest {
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

    public fun check() {
        val target = requireNotNull(listener) { VRPermissionStrings.Messages.BUILDER_NO_LISTENER }
        check { result ->
            if (result.allUsable) target.onPermissionGranted() else target.onPermissionDenied(result.denied)
        }
    }

    public fun check(callback: (PermissionResult) -> Unit): PermissionRequestHandle = manager.request(buildRequest(), ui, callback)

    public suspend fun await(): PermissionResult = manager.await(buildRequest(), ui)

    private fun text(@StringRes id: Int): CharSequence {
        require(id != 0) { VRPermissionStrings.Messages.INVALID_STRING_RES }
        return context.getText(id)
    }
}
