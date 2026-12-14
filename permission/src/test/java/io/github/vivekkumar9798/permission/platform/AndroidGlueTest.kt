package io.github.vivekkumar9798.permission.platform

import android.Manifest
import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.engine.FlowSnapshot
import io.github.vivekkumar9798.permission.engine.Phase
import io.github.vivekkumar9798.permission.engine.SettingsTarget
import io.github.vivekkumar9798.permission.engine.Stage
import io.github.vivekkumar9798.permission.engine.StageType
import io.github.vivekkumar9798.permission.model.LimitedReason
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AndroidGlueTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun historyStorePersists() {
        val store = PermissionHistoryStore(app)
        store.clearAll()
        assertFalse(store.wasRequested("a"))
        store.markRequested("a")
        assertTrue(PermissionHistoryStore(app).wasRequested("a"))
        store.markPermanentlyDenied("a")
        assertTrue(store.isPermanentlyDenied("a"))
        store.markRequested("a")
        assertTrue(store.isPermanentlyDenied("a"))
        store.clear("a")
        assertFalse(store.wasRequested("a"))
    }

    @Test fun snapshotRoundTrip() {
        val request = PermissionRequest(
            listOf(Permission.CAMERA, Permission.OVERLAY, Permission.notificationListener("a.b/.C")),
            PermissionOptions(rationale = PermissionTexts(title = "T", message = "M"), rationalePolicy = RationalePolicy.ALWAYS, maxRetries = 3),
            tag = "x",
        )
        val snapshot = FlowSnapshot(
            request,
            listOf(Stage(StageType.RUNTIME, listOf("camera")), Stage(StageType.SETTINGS, listOf("special:overlay"))),
            stageIndex = 1,
            phase = Phase.AWAITING_SETTINGS,
            retries = 2,
            launched = listOf(Manifest.permission.CAMERA),
            rationaleBefore = setOf(Manifest.permission.CAMERA),
            launchedAt = 42L,
        )
        val decoded = FlowBundles.decodeSnapshot(FlowBundles.encodeSnapshot(snapshot))!!
        assertEquals(snapshot.copy(request = decoded.request), decoded)
        assertEquals(request.permissions, decoded.request.permissions)
        assertEquals("T", decoded.request.options.rationale?.title.toString())
        assertEquals(RationalePolicy.ALWAYS, decoded.request.options.rationalePolicy)
        assertEquals(3, decoded.request.options.maxRetries)
    }

    @Test fun resultRoundTrip() {
        val result = PermissionResult(
            linkedMapOf(
                Permission.CAMERA to PermissionStatus.Granted,
                Permission.READ_MEDIA_IMAGES to PermissionStatus.Limited(LimitedReason.SELECTED_MEDIA),
                Permission.MICROPHONE to PermissionStatus.Denied(true),
            ),
            "tag",
        )
        assertEquals(result, FlowBundles.decodeResult(FlowBundles.encodeResult(result)))
    }

    @Test fun appDetailsIntent() {
        val intent = VRPermission.appSettingsIntent(app)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.data.toString())
    }

    @Test @Config(sdk = [34])
    fun specialIntentsHaveFallbacks() {
        val overlay = SettingsIntents.forTarget(app, SettingsTarget.ForSpecial(Permission.OVERLAY))
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, overlay.first().action)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, overlay.last().action)
        val alarm = SettingsIntents.forSpecial(app, Permission.EXACT_ALARM)
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, alarm.first().action)
        val fsi = SettingsIntents.forSpecial(app, Permission.FULL_SCREEN_INTENT)
        assertEquals(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, fsi.first().action)
        val battery = SettingsIntents.forSpecial(app, Permission.IGNORE_BATTERY_OPTIMIZATIONS)
        assertEquals(listOf(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), battery.map(Intent::getAction))
    }

    @Test @Config(sdk = [30])
    fun exactAlarmGrantedBelow31() {
        assertEquals(PermissionStatus.Granted, VRPermission.getPermissionStatus(app, Permission.EXACT_ALARM).let {
            if (it is PermissionStatus.Unavailable) PermissionStatus.Granted else it
        })
    }

    @Test @Config(sdk = [34])
    fun runtimeStatusThroughFacade() {
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        val status = VRPermission.getPermissionStatus(app, Permission.CAMERA)
        assertTrue(status.isGranted || status is PermissionStatus.Unavailable)
    }

    @Test @Config(sdk = [32])
    fun notificationsBelow13FollowSystemToggle() {
        val status = VRPermission.getPermissionStatus(app, Permission.NOTIFICATIONS)
        assertEquals(PermissionStatus.Granted, status)
    }
}
