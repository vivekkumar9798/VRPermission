package io.github.vivekkumar9798.permission.strings

import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.model.Permission

object VRPermissionStrings {
    object Labels {
        const val CAMERA = "Camera"
        const val MICROPHONE = "Microphone"
        const val LOCATION_FINE = "Precise location"
        const val LOCATION_COARSE = "Approximate location"
        const val LOCATION_BACKGROUND = "Background location"
        const val MEDIA_LOCATION = "Photo location"
        const val CONTACTS_READ = "Contacts"
        const val CONTACTS_WRITE = "Edit contacts"
        const val GET_ACCOUNTS = "Accounts"
        const val CALENDAR_READ = "Calendar"
        const val CALENDAR_WRITE = "Edit calendar"
        const val PHONE_STATE = "Phone state"
        const val PHONE_NUMBERS = "Phone numbers"
        const val CALL_PHONE = "Phone calls"
        const val ANSWER_PHONE_CALLS = "Answer calls"
        const val CALL_LOG_READ = "Call log"
        const val CALL_LOG_WRITE = "Edit call log"
        const val SMS_SEND = "Send SMS"
        const val SMS_READ = "Read SMS"
        const val SMS_RECEIVE = "Receive SMS"
        const val MMS_RECEIVE = "Receive MMS"
        const val READ_MEDIA_IMAGES = "Photos"
        const val READ_MEDIA_VIDEO = "Videos"
        const val READ_MEDIA_VISUAL = "Photos and videos"
        const val READ_MEDIA_AUDIO = "Music and audio"
        const val STORAGE_READ = "Storage"
        const val STORAGE_WRITE = "Storage (write)"
        const val NOTIFICATIONS = "Notifications"
        const val BLUETOOTH_SCAN = "Bluetooth scan"
        const val BLUETOOTH_CONNECT = "Bluetooth connect"
        const val BLUETOOTH_ADVERTISE = "Bluetooth advertise"
        const val NEARBY_WIFI_DEVICES = "Nearby Wi-Fi devices"
        const val UWB_RANGING = "Ultra-wideband"
        const val RANGING = "Device ranging"
        const val LOCAL_NETWORK = "Local network"
        const val ACTIVITY_RECOGNITION = "Physical activity"
        const val BODY_SENSORS = "Body sensors"
        const val BODY_SENSORS_BACKGROUND = "Body sensors in background"

        const val OVERLAY = "Display over other apps"
        const val WRITE_SETTINGS = "Modify system settings"
        const val EXACT_ALARM = "Alarms and reminders"
        const val IGNORE_BATTERY_OPTIMIZATIONS = "Unrestricted battery use"
        const val FULL_SCREEN_INTENT = "Full-screen notifications"
        const val MANAGE_ALL_FILES = "All files access"
        const val INSTALL_PACKAGES = "Install unknown apps"
        const val USAGE_STATS = "Usage access"
        const val NOTIFICATION_POLICY = "Do Not Disturb access"
        const val NOTIFICATION_LISTENER = "Notification access"
        const val ACCESSIBILITY_SERVICE = "Accessibility service"
    }

