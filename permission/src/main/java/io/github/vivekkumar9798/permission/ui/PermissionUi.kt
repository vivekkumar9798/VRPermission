package io.github.vivekkumar9798.permission.ui

import android.app.Activity

public fun interface PermissionUi {
    public fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle
}

public fun interface PromptHandle {
    public fun dismiss()

    public companion object {
        public val NONE: PromptHandle = PromptHandle { }
    }
}
