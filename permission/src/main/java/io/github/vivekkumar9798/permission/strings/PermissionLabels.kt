package io.github.vivekkumar9798.permission.strings

import androidx.annotation.StringRes
import io.github.vivekkumar9798.permission.R
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.SpecialKind

/**
 * Maps each built-in permission to its translatable label resource.
 * Custom permissions made with [Permission.runtime] have no resource and fall back to [Permission.label].
 */
internal object PermissionLabels {
    private val runtime: Map<String, Int> by lazy {
        mapOf(
            PermissionIds.CAMERA to R.string.vrp_label_camera,
            PermissionIds.MICROPHONE to R.string.vrp_label_microphone,
            PermissionIds.LOCATION_FINE to R.string.vrp_label_location_fine,
            PermissionIds.LOCATION_COARSE to R.string.vrp_label_location_coarse,
            PermissionIds.LOCATION_BACKGROUND to R.string.vrp_label_location_background,
            PermissionIds.MEDIA_LOCATION to R.string.vrp_label_media_location,
            PermissionIds.CONTACTS_READ to R.string.vrp_label_contacts_read,
            PermissionIds.CONTACTS_WRITE to R.string.vrp_label_contacts_write,
            PermissionIds.GET_ACCOUNTS to R.string.vrp_label_get_accounts,
            PermissionIds.CALENDAR_READ to R.string.vrp_label_calendar_read,
            PermissionIds.CALENDAR_WRITE to R.string.vrp_label_calendar_write,
            PermissionIds.PHONE_STATE to R.string.vrp_label_phone_state,
            PermissionIds.PHONE_NUMBERS to R.string.vrp_label_phone_numbers,
            PermissionIds.CALL_PHONE to R.string.vrp_label_call_phone,
            PermissionIds.ANSWER_PHONE_CALLS to R.string.vrp_label_answer_phone_calls,
            PermissionIds.CALL_LOG_READ to R.string.vrp_label_call_log_read,
            PermissionIds.CALL_LOG_WRITE to R.string.vrp_label_call_log_write,
            PermissionIds.SMS_SEND to R.string.vrp_label_sms_send,
            PermissionIds.SMS_READ to R.string.vrp_label_sms_read,
            PermissionIds.SMS_RECEIVE to R.string.vrp_label_sms_receive,
            PermissionIds.MMS_RECEIVE to R.string.vrp_label_mms_receive,
            PermissionIds.READ_MEDIA_IMAGES to R.string.vrp_label_read_media_images,
            PermissionIds.READ_MEDIA_VIDEO to R.string.vrp_label_read_media_video,
            PermissionIds.READ_MEDIA_VISUAL to R.string.vrp_label_read_media_visual,
            PermissionIds.READ_MEDIA_AUDIO to R.string.vrp_label_read_media_audio,
            PermissionIds.STORAGE_READ to R.string.vrp_label_storage_read,
            PermissionIds.STORAGE_WRITE to R.string.vrp_label_storage_write,
            PermissionIds.NOTIFICATIONS to R.string.vrp_label_notifications,
            PermissionIds.BLUETOOTH_SCAN to R.string.vrp_label_bluetooth_scan,
            PermissionIds.BLUETOOTH_CONNECT to R.string.vrp_label_bluetooth_connect,
            PermissionIds.BLUETOOTH_ADVERTISE to R.string.vrp_label_bluetooth_advertise,
            PermissionIds.NEARBY_WIFI_DEVICES to R.string.vrp_label_nearby_wifi_devices,
            PermissionIds.UWB_RANGING to R.string.vrp_label_uwb_ranging,
            PermissionIds.RANGING to R.string.vrp_label_ranging,
            PermissionIds.LOCAL_NETWORK to R.string.vrp_label_local_network,
            PermissionIds.ACTIVITY_RECOGNITION to R.string.vrp_label_activity_recognition,
            PermissionIds.BODY_SENSORS to R.string.vrp_label_body_sensors,
            PermissionIds.BODY_SENSORS_BACKGROUND to R.string.vrp_label_body_sensors_background,
        )
    }

    @StringRes
    fun resFor(permission: Permission): Int? = when (permission) {
        is Permission.Runtime -> runtime[permission.id]
        is Permission.Special -> resFor(permission.kind)
    }

    @StringRes
    fun resFor(kind: SpecialKind): Int = when (kind) {
        SpecialKind.OVERLAY -> R.string.vrp_label_special_overlay
        SpecialKind.WRITE_SETTINGS -> R.string.vrp_label_special_write_settings
        SpecialKind.EXACT_ALARM -> R.string.vrp_label_special_exact_alarm
        SpecialKind.IGNORE_BATTERY_OPTIMIZATIONS -> R.string.vrp_label_special_ignore_battery_optimizations
        SpecialKind.FULL_SCREEN_INTENT -> R.string.vrp_label_special_full_screen_intent
        SpecialKind.MANAGE_ALL_FILES -> R.string.vrp_label_special_manage_all_files
        SpecialKind.INSTALL_PACKAGES -> R.string.vrp_label_special_install_packages
        SpecialKind.USAGE_STATS -> R.string.vrp_label_special_usage_stats
        SpecialKind.NOTIFICATION_POLICY -> R.string.vrp_label_special_notification_policy
        SpecialKind.NOTIFICATION_LISTENER -> R.string.vrp_label_special_notification_listener
        SpecialKind.ACCESSIBILITY_SERVICE -> R.string.vrp_label_special_accessibility_service
    }
}
