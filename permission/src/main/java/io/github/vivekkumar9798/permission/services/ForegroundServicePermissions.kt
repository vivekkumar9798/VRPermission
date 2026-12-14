package io.github.vivekkumar9798.permission.services

import android.Manifest
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.model.Permission

public data class ForegroundServiceRequirement(
    val type: Int,
    val manifestPermissions: List<String>,
    val runtimeAnyOf: List<Permission>,
)

public object ForegroundServicePermissions {
    @JvmStatic
    public fun requirementFor(type: Int): ForegroundServiceRequirement {
        val (typePermission, anyOf) = when (type) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA ->
                Manifest.permission.FOREGROUND_SERVICE_CAMERA to listOf(Permission.CAMERA)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE ->
                Manifest.permission.FOREGROUND_SERVICE_MICROPHONE to listOf(Permission.MICROPHONE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION ->
                Manifest.permission.FOREGROUND_SERVICE_LOCATION to listOf(Permission.LOCATION_COARSE, Permission.LOCATION_FINE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH ->
                Manifest.permission.FOREGROUND_SERVICE_HEALTH to listOf(Permission.BODY_SENSORS, Permission.ACTIVITY_RECOGNITION)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE ->
                Manifest.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE to listOf(
                    Permission.BLUETOOTH_CONNECT,
                    Permission.BLUETOOTH_ADVERTISE,
                    Permission.BLUETOOTH_SCAN,
                    Permission.NEARBY_WIFI_DEVICES,
                    Permission.UWB_RANGING,
                )
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC -> Manifest.permission.FOREGROUND_SERVICE_DATA_SYNC to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK -> Manifest.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION -> Manifest.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL -> Manifest.permission.FOREGROUND_SERVICE_PHONE_CALL to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING -> Manifest.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE -> Manifest.permission.FOREGROUND_SERVICE_SPECIAL_USE to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED -> Manifest.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED to emptyList()
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING -> Manifest.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING to emptyList()
            else -> null to emptyList()
        }
        val manifest = listOfNotNull(Manifest.permission.FOREGROUND_SERVICE, typePermission)
        return ForegroundServiceRequirement(type, manifest, anyOf)
    }

    @JvmStatic
    public fun missingRuntimePermissions(context: Context, type: Int): List<Permission> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return emptyList()
        val anyOf = requirementFor(type).runtimeAnyOf
        if (anyOf.isEmpty()) return emptyList()
        val statuses = VRPermission.getPermissionStatuses(context, anyOf)
        return if (statuses.values.any { it.isUsable }) emptyList() else anyOf
    }

    @JvmStatic
    public fun missingManifestDeclarations(context: Context, type: Int): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyList()
        val required = requirementFor(type).manifestPermissions.filter {
            it == Manifest.permission.FOREGROUND_SERVICE || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        }
        val declared = io.github.vivekkumar9798.permission.platform.ManifestDeclarations.declared(context)
        return required.filterNot { it in declared }
    }

    @JvmStatic
    public fun canStart(context: Context, type: Int): Boolean =
        missingRuntimePermissions(context, type).isEmpty() && missingManifestDeclarations(context, type).isEmpty()
}
