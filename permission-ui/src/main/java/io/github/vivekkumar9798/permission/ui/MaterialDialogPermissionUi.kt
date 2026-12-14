package io.github.vivekkumar9798.permission.ui

import android.app.Activity
import android.view.ContextThemeWrapper
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.vivekkumar9798.permission.ui.material.R

public class MaterialDialogPermissionUi @JvmOverloads constructor(
    @StyleRes private val themeRes: Int = R.style.VRPermission_Theme,
    @DrawableRes private val iconRes: Int = 0,
) : PermissionUi {
    override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
        if (activity.isFinishing || activity.isDestroyed) return PromptHandle.NONE
        val context = ContextThemeWrapper(activity, themeRes)
        lateinit var close: () -> Unit
        val content = PromptViewBinder.inflate(context, prompt, callback, iconRes) { close() }
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(content)
            .setOnCancelListener { callback.cancel() }
            .create()
        close = {
            dialog.setOnCancelListener(null)
            dialog.dismiss()
        }
        dialog.window?.setWindowAnimations(R.style.VRPermission_Animation_Dialog)
        dialog.show()
        return PromptHandle { close() }
    }
}
