package io.github.vivekkumar9798.permission.strings

import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.model.Permission

public object VRPermissionStrings {
    public object Labels {
        public const val CAMERA: String = "Camera"
        public const val MICROPHONE: String = "Microphone"
        public const val LOCATION_FINE: String = "Precise location"
        public const val LOCATION_COARSE: String = "Approximate location"
        public const val LOCATION_BACKGROUND: String = "Background location"
        public const val MEDIA_LOCATION: String = "Photo location"
        public const val CONTACTS_READ: String = "Contacts"
        public const val CONTACTS_WRITE: String = "Edit contacts"
        public const val GET_ACCOUNTS: String = "Accounts"
        public const val CALENDAR_READ: String = "Calendar"
        public const val CALENDAR_WRITE: String = "Edit calendar"
        public const val PHONE_STATE: String = "Phone state"
        public const val PHONE_NUMBERS: String = "Phone numbers"
        public const val CALL_PHONE: String = "Phone calls"
        public const val ANSWER_PHONE_CALLS: String = "Answer calls"
        public const val CALL_LOG_READ: String = "Call log"
        public const val CALL_LOG_WRITE: String = "Edit call log"
        public const val SMS_SEND: String = "Send SMS"
        public const val SMS_READ: String = "Read SMS"
        public const val SMS_RECEIVE: String = "Receive SMS"
        public const val MMS_RECEIVE: String = "Receive MMS"
        public const val READ_MEDIA_IMAGES: String = "Photos"
        public const val READ_MEDIA_VIDEO: String = "Videos"
        public const val READ_MEDIA_VISUAL: String = "Photos and videos"
        public const val READ_MEDIA_AUDIO: String = "Music and audio"
        public const val STORAGE_READ: String = "Storage"
        public const val STORAGE_WRITE: String = "Storage (write)"
        public const val NOTIFICATIONS: String = "Notifications"
        public const val BLUETOOTH_SCAN: String = "Bluetooth scan"
        public const val BLUETOOTH_CONNECT: String = "Bluetooth connect"
        public const val BLUETOOTH_ADVERTISE: String = "Bluetooth advertise"
        public const val NEARBY_WIFI_DEVICES: String = "Nearby Wi-Fi devices"
        public const val UWB_RANGING: String = "Ultra-wideband"
        public const val RANGING: String = "Device ranging"
        public const val LOCAL_NETWORK: String = "Local network"
        public const val ACTIVITY_RECOGNITION: String = "Physical activity"
        public const val BODY_SENSORS: String = "Body sensors"
        public const val BODY_SENSORS_BACKGROUND: String = "Body sensors in background"

        public const val OVERLAY: String = "Display over other apps"
        public const val WRITE_SETTINGS: String = "Modify system settings"
        public const val EXACT_ALARM: String = "Alarms and reminders"
        public const val IGNORE_BATTERY_OPTIMIZATIONS: String = "Unrestricted battery use"
        public const val FULL_SCREEN_INTENT: String = "Full-screen notifications"
        public const val MANAGE_ALL_FILES: String = "All files access"
        public const val INSTALL_PACKAGES: String = "Install unknown apps"
        public const val USAGE_STATS: String = "Usage access"
        public const val NOTIFICATION_POLICY: String = "Do Not Disturb access"
        public const val NOTIFICATION_LISTENER: String = "Notification access"
        public const val ACCESSIBILITY_SERVICE: String = "Accessibility service"
    }

