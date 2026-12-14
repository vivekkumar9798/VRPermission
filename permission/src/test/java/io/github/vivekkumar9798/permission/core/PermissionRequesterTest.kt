package io.github.vivekkumar9798.permission.core

import android.Manifest
import android.app.AlertDialog
import android.app.Application
import android.content.DialogInterface
import android.os.Looper
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.model.UnavailableReason
import io.github.vivekkumar9798.permission.platform.ManifestDeclarations
import io.github.vivekkumar9798.permission.platform.PermissionHistoryStore
import io.github.vivekkumar9798.permission.platform.RuntimeRequestGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
class PermissionRequesterTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Stands in for viewModelScope. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val rationaleFirst = PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)

    @Before fun declarePermissions() {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).requestedPermissions =
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        ManifestDeclarations.resetForTests()
        PermissionHistoryStore(app).clearAll()
        // The gate is process-wide; a system dialog left open by another test would hold it.
        RuntimeRequestGate.reset()
    }

    @After fun tearDown() {
        scope.cancel()
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun activity() = Robolectric.buildActivity(FragmentActivity::class.java).setup()

    private fun requestInBackground(requester: PermissionRequester, block: suspend PermissionRequester.() -> PermissionResult): () -> PermissionResult? {
        var result: PermissionResult? = null
        scope.launch { result = requester.block() }
        idle()
        return { result }
    }

    @Test fun aRequestWaitsForAScreen() {
        val requester = PermissionRequester(app)
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        val result = requestInBackground(requester) { request(Permission.CAMERA, tag = "scan") }

        assertNull(result())
        assertTrue(requester.pending.value.single().isWaiting)

        requester.bind(activity().get())
        idle()

        assertTrue(result()!!.allGranted)
        assertEquals("scan", result()!!.tag)
        assertTrue(requester.pending.value.isEmpty())
    }

    @Test fun aBoundScreenRunsNewRequestsRightAway() {
        val requester = PermissionRequester(app)
        requester.bind(activity().get())
        idle()

        val result = requestInBackground(requester) { request(Permission.MICROPHONE) }
        // It went straight to the screen, which is now waiting on the system dialog.
        assertFalse(requester.pending.value.single().isWaiting)
        assertNull(result())
    }

    @Test fun anUndeclaredPermissionComesBackUnavailable() {
        val requester = PermissionRequester(app)
        requester.bind(activity().get())
        val result = requestInBackground(requester) { request(Permission.CALENDAR_READ) }
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), result()!![Permission.CALENDAR_READ])
    }

    @Test fun cancellingTheCallerDropsTheRequest() {
        val requester = PermissionRequester(app)
        val job = scope.launch { requester.request(Permission.CAMERA) }
        idle()
        assertEquals(1, requester.pending.value.size)

        job.cancel()
        idle()
        assertTrue(requester.pending.value.isEmpty())
    }

    @Test fun aRequestIsClaimedOnce() {
        val requester = PermissionRequester(app)
        scope.launch { requester.request(Permission.CAMERA) }
        idle()
        val pending = requester.pending.value.single()
        assertTrue(pending.claim())
        assertFalse(pending.claim())
        assertFalse(pending.isWaiting)
    }

    @Test fun completingTwiceKeepsTheFirstResult() {
        val requester = PermissionRequester(app)
        val result = requestInBackground(requester) { request(Permission.CAMERA, tag = "first") }
        val pending = requester.pending.value.single()
        val granted = PermissionResult(mapOf(Permission.CAMERA to PermissionStatus.Granted), tag = "first")
        pending.complete(granted)
        pending.complete(PermissionResult(mapOf(Permission.CAMERA to PermissionStatus.PermanentlyDenied), tag = "second"))
        idle()
        assertEquals(granted, result())
    }

    @Test fun statusesFollowChanges() {
        val requester = PermissionRequester(app, watched = listOf(Permission.CAMERA))
        assertEquals(PermissionStatus.NotRequested, requester.statuses.value[Permission.CAMERA])

        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        requester.refresh()
        assertEquals(PermissionStatus.Granted, requester.statuses.value[Permission.CAMERA])
        assertEquals(PermissionStatus.Granted, requester.status(Permission.CAMERA))
    }

    @Test fun aBoundScreenRefreshesStatusesWhenItResumes() {
        val requester = PermissionRequester(app, watched = listOf(Permission.CAMERA))
        val controller = activity()
        requester.bind(controller.get())
        controller.pause()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        controller.resume()
        idle()
        assertEquals(PermissionStatus.Granted, requester.statuses.value[Permission.CAMERA])
    }

    @Test fun aRequestSurvivesRotation() {
        val requester = PermissionRequester(app)
        val first = activity()
        requester.bind(first.get())
        val result = requestInBackground(requester) { request(Permission.CAMERA, rationaleFirst) }
        assertNotNull("the rationale should be showing", ShadowAlertDialog.getLatestAlertDialog())

        // Rotate: the ViewModel and its requester live on, the Activity is rebuilt and binds again.
        val second = first.recreate()
        requester.bind(second.get())
        idle()
        assertNull(result())
        assertFalse(requester.pending.value.single().isWaiting)

        val dialog = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        assertTrue("the rationale should be shown again after rotation", dialog.isShowing)
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        idle()

        assertNotNull("the result should reach the requester", result())
        assertFalse(result()!!.allGranted)
        assertTrue(requester.pending.value.isEmpty())
    }
}
