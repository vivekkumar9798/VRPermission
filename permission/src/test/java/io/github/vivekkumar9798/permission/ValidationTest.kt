package io.github.vivekkumar9798.permission

import android.Manifest
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ValidationTest {
    @Test
    fun negativeRetriesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { PermissionOptions(maxRetries = -1) }
    }

    @Test
    fun tooManyRetriesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { PermissionOptions(maxRetries = 100) }
    }

    @Test
    fun retryLimitsAreAccepted() {
        PermissionOptions(maxRetries = 0)
        PermissionOptions(maxRetries = 5)
    }

    @Test
    fun emptyRequestIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { PermissionRequest(emptyList()) }
    }

    @Test
    fun blankTagIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { PermissionRequest(listOf(Permission.CAMERA), tag = " ") }
    }

    @Test
    fun blankManifestNameIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Permission.runtime("") }
        assertThrows(IllegalArgumentException::class.java) { Permission.fromManifest("  ") }
    }

    @Test
    fun knownManifestNameReturnsBuiltInPermission() {
        assertSame(Permission.CAMERA, Permission.runtime(Manifest.permission.CAMERA))
    }

    @Test
    fun specialPermissionCannotBeRequestedAsRuntime() {
        assertThrows(IllegalArgumentException::class.java) { Permission.runtime(Manifest.permission.SYSTEM_ALERT_WINDOW) }
        assertSame(Permission.OVERLAY, Permission.fromManifest(Manifest.permission.SYSTEM_ALERT_WINDOW))
    }

    @Test
    fun malformedComponentIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Permission.notificationListener("not a component") }
        assertThrows(IllegalArgumentException::class.java) { Permission.accessibilityService("com.example/") }
        Permission.accessibilityService("com.example/.MyService")
    }

    @Test
    fun malformedIdsReturnNullInsteadOfThrowing() {
        assertNull(Permission.fromId(""))
        assertNull(Permission.fromId("custom:"))
        assertNull(Permission.fromId("custom:" + Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertNull(Permission.fromId("special:unknown"))
        assertNull(Permission.fromId("special:notification_listener:bad"))
        assertTrue(Permission.fromId("special:notification_listener:com.example/.Listener") is Permission.Special)
    }

    @Test
    fun blankPromptTextFallsBackToDefault() {
        val context = RuntimeEnvironment.getApplication()
        val prompt = PermissionPrompt.Rationale(listOf(Permission.CAMERA), PermissionTexts(title = " ", message = ""))
        assertTrue(PromptDefaults.title(context, prompt).isNotBlank())
        assertTrue(PromptDefaults.message(context, prompt).isNotBlank())
        assertEquals(PromptDefaults.positive(context, prompt).isNullOrBlank(), false)
    }
}
