package io.github.vivekkumar9798.permission.compose

import android.Manifest
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class PermissionFlowStateTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()

    private val rationaleFirst = PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)

    @Before fun declareCameraAndMicrophone() {
        // The library reports undeclared permissions as Unavailable, so give the test app a manifest entry.
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).requestedPermissions =
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    }

    private fun grant(vararg permissions: String) = shadowOf(app).grantPermissions(*permissions)

    private fun setState(
        permissions: List<Permission> = listOf(Permission.CAMERA),
        options: PermissionOptions = PermissionOptions.DEFAULT,
        withPrompts: Boolean = false,
        results: MutableList<PermissionResult> = mutableListOf(),
    ): () -> PermissionFlowState {
        lateinit var state: PermissionFlowState
        compose.setContent {
            state = rememberMultiplePermissionsState(permissions, options) { results += it }
            if (withPrompts) PermissionPrompts(state)
        }
        compose.waitForIdle()
        return { state }
    }

    @Test fun startsWithTheCurrentStatus() {
        val state = setState()
        assertEquals(PermissionStatus.NotRequested, state().status)
        assertFalse(state().allGranted)
        assertFalse(state().isRequesting)
        assertNull(state().prompt)
    }

    @Test fun alreadyGrantedIsReportedAsGranted() {
        grant(Manifest.permission.CAMERA)
        val state = setState()
        assertTrue(state().allGranted)
        assertTrue(state().allUsable)
    }

    @Test fun aGrantedRequestFinishesWithAResult() {
        val results = mutableListOf<PermissionResult>()
        val state = setState(results = results)

        compose.runOnIdle { state().launchRequest(tag = "scan") }
        assertTrue(state().isRequesting)

        grant(Manifest.permission.CAMERA)
        compose.runOnIdle { state().onRuntimeResult(mapOf(Manifest.permission.CAMERA to true)) }

        assertEquals(1, results.size)
        assertTrue(results.single().allGranted)
        assertEquals("scan", results.single().tag)
        assertEquals(results.single(), state().lastResult)
        assertTrue(state().allGranted)
        assertFalse(state().isRequesting)
    }

    @Test fun aDeniedRequestUpdatesTheStatus() {
        val results = mutableListOf<PermissionResult>()
        val state = setState(options = PermissionOptions(maxRetries = 0), results = results)

        compose.runOnIdle { state().launchRequest() }
        compose.runOnIdle { state().onRuntimeResult(mapOf(Manifest.permission.CAMERA to false)) }

        assertFalse(results.single().allGranted)
        assertTrue(state().status is PermissionStatus.Denied || state().status is PermissionStatus.PermanentlyDenied)
    }

    @Test fun launchingTwiceStartsOneRequest() {
        val results = mutableListOf<PermissionResult>()
        val state = setState(results = results)

        compose.runOnIdle {
            state().launchRequest()
            state().launchRequest()
        }
        compose.runOnIdle { state().onRuntimeResult(mapOf(Manifest.permission.CAMERA to false)) }
        assertEquals(1, results.size)
    }

    @Test fun aRationaleIsShownBeforeTheSystemDialog() {
        val state = setState(options = rationaleFirst, withPrompts = true)

        compose.runOnIdle { state().launchRequest() }
        compose.waitForIdle()

        assertTrue(state().prompt is PermissionPrompt.Rationale)
        compose.onNodeWithText("Permission needed").assertIsDisplayed()
        compose.onNodeWithText("Camera access is needed for this feature.").assertIsDisplayed()
    }

    @Test fun continuingFromTheRationaleClosesIt() {
        val state = setState(options = rationaleFirst, withPrompts = true)
        compose.runOnIdle { state().launchRequest() }
        compose.waitForIdle()

        compose.onNodeWithText("Continue").performClick()
        compose.waitForIdle()

        assertNull(state().prompt)
        assertTrue("the system dialog should be next", state().isRequesting)
    }

    @Test fun notNowCancelsTheRequest() {
        val results = mutableListOf<PermissionResult>()
        val state = setState(options = rationaleFirst, withPrompts = true, results = results)
        compose.runOnIdle { state().launchRequest() }
        compose.waitForIdle()

        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()

        assertNull(state().prompt)
        assertFalse(state().isRequesting)
        assertFalse(results.single().allGranted)
    }

    @Test fun cancelDropsThePrompt() {
        val state = setState(options = rationaleFirst, withPrompts = true)
        compose.runOnIdle { state().launchRequest() }
        compose.waitForIdle()

        compose.runOnIdle { state().cancel() }
        compose.waitForIdle()

        assertNull(state().prompt)
        assertFalse(state().isRequesting)
        compose.onNodeWithText("Permission needed").assertDoesNotExist()
    }

    @Test fun aCustomPromptReplacesTheDefaultOne() {
        lateinit var state: PermissionFlowState
        compose.setContent {
            state = rememberPermissionState(Permission.CAMERA, rationaleFirst)
            PermissionPrompts(state) { prompt, _ -> Text("custom ${prompt::class.simpleName}") }
        }
        compose.runOnIdle { state.launchRequest() }
        compose.onNodeWithText("custom Rationale").assertIsDisplayed()
        compose.onNodeWithText("Permission needed").assertDoesNotExist()
    }

    @Test fun severalPermissionsShowAChipEach() {
        val state = setState(listOf(Permission.CAMERA, Permission.MICROPHONE), rationaleFirst, withPrompts = true)
        compose.runOnIdle { state().launchRequest() }
        compose.onNodeWithText("Camera").assertIsDisplayed()
        compose.onNodeWithText("Microphone").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "es")
    fun theDefaultPromptFollowsTheLocale() {
        val state = setState(listOf(Permission.CAMERA, Permission.MICROPHONE), rationaleFirst, withPrompts = true)
        compose.runOnIdle { state().launchRequest() }
        compose.onNodeWithText("Permiso necesario").assertIsDisplayed()
        compose.onNodeWithText("Cámara").assertIsDisplayed()
        compose.onNodeWithText("Micrófono").assertIsDisplayed()
    }

    @Test fun refreshPicksUpChangesMadeOutsideTheFlow() {
        val state = setState()
        assertFalse(state().allGranted)
        grant(Manifest.permission.CAMERA)
        compose.runOnIdle { state().refresh() }
        assertTrue(state().allGranted)
    }

    @Test fun rememberPermissionStatusReadsTheStatus() {
        grant(Manifest.permission.CAMERA)
        var status: PermissionStatus? = null
        compose.setContent { status = rememberPermissionStatus(Permission.CAMERA) }
        compose.waitForIdle()
        assertEquals(PermissionStatus.Granted, status)
    }

    @Test fun anUndeclaredPermissionIsUnavailable() {
        val state = setState(listOf(Permission.CALENDAR_READ))
        assertTrue(state().status is PermissionStatus.Unavailable)
    }

    @Test fun aRunningRequestSurvivesStateRestoration() {
        val restoration = StateRestorationTester(compose)
        val results = mutableListOf<PermissionResult>()
        var state: PermissionFlowState? = null
        restoration.setContent { state = rememberPermissionState(Permission.CAMERA) { results += it } }
        compose.waitForIdle()

        val before = state
        compose.runOnIdle { before!!.launchRequest() }
        assertTrue(before!!.isRequesting)

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        val after = state!!
        assertTrue("state should be rebuilt from the saved bundle", after !== before)
        assertTrue("the restored state should still be waiting for the system dialog", after.isRequesting)

        grant(Manifest.permission.CAMERA)
        compose.runOnIdle { after.onRuntimeResult(mapOf(Manifest.permission.CAMERA to true)) }
        assertTrue(results.last().allGranted)
    }
}
