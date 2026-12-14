package io.github.vivekkumar9798.permission.ui

import android.app.Activity

fun interface PermissionUi {
    fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle
}

fun interface PromptHandle {
    fun dismiss()

    companion object {
        val NONE = PromptHandle { }
    }
}
