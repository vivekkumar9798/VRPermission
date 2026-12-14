package io.github.vivekkumar9798.permission.core

import android.Manifest
import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import io.github.vivekkumar9798.permission.VRPermission
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionEvent
import io.github.vivekkumar9798.permission.model.PermissionEventListener
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.PromptAnswer
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.platform.ManifestDeclarations
import io.github.vivekkumar9798.permission.platform.PermissionHistoryStore
import io.github.vivekkumar9798.permission.platform.RuntimeRequestGate
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptCallback
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PermissionEventsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val events = mutableListOf<PermissionEvent>()
    private val host = FakeHost()
    private lateinit var controller: PermissionFlowController

    private val camera = listOf(Permission.CAMERA)

    @Before fun setUp() {
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).requestedPermissions =
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.SYSTEM_ALERT_WINDOW)
        ManifestDeclarations.resetForTests()
        PermissionHistoryStore(app).clearAll()
        // The gate is process-wide; a system dialog left open by another test would hold it.
        RuntimeRequestGate.reset()
        VRPermission.eventListener = PermissionEventListener { events += it }
        controller = PermissionFlowController(app, { null }, host)
    }

    @After fun tearDown() {
        // RuntimeRequestGate is process-wide: release this test's request like a real host would.
        controller.dispose()
        VRPermission.eventListener = PermissionEventListener.NONE
    }

    @Test fun grantedRequestReportsEachStep() {
        val options = PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)
        controller.start(PermissionRequest(camera, options, tag = "scan"))
        host.callback!!.proceed()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        controller.onRuntimeResult(mapOf(Manifest.permission.CAMERA to true))

        assertEquals(
            listOf(
                PermissionEvent.RequestStarted::class.java,
                PermissionEvent.PromptShown::class.java,
                PermissionEvent.PromptAnswered::class.java,
                PermissionEvent.SystemDialogShown::class.java,
                PermissionEvent.RequestFinished::class.java,
            ),
            events.map { it.javaClass },
        )
        assertTrue(events.all { it.tag == "scan" && it.permissions == camera })
        assertTrue((events[1] as PermissionEvent.PromptShown).prompt is PermissionPrompt.Rationale)
        assertEquals(PromptAnswer.PROCEED, (events[2] as PermissionEvent.PromptAnswered).answer)
        assertEquals(listOf(Manifest.permission.CAMERA), (events[3] as PermissionEvent.SystemDialogShown).manifestPermissions)
        assertTrue((events[4] as PermissionEvent.RequestFinished).result.allGranted)
    }

    @Test fun cancellingARationaleIsReported() {
        val options = PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)
        controller.start(PermissionRequest(camera, options))
        host.callback!!.cancel()

        assertEquals(PromptAnswer.CANCEL, events.filterIsInstance<PermissionEvent.PromptAnswered>().single().answer)
        val finished = events.last() as PermissionEvent.RequestFinished
        assertTrue(!finished.result.allGranted)
        assertTrue(events.none { it is PermissionEvent.SystemDialogShown })
    }

    @Test fun cancellingFromCodeReportsTheResult() {
        controller.start(PermissionRequest(camera))
        controller.cancel()
        assertTrue(events.last() is PermissionEvent.RequestFinished)
        assertEquals(1, events.count { it is PermissionEvent.RequestFinished })
    }

    @Test fun aSettingsPermissionReportsOpeningSettings() {
        val options = PermissionOptions(settingsRationale = PermissionTexts())
        controller.start(PermissionRequest(listOf(Permission.OVERLAY), options))
        host.callback!!.proceed()

        val opened = events.filterIsInstance<PermissionEvent.SettingsOpened>().single()
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, opened.settingsAction)
        assertEquals(listOf(Permission.OVERLAY), opened.permissions)

        controller.onSettingsReturned()
        assertTrue(events.last() is PermissionEvent.RequestFinished)
    }

    @Test fun anUndeclaredPermissionStartsAndFinishesAtOnce() {
        controller.start(PermissionRequest(listOf(Permission.MICROPHONE)))
        assertEquals(
            listOf(PermissionEvent.RequestStarted::class.java, PermissionEvent.RequestFinished::class.java),
            events.map { it.javaClass },
        )
    }

    @Test fun aFailingListenerDoesNotBreakTheFlow() {
        VRPermission.eventListener = PermissionEventListener { error("analytics is down") }
        controller.start(PermissionRequest(camera))
        controller.onRuntimeResult(mapOf(Manifest.permission.CAMERA to false))
        assertEquals(1, host.finished.size)
    }

    @Test fun noListenerMeansNoWork() {
        VRPermission.eventListener = PermissionEventListener.NONE
        controller.start(PermissionRequest(camera))
        controller.onRuntimeResult(mapOf(Manifest.permission.CAMERA to false))
        assertTrue(events.isEmpty())
        assertEquals(1, host.finished.size)
    }

    private class FakeHost : PermissionFlowController.Host {
        var callback: PromptCallback? = null
        val finished = mutableListOf<PermissionResult>()
        override fun launchRuntime(manifestPermissions: Array<String>) = Unit
        override fun launchSettings(intent: Intent) = Unit
        override fun showPrompt(prompt: PermissionPrompt, callback: PromptCallback) { this.callback = callback }
        override fun dismissPrompt() { callback = null }
        override fun onFinished(result: PermissionResult) { finished += result }
    }
}
