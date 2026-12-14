package io.github.vivekkumar9798.permission

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vivekkumar9798.permission.builder.PermissionListener
import io.github.vivekkumar9798.permission.core.PermissionManager
import io.github.vivekkumar9798.permission.core.permissionManager
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionResult
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.model.UnavailableReason
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PermissionUi
import io.github.vivekkumar9798.permission.ui.PromptCallback
import io.github.vivekkumar9798.permission.ui.PromptHandle
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionManagerInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    class RecordingUi : PermissionUi {
        val shown = CopyOnWriteArrayList<PermissionPrompt>()
        val callbacks = CopyOnWriteArrayList<PromptCallback>()
        override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
            shown += prompt
            callbacks += callback
            return PromptHandle.NONE
        }
    }

    @Before fun setUp() {
        VRPermission.resetHistory(context)
    }

    @After fun tearDown() {
        VRPermission.resetHistory(context)
    }

    private fun requestOnMain(scenario: ActivityScenario<TestHostActivity>, request: PermissionRequest, ui: PermissionUi? = null): PermissionResult {
        val latch = CountDownLatch(1)
        val result = AtomicReference<PermissionResult>()
        scenario.onActivity { activity ->
            activity.permissionManager().request(request, ui) { result.set(it); latch.countDown() }
        }
        assertTrue("no result", latch.await(10, TimeUnit.SECONDS))
        return result.get()
    }

    @Test fun permissionNotNeededOnThisVersionIsGrantedWithoutDialog() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val result = requestOnMain(scenario, PermissionRequest(listOf(Permission.STORAGE_WRITE, Permission.LOCAL_NETWORK)))
            assertEquals(PermissionStatus.Granted, result[Permission.STORAGE_WRITE])
            if (VRPermission.apiLevel(context).effective < ApiLevel.API_37) {
                assertEquals(PermissionStatus.Granted, result[Permission.LOCAL_NETWORK])
            }
        }
    }

    @Test fun undeclaredPermissionIsReportedNotSilentlyDenied() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val result = requestOnMain(scenario, PermissionRequest(listOf(Permission.SMS_READ), tag = "sms"))
            assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), result[Permission.SMS_READ])
            assertEquals("sms", result.tag)
        }
    }

    @Test fun specialPermissionStatusAndSettingsScreensExist() {
        val status = VRPermission.getPermissionStatus(context, Permission.OVERLAY)
        assertTrue(status == PermissionStatus.SettingsRequired || status == PermissionStatus.Granted)
        val pm = context.packageManager
        listOf(Permission.OVERLAY, Permission.EXACT_ALARM, Permission.IGNORE_BATTERY_OPTIMIZATIONS, Permission.NOTIFICATION_POLICY)
            .forEach { permission ->
                val resolvable = VRPermission.settingsIntents(context, permission).any {
                    pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY) != null
                }
                assertTrue("no Settings screen for $permission", resolvable)
            }
        assertNotNull(pm.resolveActivity(VRPermission.appSettingsIntent(context), 0))
    }

    @Test fun rationalePromptIsShownAgainAfterRecreationAndResultReachesListener() {
        if (VRPermission.checkPermission(context, Permission.CAMERA)) return
        val ui = RecordingUi()
        val delivered = CountDownLatch(1)
        val listenerResult = AtomicReference<PermissionResult>()
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.permissionManager().request(
                    PermissionRequest(
                        listOf(Permission.CAMERA),
                        PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS),
                        tag = "camera",
                    ),
                    ui,
                ) { }
            }
            instrumentation.waitForIdleSync()
            assertEquals(1, ui.shown.size)
            assertTrue(ui.shown.first() is PermissionPrompt.Rationale)

            VRPermission.defaultUi = ui
            scenario.recreate()
            instrumentation.waitForIdleSync()
            assertEquals(2, ui.shown.size)
            assertTrue(ui.shown.last() is PermissionPrompt.Rationale)

            scenario.onActivity { activity ->
                activity.permissionManager().setResultListener { listenerResult.set(it); delivered.countDown() }
                ui.callbacks.last().cancel()
            }
            assertTrue(delivered.await(5, TimeUnit.SECONDS))
            assertEquals("camera", listenerResult.get().tag)
            assertTrue(listenerResult.get()[Permission.CAMERA] !is PermissionStatus.Granted)
        }
        VRPermission.defaultUi = io.github.vivekkumar9798.permission.ui.AlertDialogPermissionUi()
    }

    @Test fun staleCallbackFromOldPromptIsIgnored() {
        if (VRPermission.checkPermission(context, Permission.CAMERA)) return
        val ui = RecordingUi()
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val done = CountDownLatch(1)
            scenario.onActivity { activity ->
                activity.permissionManager().request(
                    PermissionRequest(listOf(Permission.CAMERA), PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)),
                    ui,
                ) { done.countDown() }
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity {
                ui.callbacks.first().cancel()
                ui.callbacks.first().proceed()
            }
            assertTrue(done.await(5, TimeUnit.SECONDS))
        }
    }

    @Test fun queuedRequestsRunOneAfterAnother() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val order = CopyOnWriteArrayList<String>()
            val latch = CountDownLatch(2)
            scenario.onActivity { activity ->
                val manager = activity.permissionManager()
                manager.request(PermissionRequest(listOf(Permission.STORAGE_WRITE), tag = "a")) { order += it.tag!!; latch.countDown() }
                manager.request(PermissionRequest(listOf(Permission.SMS_READ), tag = "b")) { order += it.tag!!; latch.countDown() }
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf("a", "b"), order)
        }
    }

    @Test fun cancelledRequestDoesNotCallBack() {
        if (VRPermission.checkPermission(context, Permission.CAMERA)) return
        val ui = RecordingUi()
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val called = CountDownLatch(1)
            scenario.onActivity { activity ->
                val handle = activity.permissionManager().request(
                    PermissionRequest(listOf(Permission.CAMERA), PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)),
                    ui,
                ) { called.countDown() }
                handle.cancel()
            }
            assertTrue(!called.await(1, TimeUnit.SECONDS))
        }
    }

    @Test fun observeEmitsCurrentStatuses() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val manager = AtomicReference<PermissionManager>()
            scenario.onActivity { manager.set(it.permissionManager()) }
            val statuses = runBlocking {
                withTimeout(5000) { manager.get().observePermissionChanges(Permission.STORAGE_WRITE, Permission.SMS_READ).first() }
            }
            assertEquals(PermissionStatus.Granted, statuses[Permission.STORAGE_WRITE])
            assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), statuses[Permission.SMS_READ])
        }
    }

    @Test fun awaitReturnsResult() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val manager = AtomicReference<PermissionManager>()
            scenario.onActivity { manager.set(it.permissionManager()) }
            val result = runBlocking { withTimeout(5000) { manager.get().awaitPermission(Permission.STORAGE_WRITE) } }
            assertTrue(result.allGranted)
        }
    }

    @Test fun tedStyleBuilderReportsDenied() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val denied = AtomicReference<List<Permission>>()
            val latch = CountDownLatch(1)
            scenario.onActivity { activity ->
                VRPermission.with(activity)
                    .setPermissionListener(object : PermissionListener {
                        override fun onPermissionGranted() = latch.countDown()
                        override fun onPermissionDenied(deniedPermissions: List<Permission>) {
                            denied.set(deniedPermissions); latch.countDown()
                        }
                    })
                    .setPermissions(android.Manifest.permission.READ_SMS)
                    .check()
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(Permission.SMS_READ), denied.get())
        }
    }

    @Test fun requestFromBackgroundThreadIsSafe() {
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            val manager = AtomicReference<PermissionManager>()
            scenario.onActivity { manager.set(it.permissionManager()) }
            val latch = CountDownLatch(1)
            val onMain = AtomicReference<Boolean>()
            Thread {
                manager.get().requestPermission(Permission.STORAGE_WRITE) {
                    onMain.set(android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
                    latch.countDown()
                }
            }.start()
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertTrue(onMain.get())
        }
    }

    @Test fun detachedFragmentReportsFailureInsteadOfCrashing() {
        val fragment = androidx.fragment.app.Fragment()
        val manager = fragment.permissionManager()
        val result = AtomicReference<PermissionResult>()
        val latch = CountDownLatch(1)
        instrumentation.runOnMainSync {
            manager.requestPermission(Permission.CAMERA) { result.set(it); latch.countDown() }
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED), result.get()[Permission.CAMERA])
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.REQUEST_FAILED), manager.getPermissionStatus(Permission.CAMERA))
    }

    @Test fun closingScreenMidPromptStillCallsBack() {
        if (VRPermission.checkPermission(context, Permission.CAMERA)) return
        val ui = RecordingUi()
        val latch = CountDownLatch(1)
        val scenario = ActivityScenario.launch(TestHostActivity::class.java)
        scenario.onActivity { activity ->
            activity.permissionManager().request(
                PermissionRequest(listOf(Permission.CAMERA), PermissionOptions(rationale = PermissionTexts(), rationalePolicy = RationalePolicy.ALWAYS)),
                ui,
            ) { latch.countDown() }
        }
        instrumentation.waitForIdleSync()
        assertEquals(1, ui.shown.size)
        scenario.onActivity { it.finish() }
        assertTrue("callback was dropped when the screen closed", latch.await(5, TimeUnit.SECONDS))
        scenario.close()
    }

    @Test fun observerCompletesWhenScreenIsDestroyed() {
        val scenario = ActivityScenario.launch(TestHostActivity::class.java)
        val manager = AtomicReference<PermissionManager>()
        scenario.onActivity { manager.set(it.permissionManager()) }
        val done = CountDownLatch(1)
        val job = kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            manager.get().observePermission(Permission.CAMERA).collect { }
            done.countDown()
        }
        instrumentation.waitForIdleSync()
        scenario.close()
        assertTrue("flow kept the destroyed screen alive", done.await(5, TimeUnit.SECONDS))
        job.cancel()
    }
}
