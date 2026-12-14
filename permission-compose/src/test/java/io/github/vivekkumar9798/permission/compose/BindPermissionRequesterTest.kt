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
import io.github.vivekkumar9798.permission.core.PermissionRequester
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
class BindPermissionRequesterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Stands in for viewModelScope. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val requester = PermissionRequester(app)
    private val results = mutableListOf<PermissionResult>()

    private val rationaleFirst = PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)

    @Before fun declareCameraAndMicrophone() {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).requestedPermissions =
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    }

    @After fun tearDown() = scope.cancel()

    private fun requestFromViewModel(permission: Permission, options: PermissionOptions = rationaleFirst, tag: String? = null) =
        scope.launch { results += requester.request(permission, options, tag) }

    @Test fun aRationaleIsShownAndItsAnswerReachesTheViewModel() {
        compose.setContent { BindPermissionRequester(requester) }
        compose.runOnIdle { requestFromViewModel(Permission.CAMERA, tag = "scan") }

        compose.onNodeWithText("Permission needed").assertIsDisplayed()
        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()

        assertEquals("scan", results.single().tag)
        assertFalse(results.single().allGranted)
        assertTrue(requester.pending.value.isEmpty())
        compose.onNodeWithText("Permission needed").assertDoesNotExist()
    }

    @Test fun anAlreadyGrantedPermissionReturnsAtOnce() {
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        compose.setContent { BindPermissionRequester(requester) }
        compose.runOnIdle { requestFromViewModel(Permission.CAMERA, PermissionOptions.DEFAULT) }
        compose.waitForIdle()
        assertTrue(results.single().allGranted)
    }

    @Test fun aRequestWaitsUntilTheScreenIsShown() {
        compose.runOnIdle { requestFromViewModel(Permission.CAMERA) }
        assertTrue(requester.pending.value.single().isWaiting)

        compose.setContent { BindPermissionRequester(requester) }
        compose.onNodeWithText("Permission needed").assertIsDisplayed()
    }

    @Test fun cancellingInTheViewModelClosesThePrompt() {
        compose.setContent { BindPermissionRequester(requester) }
        val job = compose.runOnIdle { requestFromViewModel(Permission.CAMERA) }
        compose.onNodeWithText("Permission needed").assertIsDisplayed()

        compose.runOnIdle { job.cancel() }
        compose.waitForIdle()

        compose.onNodeWithText("Permission needed").assertDoesNotExist()
        assertTrue(requester.pending.value.isEmpty())
        assertTrue(results.isEmpty())
    }

    @Test fun requestsRunOneAfterAnother() {
        compose.setContent { BindPermissionRequester(requester) }
        compose.runOnIdle {
            requestFromViewModel(Permission.CAMERA, tag = "first")
            requestFromViewModel(Permission.MICROPHONE, tag = "second")
        }
        compose.onNodeWithText("Camera access is needed for this feature.").assertIsDisplayed()
        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Microphone access is needed for this feature.").assertIsDisplayed()
        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()

        assertEquals(listOf("first", "second"), results.map { it.tag })
    }

    @Test fun aCustomPromptCanBeUsed() {
        compose.setContent { BindPermissionRequester(requester) { prompt, _ -> Text("custom ${prompt::class.simpleName}") } }
        compose.runOnIdle { requestFromViewModel(Permission.CAMERA) }
        compose.onNodeWithText("custom Rationale").assertIsDisplayed()
    }

    @Test fun aRequestSurvivesStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { BindPermissionRequester(requester) }
        compose.runOnIdle { requestFromViewModel(Permission.CAMERA, tag = "rotated") }
        compose.onNodeWithText("Permission needed").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()

        compose.onNodeWithText("Permission needed").assertIsDisplayed()
        assertNull("nothing should be delivered yet", results.firstOrNull())
        compose.onNodeWithText("Not now").performClick()
        compose.waitForIdle()

        assertEquals("rotated", results.single().tag)
        assertTrue(requester.pending.value.isEmpty())
    }
}
