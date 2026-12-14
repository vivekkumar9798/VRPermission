package io.github.vivekkumar9798.permission.engine

import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission

internal interface PermissionEnvironment {
    val apiLevel: ApiLevel
    val history: PermissionHistory

    fun isGranted(manifestPermission: String): Boolean

    fun isDeclared(manifestPermission: String): Boolean

    fun shouldShowRationale(manifestPermission: String): Boolean

    fun specialState(permission: Permission.Special): SpecialState

    fun legacyCheck(check: Permission.LegacyCheck): Boolean

    fun elapsedMillis(): Long
}

internal enum class SpecialState { GRANTED, NOT_GRANTED, NOT_SUPPORTED }

internal interface PermissionHistory {
    fun wasRequested(manifestPermission: String): Boolean
    fun markRequested(manifestPermission: String)
    fun isPermanentlyDenied(manifestPermission: String): Boolean
    fun markPermanentlyDenied(manifestPermission: String)
    fun clearPermanentlyDenied(manifestPermission: String)
    fun clear(manifestPermission: String)
}

internal sealed class SettingsTarget {
    object AppDetails : SettingsTarget() {
        override fun toString() = "AppDetails"
    }

    object AppNotifications : SettingsTarget() {
        override fun toString() = "AppNotifications"
    }

    data class ForSpecial(val permission: Permission.Special) : SettingsTarget()
}