    object PolicySummaries {
        const val NONE = "No Play policy restriction."
        const val SMS_CALL_LOG =
            "Only for the default SMS, Phone or Assistant handler, or an approved exception. Requires the Permissions Declaration Form."
        const val BACKGROUND_LOCATION =
            "Must be needed for a core feature, with prominent in-app disclosure, and declared in Play Console with a video."
        const val PHOTO_VIDEO =
            "Only apps whose core purpose needs broad photo or video access. Others must use the Android photo picker."
        const val ALL_FILES_ACCESS =
            "Only for file managers, backup and restore, antivirus, document management and similar core uses. Requires declaration."
        const val EXACT_ALARM =
            "USE_EXACT_ALARM is only for alarm clock and calendar apps. Others use SCHEDULE_EXACT_ALARM, which the user must allow."
        const val FULL_SCREEN_INTENT =
            "Granted by default only to calling and alarm apps on Android 14+. Others must ask the user. Requires declaration."
        const val ACCESSIBILITY =
            "AccessibilityService use must be disclosed and declared. Tools not built for accessibility need prominent disclosure."
        const val BATTERY_OPTIMIZATION =
            "Asking directly is allowed only when the app's core function is badly affected by Doze. Otherwise open the battery settings list."
        const val INSTALL_PACKAGES =
            "Only apps whose core purpose is sending, receiving or enabling installation of other apps. Requires declaration."
        const val HEALTH = "Health data permissions require the Health apps declaration in Play Console."
        const val LOCAL_NETWORK =
            "Apps targeting Android 17+ that use ACCESS_LOCAL_NETWORK must declare it. Prefer system device pickers when possible."
        const val SENSITIVE_ACCESS = "User-granted special access. Needs clear in-app disclosure of why the app needs it."
    }

    object PolicyUrls {
        private const val PLAY = "https://support.google.com/googleplay/android-developer/answer/"
        const val SMS_CALL_LOG = PLAY + "10208820"
        const val BACKGROUND_LOCATION = PLAY + "9799150"
        const val PHOTO_VIDEO = PLAY + "16935362"
        const val ALL_FILES_ACCESS = PLAY + "10467955"
        const val EXACT_ALARM = PLAY + "9888170"
        const val FULL_SCREEN_INTENT = PLAY + "13392821"
        const val ACCESSIBILITY = PLAY + "10964491"
        const val BATTERY_OPTIMIZATION = "https://developer.android.com/training/monitoring-device-state/doze-standby#exemption-cases"
        const val INSTALL_PACKAGES = PLAY + "12085295"
        const val HEALTH = PLAY + "12991134"
        const val LOCAL_NETWORK = PLAY + "16935362"
        const val SENSITIVE_ACCESS = PLAY + "9888170"
    }

    object Messages {
        const val LOG_TAG = "VRPermission"
        const val WITH_CONTEXT_NOT_ACTIVITY =
            "VRPermission.with(context) needs a FragmentActivity (for example AppCompatActivity) context"
        const val BUILDER_NO_PERMISSIONS = "Call setPermissions() before check()"
        const val BUILDER_NO_LISTENER = "Call setPermissionListener() before check()"
        const val INVALID_STRING_RES = "Invalid string resource id"
        const val EMPTY_REQUEST = "A permission request needs at least one permission"
        const val FLOW_ALREADY_RUNNING = "A flow is already running"
        const val RUNTIME_LAUNCHER_NOT_READY = "Permission launcher not ready"
        const val SETTINGS_LAUNCHER_NOT_READY = "Settings launcher not ready"

        const val BLANK_MANIFEST_PERMISSION = "A manifest permission name cannot be blank"
        const val INVALID_TAG = "A request tag cannot be blank"

        fun invalidMaxRetries(value: Int): String = "maxRetries must be between 0 and $MAX_RETRIES_LIMIT, was $value"

        fun specialNotRuntime(manifest: String, special: Any?): String =
            "$manifest is not a runtime permission and cannot be requested with a dialog. Use Permission.$special instead"

        fun invalidComponent(component: String): String =
            "Component \"$component\" must look like \"com.example.app/.MyService\""

        fun notDeclared(permission: Any?): String =
            "$permission is not declared in AndroidManifest.xml, so it is reported as Unavailable(NOT_DECLARED)"

        const val MAX_RETRIES_LIMIT = 5

        fun noActivity(target: Any?): String = "no activity for $target"

        fun notAllowed(target: Any?): String = "not allowed to open $target"

        fun start(request: Any?): String = "start $request"

        fun effect(effect: Any?): String = "effect $effect"

        fun runtimeLaunchFailed(error: Throwable): String = "runtime launch failed: $error"

        fun requestAfterStateSaved(request: Any?): String = "request after state was saved, reporting failure: $request"

        fun finished(result: Any?): String = "finished $result"
    }
}
