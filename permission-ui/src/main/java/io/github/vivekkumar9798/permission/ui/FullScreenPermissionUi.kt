package io.github.vivekkumar9798.permission.ui

import android.app.Activity
import android.app.Dialog
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import io.github.vivekkumar9798.permission.ui.material.R

public class FullScreenPermissionUi @JvmOverloads constructor(
    @StyleRes private val themeRes: Int = R.style.VRPermission_Theme_FullScreen,
    @DrawableRes private val iconRes: Int = 0,
    private val prompts: Set<Class<out PermissionPrompt>> = setOf(
        PermissionPrompt.Denied::class.java,
        PermissionPrompt.PermanentlyDenied::class.java,
    ),
    private val fallback: PermissionUi = MaterialDialogPermissionUi(),
) : PermissionUi {
    override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
        if (activity.isFinishing || activity.isDestroyed) return PromptHandle.NONE
        if (prompts.none { it.isInstance(prompt) }) return fallback.show(activity, prompt, callback)
        val dialog = Dialog(activity, themeRes)
        val close = {
            dialog.setOnCancelListener(null)
            dialog.dismiss()
        }
        val content = PromptViewBinder.inflate(dialog.context, prompt, callback, iconRes) { close() }
        val frame = FrameLayout(dialog.context).apply {
            addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        val scroll = ScrollView(dialog.context).apply {
            isFillViewport = true
            fitsSystemWindows = true
            addView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        dialog.setContentView(scroll)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.setOnCancelListener { callback.cancel() }
        dialog.show()
        return PromptHandle { close() }
    }
}
