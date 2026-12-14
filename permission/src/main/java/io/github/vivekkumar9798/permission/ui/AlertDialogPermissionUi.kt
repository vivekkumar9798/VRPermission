package io.github.vivekkumar9798.permission.ui

import android.app.Activity
import android.app.AlertDialog

public class AlertDialogPermissionUi @JvmOverloads constructor(private val themeResId: Int = 0) : PermissionUi {
    override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
        if (activity.isFinishing || activity.isDestroyed) return PromptHandle.NONE
        val builder = AlertDialog.Builder(activity, themeResId)
            .setTitle(PromptDefaults.title(activity, prompt))
            .setMessage(PromptDefaults.message(activity, prompt))
            .setOnCancelListener { callback.cancel() }
            .setNegativeButton(PromptDefaults.negative(activity, prompt)) { _, _ -> callback.cancel() }
        PromptDefaults.positive(activity, prompt)?.let { text ->
            builder.setPositiveButton(text) { _, _ -> PromptDefaults.onPositive(prompt, callback) }
        }
        PromptDefaults.settings(activity, prompt)?.let { text ->
            builder.setNeutralButton(text) { _, _ -> callback.openSettings() }
        }
        val dialog = builder.show()
        return PromptHandle {
            dialog.setOnCancelListener(null)
            dialog.dismiss()
        }
    }
}
