package io.github.vivekkumar9798.permission

import android.Manifest
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.LimitedReason
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PlayPolicy
import io.github.vivekkumar9798.permission.services.ForegroundServicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionCatalogTest {
    private fun resolve(p: Permission.Runtime, device: Int, target: Int = 37) = p.resolve(ApiLevel(device, target))

    @Test fun notificationsPerApi() {
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), resolve(Permission.NOTIFICATIONS, 33).required)
        assertTrue(resolve(Permission.NOTIFICATIONS, 32).required.isEmpty())
        assertTrue(resolve(Permission.NOTIFICATIONS, 34, target = 32).required.isEmpty())
    }

    @Test fun mediaPerApi() {
        assertEquals(listOf(Manifest.permission.READ_EXTERNAL_STORAGE), resolve(Permission.READ_MEDIA_IMAGES, 32).required)
        assertEquals(listOf(Manifest.permission.READ_MEDIA_IMAGES), resolve(Permission.READ_MEDIA_IMAGES, 33).required)
        assertTrue(resolve(Permission.READ_MEDIA_IMAGES, 33).partial.isEmpty())
        assertEquals(listOf(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED), resolve(Permission.READ_MEDIA_IMAGES, 34).partial)
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO),
            resolve(Permission.READ_MEDIA_VISUAL, 35).required,
        )
        assertEquals(3, resolve(Permission.STORAGE_READ, 34).required.size)
    }

    @Test fun storageWriteOnlyUntilP() {
        assertEquals(listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), resolve(Permission.STORAGE_WRITE, 28).required)
        assertTrue(resolve(Permission.STORAGE_WRITE, 29).required.isEmpty())
    }

    @Test fun bluetoothPerApi() {
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION), resolve(Permission.BLUETOOTH_SCAN, 30).required)
        assertEquals(listOf(Manifest.permission.BLUETOOTH_SCAN), resolve(Permission.BLUETOOTH_SCAN, 31).required)
        assertTrue(resolve(Permission.BLUETOOTH_CONNECT, 30).required.isEmpty())
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION), resolve(Permission.NEARBY_WIFI_DEVICES, 32).required)
        assertEquals(listOf(Manifest.permission.NEARBY_WIFI_DEVICES), resolve(Permission.NEARBY_WIFI_DEVICES, 33).required)
    }

    @Test fun backgroundLocationPerApi() {
        assertTrue(resolve(Permission.LOCATION_BACKGROUND, 28).required.isEmpty())
        assertEquals(listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), resolve(Permission.LOCATION_BACKGROUND, 29).required)
        assertTrue(Permission.LOCATION_BACKGROUND.isBackground)
        assertSame(Permission.LOCATION_COARSE, Permission.LOCATION_BACKGROUND.prerequisite)
    }

    @Test fun bodySensorsPerApi() {
        assertEquals(listOf(Manifest.permission.BODY_SENSORS), resolve(Permission.BODY_SENSORS, 35).required)
        assertEquals(listOf(Permission.HEALTH_READ_HEART_RATE), resolve(Permission.BODY_SENSORS, 36).required)
        assertTrue(resolve(Permission.BODY_SENSORS_BACKGROUND, 32).required.isEmpty())
        assertEquals(listOf(Manifest.permission.BODY_SENSORS_BACKGROUND), resolve(Permission.BODY_SENSORS_BACKGROUND, 33).required)
        assertEquals(listOf(Permission.HEALTH_READ_IN_BACKGROUND), resolve(Permission.BODY_SENSORS_BACKGROUND, 36).required)
    }

    @Test fun localNetworkOnlyFrom37() {
        assertTrue(resolve(Permission.LOCAL_NETWORK, 36).required.isEmpty())
        assertTrue(resolve(Permission.LOCAL_NETWORK, 37, target = 36).required.isEmpty())
        assertEquals(listOf(Manifest.permission.ACCESS_LOCAL_NETWORK), resolve(Permission.LOCAL_NETWORK, 37).required)
    }

    @Test fun locationFineAlsoAsksCoarse() {
        val r = resolve(Permission.LOCATION_FINE, 31)
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), r.all)
    }

    @Test fun idsRoundTrip() {
        Permission.all.forEach { assertSame(it, Permission.fromId(it.id)) }
        assertEquals(Permission.runtime("com.example.X"), Permission.fromId("custom:com.example.X"))
        val listener = Permission.notificationListener("com.example/.Listener")
        assertEquals(listener, Permission.fromId(listener.id))
        assertEquals("com.example/.Listener", (Permission.fromId(listener.id) as Permission.Special).component)
    }

    @Test fun manifestAliases() {
        assertSame(Permission.OVERLAY, Permission.fromManifest(Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertSame(Permission.NOTIFICATIONS, Permission.fromManifest(Manifest.permission.POST_NOTIFICATIONS))
        assertEquals("custom:com.example.P", Permission.fromManifest("com.example.P").id)
    }

    @Test fun restrictedPermissionsCarryPolicy() {
        assertEquals(PlayPolicy.SMS_CALL_LOG, Permission.SMS_READ.playPolicy)
        assertEquals(PlayPolicy.BACKGROUND_LOCATION, Permission.LOCATION_BACKGROUND.playPolicy)
        assertEquals(PlayPolicy.ALL_FILES_ACCESS, Permission.MANAGE_ALL_FILES.playPolicy)
        assertEquals(PlayPolicy.ACCESSIBILITY, Permission.accessibilityService().playPolicy)
        assertTrue(PlayPolicy.entries.filter { it != PlayPolicy.NONE }.all { it.policyUrl != null })
    }

    @Test fun resultHelpers() {
        val result = PermissionResult(
            linkedMapOf(
                Permission.CAMERA to PermissionStatus.Granted,
                Permission.READ_MEDIA_IMAGES to PermissionStatus.Limited(LimitedReason.SELECTED_MEDIA),
                Permission.MICROPHONE to PermissionStatus.PermanentlyDenied,
                Permission.OVERLAY to PermissionStatus.SettingsRequired,
            ),
        )
        assertEquals(listOf(Permission.CAMERA), result.granted)
        assertEquals(listOf(Permission.READ_MEDIA_IMAGES), result.limited)
        assertEquals(listOf(Permission.MICROPHONE, Permission.OVERLAY), result.denied)
        assertEquals(listOf(Permission.MICROPHONE, Permission.OVERLAY), result.requiresSettings)
        assertTrue(!result.allUsable)
    }

    @Test fun fgsRequirements() {
        val location = ForegroundServicePermissions.requirementFor(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        assertTrue(Manifest.permission.FOREGROUND_SERVICE_LOCATION in location.manifestPermissions)
        assertTrue(Permission.LOCATION_COARSE in location.runtimeAnyOf)
        val sync = ForegroundServicePermissions.requirementFor(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        assertTrue(sync.runtimeAnyOf.isEmpty())
    }
}
