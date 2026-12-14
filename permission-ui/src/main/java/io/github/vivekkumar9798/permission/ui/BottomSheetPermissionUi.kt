package io.github.vivekkumar9798.permission.ui

import android.app.Activity
import android.view.ContextThemeWrapper
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.github.vivekkumar9798.permission.ui.material.R

public class BottomSheetPermissionUi @JvmOverloads constructor(
    @StyleRes private val themeRes: Int = R.style.VRPermission_Theme,
    @DrawableRes private val iconRes: Int = 0,
) : PermissionUi {
    override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
        if (activity.isFinishing || activity.isDestroyed) return PromptHandle.NONE
        val context = ContextThemeWrapper(activity, themeRes)
        val dialog = BottomSheetDialog(context)
        val close = {
            dialog.setOnCancelListener(null)
            dialog.dismiss()
        }
        dialog.setContentView(PromptViewBinder.inflate(context, prompt, callback, iconRes, showHandle = true) { close() })
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.setOnCancelListener { callback.cancel() }
        dialog.show()
        return PromptHandle { close() }
    }
}
