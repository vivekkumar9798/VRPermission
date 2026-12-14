package io.github.vivekkumar9798.permission.model

sealed class PermissionStatus {
    object Granted : PermissionStatus() {
        override fun toString() = "Granted"
    }

    data class Limited(val reason: LimitedReason?) : PermissionStatus()

    object NotRequested : PermissionStatus() {
        override fun toString() = "NotRequested"
    }

    data class Denied(val shouldShowRationale: Boolean) : PermissionStatus()

    object PermanentlyDenied : PermissionStatus() {
        override fun toString() = "PermanentlyDenied"
    }

    object SettingsRequired : PermissionStatus() {
        override fun toString() = "SettingsRequired"
    }

    data class Unavailable(val reason: UnavailableReason) : PermissionStatus()

    val isGranted: Boolean get() = this === Granted

    val isUsable: Boolean get() = this === Granted || this is Limited

    val requiresSettings: Boolean get() = this === PermanentlyDenied || this === SettingsRequired

    val canRequest: Boolean get() = this === NotRequested || this is Denied || this is Limited
}

enum class UnavailableReason {
    NOT_DECLARED,

    NOT_SUPPORTED,

    REQUEST_FAILED,
}
