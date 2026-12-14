package io.github.vivekkumar9798.permission.platform

import io.github.vivekkumar9798.permission.model.PermissionResult

internal object PendingCallbacks {
    private val parked = HashMap<String, (PermissionResult) -> Unit>()

    fun park(id: String, callback: ((PermissionResult) -> Unit)?) {
        if (callback != null) parked[id] = callback
    }

    fun take(id: String): ((PermissionResult) -> Unit)? = parked.remove(id)
}
