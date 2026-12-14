package io.github.vivekkumar9798.permission.ui

import androidx.annotation.DrawableRes
import io.github.vivekkumar9798.permission.R
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.SpecialKind

public object PermissionIcons {
    @DrawableRes
    public fun iconFor(permission: Permission): Int = when (permission) {
        is Permission.Special -> when (permission.kind) {
            SpecialKind.OVERLAY -> R.drawable.vrp_ic_layers
            SpecialKind.EXACT_ALARM -> R.drawable.vrp_ic_alarm
            SpecialKind.IGNORE_BATTERY_OPTIMIZATIONS -> R.drawable.vrp_ic_battery
            SpecialKind.FULL_SCREEN_INTENT, SpecialKind.NOTIFICATION_LISTENER, SpecialKind.NOTIFICATION_POLICY ->
                R.drawable.vrp_ic_notifications
            SpecialKind.MANAGE_ALL_FILES -> R.drawable.vrp_ic_folder
            else -> R.drawable.vrp_ic_shield
        }
        Permission.CAMERA -> R.drawable.vrp_ic_camera
        Permission.MICROPHONE -> R.drawable.vrp_ic_mic
        Permission.LOCATION_FINE, Permission.LOCATION_COARSE, Permission.LOCATION_BACKGROUND, Permission.MEDIA_LOCATION ->
            R.drawable.vrp_ic_location
        Permission.READ_MEDIA_IMAGES, Permission.READ_MEDIA_VIDEO, Permission.READ_MEDIA_VISUAL -> R.drawable.vrp_ic_photo
        Permission.READ_MEDIA_AUDIO -> R.drawable.vrp_ic_music
        Permission.STORAGE_READ, Permission.STORAGE_WRITE -> R.drawable.vrp_ic_folder
        Permission.NOTIFICATIONS -> R.drawable.vrp_ic_notifications
        Permission.CONTACTS_READ, Permission.CONTACTS_WRITE, Permission.GET_ACCOUNTS -> R.drawable.vrp_ic_person
        Permission.CALENDAR_READ, Permission.CALENDAR_WRITE -> R.drawable.vrp_ic_calendar
        Permission.PHONE_STATE, Permission.PHONE_NUMBERS, Permission.CALL_PHONE, Permission.ANSWER_PHONE_CALLS,
        Permission.CALL_LOG_READ, Permission.CALL_LOG_WRITE -> R.drawable.vrp_ic_phone
        Permission.SMS_SEND, Permission.SMS_READ, Permission.SMS_RECEIVE, Permission.MMS_RECEIVE -> R.drawable.vrp_ic_sms
        Permission.BLUETOOTH_SCAN, Permission.BLUETOOTH_CONNECT, Permission.BLUETOOTH_ADVERTISE, Permission.UWB_RANGING,
        Permission.RANGING -> R.drawable.vrp_ic_bluetooth
        Permission.NEARBY_WIFI_DEVICES, Permission.LOCAL_NETWORK -> R.drawable.vrp_ic_wifi
        Permission.ACTIVITY_RECOGNITION -> R.drawable.vrp_ic_activity
        Permission.BODY_SENSORS, Permission.BODY_SENSORS_BACKGROUND -> R.drawable.vrp_ic_heart
        else -> R.drawable.vrp_ic_shield
    }

    @DrawableRes
    public fun iconFor(prompt: PermissionPrompt): Int {
        val icons = prompt.permissions.map(::iconFor).distinct()
        return if (icons.size == 1) icons.first() else R.drawable.vrp_ic_shield
    }
}