    public object PolicySummaries {
        public const val NONE: String = "No Play policy restriction."
        public const val SMS_CALL_LOG: String =
            "Only for the default SMS, Phone or Assistant handler, or an approved exception. Requires the Permissions Declaration Form."
        public const val BACKGROUND_LOCATION: String =
            "Must be needed for a core feature, with prominent in-app disclosure, and declared in Play Console with a video."
        public const val PHOTO_VIDEO: String =
            "Only apps whose core purpose needs broad photo or video access. Others must use the Android photo picker."
        public const val ALL_FILES_ACCESS: String =
            "Only for file managers, backup and restore, antivirus, document management and similar core uses. Requires declaration."
        public const val EXACT_ALARM: String =
            "USE_EXACT_ALARM is only for alarm clock and calendar apps. Others use SCHEDULE_EXACT_ALARM, which the user must allow."
        public const val FULL_SCREEN_INTENT: String =
            "Granted by default only to calling and alarm apps on Android 14+. Others must ask the user. Requires declaration."
        public const val ACCESSIBILITY: String =
            "AccessibilityService use must be disclosed and declared. Tools not built for accessibility need prominent disclosure."
        public const val BATTERY_OPTIMIZATION: String =
            "Asking directly is allowed only when the app's core function is badly affected by Doze. Otherwise open the battery settings list."
        public const val INSTALL_PACKAGES: String =
            "Only apps whose core purpose is sending, receiving or enabling installation of other apps. Requires declaration."
        public const val HEALTH: String = "Health data permissions require the Health apps declaration in Play Console."
        public const val LOCAL_NETWORK: String =
            "Apps targeting Android 17+ that use ACCESS_LOCAL_NETWORK must declare it. Prefer system device pickers when possible."
        public const val SENSITIVE_ACCESS: String = "User-granted special access. Needs clear in-app disclosure of why the app needs it."
    }

    public object PolicyUrls {
        private const val PLAY = "https://support.google.com/googleplay/android-developer/answer/"
        public const val SMS_CALL_LOG: String = PLAY + "10208820"
        public const val BACKGROUND_LOCATION: String = PLAY + "9799150"
        public const val PHOTO_VIDEO: String = PLAY + "16935362"
        public const val ALL_FILES_ACCESS: String = PLAY + "10467955"
        public const val EXACT_ALARM: String = PLAY + "9888170"
        public const val FULL_SCREEN_INTENT: String = PLAY + "13392821"
        public const val ACCESSIBILITY: String = PLAY + "10964491"
        public const val BATTERY_OPTIMIZATION: String = "https://developer.android.com/training/monitoring-device-state/doze-standby#exemption-cases"
        public const val INSTALL_PACKAGES: String = PLAY + "12085295"
        public const val HEALTH: String = PLAY + "12991134"
        public const val LOCAL_NETWORK: String = PLAY + "16935362"
        public const val SENSITIVE_ACCESS: String = PLAY + "9888170"
    }

    public object Messages {
        public const val LOG_TAG: String = "VRPermission"
        public const val WITH_CONTEXT_NOT_ACTIVITY: String =
            "VRPermission.with(context) needs a FragmentActivity (for example AppCompatActivity) context"
        public const val BUILDER_NO_PERMISSIONS: String = "Call setPermissions() before check()"
        public const val BUILDER_NO_LISTENER: String = "Call setPermissionListener() before check()"
        public const val INVALID_STRING_RES: String = "Invalid string resource id"
        public const val EMPTY_REQUEST: String = "A permission request needs at least one permission"
        public const val FLOW_ALREADY_RUNNING: String = "A flow is already running"
        public const val RUNTIME_LAUNCHER_NOT_READY: String = "Permission launcher not ready"
        public const val SETTINGS_LAUNCHER_NOT_READY: String = "Settings launcher not ready"

        public const val BLANK_MANIFEST_PERMISSION: String = "A manifest permission name cannot be blank"
        public const val INVALID_TAG: String = "A request tag cannot be blank"

        public fun invalidMaxRetries(value: Int): String = "maxRetries must be between 0 and $MAX_RETRIES_LIMIT, was $value"

        public fun specialNotRuntime(manifest: String, special: Any?): String =
            "$manifest is not a runtime permission and cannot be requested with a dialog. Use Permission.$special instead"

        public fun invalidComponent(component: String): String =
            "Component \"$component\" must look like \"com.example.app/.MyService\""

        public fun notDeclared(permission: Any?): String =
            "$permission is not declared in AndroidManifest.xml, so it is reported as Unavailable(NOT_DECLARED)"

        public const val MAX_RETRIES_LIMIT: Int = 5

        public fun noActivity(target: Any?): String = "no activity for $target"

        public fun notAllowed(target: Any?): String = "not allowed to open $target"

        public fun start(request: Any?): String = "start $request"

        public fun effect(effect: Any?): String = "effect $effect"

        public fun runtimeLaunchFailed(error: Throwable): String = "runtime launch failed: $error"

        public fun requestAfterStateSaved(request: Any?): String = "request after state was saved, reporting failure: $request"

        public fun finished(result: Any?): String = "finished $result"

        public fun eventListenerFailed(error: Throwable): String = "eventListener threw, ignoring it: $error"
    }
}
