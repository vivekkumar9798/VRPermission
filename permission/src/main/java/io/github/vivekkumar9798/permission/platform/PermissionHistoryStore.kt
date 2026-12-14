package io.github.vivekkumar9798.permission.platform

import io.github.vivekkumar9798.permission.strings.BundleKeys
import android.content.Context
import android.content.SharedPreferences
import io.github.vivekkumar9798.permission.engine.PermissionHistory

internal class PermissionHistoryStore(private val prefs: SharedPreferences) : PermissionHistory {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    override fun wasRequested(manifestPermission: String): Boolean = prefs.getInt(manifestPermission, NONE) >= REQUESTED

    override fun markRequested(manifestPermission: String) {
        if (prefs.getInt(manifestPermission, NONE) < REQUESTED) prefs.edit().putInt(manifestPermission, REQUESTED).apply()
    }

    override fun isPermanentlyDenied(manifestPermission: String): Boolean =
        prefs.getInt(manifestPermission, NONE) == PERMANENTLY_DENIED

    override fun markPermanentlyDenied(manifestPermission: String) {
        prefs.edit().putInt(manifestPermission, PERMANENTLY_DENIED).apply()
    }

    override fun clearPermanentlyDenied(manifestPermission: String) {
        if (isPermanentlyDenied(manifestPermission)) prefs.edit().putInt(manifestPermission, REQUESTED).apply()
    }

    override fun clear(manifestPermission: String) {
        if (prefs.contains(manifestPermission)) prefs.edit().remove(manifestPermission).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = BundleKeys.HISTORY_PREFS
        private const val NONE = 0
        private const val REQUESTED = 1
        private const val PERMANENTLY_DENIED = 2
    }
}
