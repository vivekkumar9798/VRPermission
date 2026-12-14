package io.github.vivekkumar9798.permission.engine

import android.Manifest
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.LimitedReason
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.UnavailableReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StatusEvaluatorTest {
    private val env = FakeEnvironment()
    private val evaluator = StatusEvaluator(env)

    @Test fun notRequestedBeforeAnyRequest() {
        assertEquals(PermissionStatus.NotRequested, evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun grantedWhenSystemGranted() {
        env.granted += Manifest.permission.CAMERA
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun deniedWithRationale() {
        env.rationale += Manifest.permission.CAMERA
        assertEquals(PermissionStatus.Denied(true), evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun deniedWithoutRationaleAfterRequest() {
        env.history.markRequested(Manifest.permission.CAMERA)
        assertEquals(PermissionStatus.Denied(false), evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun permanentlyDeniedFromHistory() {
        env.history.markPermanentlyDenied(Manifest.permission.CAMERA)
        assertEquals(PermissionStatus.PermanentlyDenied, evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun grantClearsHistorySoLaterRevokeIsFresh() {
        env.history.markPermanentlyDenied(Manifest.permission.CAMERA)
        env.granted += Manifest.permission.CAMERA
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.CAMERA))
        env.granted.clear()
        assertEquals(PermissionStatus.NotRequested, evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun notDeclaredIsUnavailable() {
        env.declared = mutableSetOf()
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), evaluator.evaluate(Permission.CAMERA))
    }

    @Test fun selectedPhotosIsLimitedOnAndroid14() {
        env.granted += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        assertEquals(PermissionStatus.Limited(LimitedReason.SELECTED_MEDIA), evaluator.evaluate(Permission.READ_MEDIA_IMAGES))
    }

    @Test fun approximateLocationIsLimited() {
        env.granted += Manifest.permission.ACCESS_COARSE_LOCATION
        assertEquals(PermissionStatus.Limited(LimitedReason.APPROXIMATE_LOCATION), evaluator.evaluate(Permission.LOCATION_FINE))
    }

    @Test fun notificationsBelow13UseLegacyCheck() {
        env.apiLevel = ApiLevel(30, 36)
        env.notificationsEnabled = false
        assertEquals(PermissionStatus.SettingsRequired, evaluator.evaluate(Permission.NOTIFICATIONS))
        env.notificationsEnabled = true
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.NOTIFICATIONS))
    }

    @Test fun notNeededPermissionsAreGranted() {
        env.apiLevel = ApiLevel(28, 36)
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.ACTIVITY_RECOGNITION))
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.BLUETOOTH_CONNECT))
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.LOCAL_NETWORK))
    }

    @Test fun unsupportedFeature() {
        env.apiLevel = ApiLevel(30, 36)
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_SUPPORTED), evaluator.evaluate(Permission.UWB_RANGING))
    }

    @Test fun specialStates() {
        assertEquals(PermissionStatus.SettingsRequired, evaluator.evaluate(Permission.OVERLAY))
        env.specialGranted += Permission.OVERLAY.id
        assertEquals(PermissionStatus.Granted, evaluator.evaluate(Permission.OVERLAY))
        env.unsupportedSpecial += Permission.MANAGE_ALL_FILES.id
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_SUPPORTED), evaluator.evaluate(Permission.MANAGE_ALL_FILES))
    }

    @Test fun specialNotDeclared() {
        env.declared = mutableSetOf()
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), evaluator.evaluate(Permission.EXACT_ALARM))
        assertFalse(evaluator.evaluate(Permission.IGNORE_BATTERY_OPTIMIZATIONS) is PermissionStatus.Unavailable)
    }

    @Test fun exactAlarmAcceptsEitherDeclaration() {
        env.declared = mutableSetOf(Manifest.permission.USE_EXACT_ALARM)
        assertEquals(PermissionStatus.SettingsRequired, evaluator.evaluate(Permission.EXACT_ALARM))
    }

    @Test fun rationaleAgainClearsPermanentMark() {
        env.history.markPermanentlyDenied(Manifest.permission.CAMERA)
        env.rationale += Manifest.permission.CAMERA
        assertEquals(PermissionStatus.Denied(true), evaluator.evaluate(Permission.CAMERA))
        assertFalse(Manifest.permission.CAMERA in env.history.permanent)
    }
}
