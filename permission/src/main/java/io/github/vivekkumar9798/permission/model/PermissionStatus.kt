package io.github.vivekkumar9798.permission.model

public sealed class PermissionStatus {
    public object Granted : PermissionStatus() {
        override fun toString(): String = "Granted"
    }

    public data class Limited(val reason: LimitedReason?) : PermissionStatus()

    public object NotRequested : PermissionStatus() {
        override fun toString(): String = "NotRequested"
    }

    public data class Denied(val shouldShowRationale: Boolean) : PermissionStatus()

    public object PermanentlyDenied : PermissionStatus() {
        override fun toString(): String = "PermanentlyDenied"
    }

    public object SettingsRequired : PermissionStatus() {
        override fun toString(): String = "SettingsRequired"
    }

    public data class Unavailable(val reason: UnavailableReason) : PermissionStatus()

    public val isGranted: Boolean get() = this === Granted

    public val isUsable: Boolean get() = this === Granted || this is Limited

    public val requiresSettings: Boolean get() = this === PermanentlyDenied || this === SettingsRequired

    public val canRequest: Boolean get() = this === NotRequested || this is Denied || this is Limited
}

public enum class UnavailableReason {
    NOT_DECLARED,

    NOT_SUPPORTED,

    REQUEST_FAILED,
}
