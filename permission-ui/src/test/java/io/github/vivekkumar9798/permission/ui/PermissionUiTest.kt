package io.github.vivekkumar9798.permission.ui

import android.app.Activity
import android.app.Dialog
import android.os.Looper
import android.view.View
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.ui.material.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class PermissionUiTest {
    private val activity: Activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val callback = RecordingCallback()

    private val camera = listOf(Permission.CAMERA)
    private val cameraAndMic = listOf(Permission.CAMERA, Permission.MICROPHONE)

    /** The two prompt styles that show every kind of prompt themselves. */
    private val styles: List<PermissionUi> = listOf(MaterialDialogPermissionUi(), BottomSheetPermissionUi())

    private fun show(ui: PermissionUi, prompt: PermissionPrompt): Pair<PromptHandle, Dialog> {
        val handle = ui.show(activity, prompt, callback)
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull("$ui showed no dialog", dialog)
        assertTrue(dialog.isShowing)
        return handle to dialog
    }

    private fun Dialog.text(id: Int): String = findViewById<TextView>(id).text.toString()

    private fun Dialog.isShown(id: Int): Boolean = findViewById<View>(id).visibility == View.VISIBLE

    private fun Dialog.click(id: Int) {
        findViewById<View>(id).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun rationaleShowsDefaultTextsAndProceeds() = styles.forEach { ui ->
        callback.reset()
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))

        assertEquals("Permission needed", dialog.text(R.id.vrp_title))
        assertEquals("Camera access is needed for this feature.", dialog.text(R.id.vrp_message))
        assertEquals("Continue", dialog.text(R.id.vrp_positive))
        assertEquals("Not now", dialog.text(R.id.vrp_negative))
        assertFalse("settings button on a rationale", dialog.isShown(R.id.vrp_settings))
        assertFalse("chips for one permission", dialog.isShown(R.id.vrp_chips))

        dialog.click(R.id.vrp_positive)
        assertEquals(1, callback.proceeded)
        assertEquals(0, callback.cancelled)
        assertFalse(dialog.isShowing)
    }

    @Test fun customTextsReplaceTheDefaults() = styles.forEach { ui ->
        val texts = PermissionTexts(title = "Scan a code", message = "We use the camera to scan.", positiveButton = "Allow", negativeButton = "Skip")
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, texts))

        assertEquals("Scan a code", dialog.text(R.id.vrp_title))
        assertEquals("We use the camera to scan.", dialog.text(R.id.vrp_message))
        assertEquals("Allow", dialog.text(R.id.vrp_positive))
        assertEquals("Skip", dialog.text(R.id.vrp_negative))
    }

    @Test fun blankCustomTextsFallBackToDefaults() = styles.forEach { ui ->
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts(title = "  ")))
        assertEquals("Permission needed", dialog.text(R.id.vrp_title))
    }

    @Test fun deniedWithoutRetryOffersOnlySettingsAndClose() = styles.forEach { ui ->
        callback.reset()
        val prompt = PermissionPrompt.Denied(camera, PermissionTexts(), canRetry = false, showSettingsButton = true)
        val (_, dialog) = show(ui, prompt)

        assertFalse("retry button when retries are used up", dialog.isShown(R.id.vrp_positive))
        assertEquals("Settings", dialog.text(R.id.vrp_settings))
        assertEquals("Close", dialog.text(R.id.vrp_negative))

        dialog.click(R.id.vrp_settings)
        assertEquals(1, callback.openedSettings)
        assertEquals(0, callback.proceeded)
    }

    @Test fun deniedWithRetryTriesAgain() = styles.forEach { ui ->
        callback.reset()
        val prompt = PermissionPrompt.Denied(camera, PermissionTexts(), canRetry = true, showSettingsButton = false)
        val (_, dialog) = show(ui, prompt)

        assertEquals("Try again", dialog.text(R.id.vrp_positive))
        assertFalse(dialog.isShown(R.id.vrp_settings))
        dialog.click(R.id.vrp_positive)
        assertEquals(1, callback.proceeded)
    }

    @Test fun permanentlyDeniedPositiveOpensSettings() = styles.forEach { ui ->
        callback.reset()
        val prompt = PermissionPrompt.PermanentlyDenied(camera, PermissionTexts(), showSettingsButton = true)
        val (_, dialog) = show(ui, prompt)

        assertEquals("Allow in Settings", dialog.text(R.id.vrp_title))
        assertEquals("Open Settings", dialog.text(R.id.vrp_positive))
        dialog.click(R.id.vrp_positive)
        assertEquals(1, callback.openedSettings)
        assertEquals(0, callback.proceeded)
    }

    @Test fun permanentlyDeniedWithoutSettingsButtonOnlyCloses() = styles.forEach { ui ->
        val prompt = PermissionPrompt.PermanentlyDenied(camera, PermissionTexts(), showSettingsButton = false)
        val (_, dialog) = show(ui, prompt)
        assertFalse(dialog.isShown(R.id.vrp_positive))
        assertTrue(dialog.isShown(R.id.vrp_negative))
    }

    @Test fun settingsRequiredNamesThePermission() = styles.forEach { ui ->
        val (_, dialog) = show(ui, PermissionPrompt.SettingsRequired(listOf(Permission.OVERLAY), PermissionTexts()))
        assertEquals("Allow Display over other apps", dialog.text(R.id.vrp_title))
        assertEquals("Open Settings", dialog.text(R.id.vrp_positive))
    }

    @Test fun severalPermissionsShowOneChipEach() = styles.forEach { ui ->
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(cameraAndMic, PermissionTexts()))
        val chips = dialog.findViewById<ChipGroup>(R.id.vrp_chips)
        assertEquals(View.VISIBLE, chips.visibility)
        assertEquals(listOf("Camera", "Microphone"), (0 until chips.childCount).map { (chips.getChildAt(it) as Chip).text.toString() })
    }

    @Test @Config(qualifiers = "es")
    fun promptsAndChipsFollowTheLocale() = styles.forEach { ui ->
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(cameraAndMic, PermissionTexts()))
        assertEquals("Permiso necesario", dialog.text(R.id.vrp_title))
        assertEquals("Continuar", dialog.text(R.id.vrp_positive))
        val chips = dialog.findViewById<ChipGroup>(R.id.vrp_chips)
        assertEquals(listOf("Cámara", "Micrófono"), (0 until chips.childCount).map { (chips.getChildAt(it) as Chip).text.toString() })
    }

    @Test fun aDoubleTapAnswersOnce() = styles.forEach { ui ->
        callback.reset()
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        dialog.click(R.id.vrp_positive)
        dialog.click(R.id.vrp_positive)
        dialog.click(R.id.vrp_negative)
        assertEquals(1, callback.proceeded)
        assertEquals(0, callback.cancelled)
    }

    @Test fun negativeButtonCancels() = styles.forEach { ui ->
        callback.reset()
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        dialog.click(R.id.vrp_negative)
        assertEquals(1, callback.cancelled)
        assertFalse(dialog.isShowing)
    }

    @Test fun backOrOutsideTapCancels() = styles.forEach { ui ->
        callback.reset()
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        dialog.cancel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, callback.cancelled)
    }

    @Test fun dismissingThroughTheHandleReportsNothing() = styles.forEach { ui ->
        callback.reset()
        val (handle, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        handle.dismiss()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        assertEquals(RecordingCallback(), callback)
    }

    @Test fun nothingIsShownOnAFinishingActivity() = (styles + FullScreenPermissionUi()).forEach { ui ->
        val finishing = Robolectric.buildActivity(Activity::class.java).setup().get().apply { finish() }
        val handle = ui.show(finishing, PermissionPrompt.Denied(camera, PermissionTexts(), true, true), callback)
        assertSame(PromptHandle.NONE, handle)
        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test fun bottomSheetOpensFullyExpandedWithAHandle() {
        val (_, dialog) = show(BottomSheetPermissionUi(), PermissionPrompt.Rationale(camera, PermissionTexts()))
        assertTrue(dialog is BottomSheetDialog)
        assertEquals(BottomSheetBehavior.STATE_EXPANDED, (dialog as BottomSheetDialog).behavior.state)
        assertTrue(dialog.isShown(R.id.vrp_handle))
    }

    @Test fun dialogHasNoHandle() {
        val (_, dialog) = show(MaterialDialogPermissionUi(), PermissionPrompt.Rationale(camera, PermissionTexts()))
        assertFalse(dialog.isShown(R.id.vrp_handle))
    }

    @Test fun customIconReplacesThePermissionIcon() {
        val ui = MaterialDialogPermissionUi(iconRes = R.drawable.vrp_handle)
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        val icon = dialog.findViewById<android.widget.ImageView>(R.id.vrp_icon)
        assertEquals(R.drawable.vrp_handle, shadowOf(icon.drawable).createdFromResId)
    }

    @Test fun fullScreenHandsOtherPromptsToItsFallback() {
        val fallback = RecordingUi()
        val ui = FullScreenPermissionUi(fallback = fallback)
        val rationale = PermissionPrompt.Rationale(camera, PermissionTexts())

        ui.show(activity, rationale, callback)
        assertEquals(listOf<PermissionPrompt>(rationale), fallback.shown)
        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test fun fullScreenShowsDeniedPromptsItself() {
        val fallback = RecordingUi()
        val ui = FullScreenPermissionUi(fallback = fallback)
        val (_, dialog) = show(ui, PermissionPrompt.PermanentlyDenied(camera, PermissionTexts(), showSettingsButton = true))

        assertTrue(fallback.shown.isEmpty())
        assertEquals("Allow in Settings", dialog.text(R.id.vrp_title))
        assertFalse(dialog.isShown(R.id.vrp_handle))
        dialog.click(R.id.vrp_positive)
        assertEquals(1, callback.openedSettings)
    }

    @Test fun fullScreenCanTakeOverEveryPromptType() {
        val ui = FullScreenPermissionUi(prompts = setOf(PermissionPrompt.Rationale::class.java), fallback = RecordingUi())
        val (_, dialog) = show(ui, PermissionPrompt.Rationale(camera, PermissionTexts()))
        assertEquals("Permission needed", dialog.text(R.id.vrp_title))
    }

    private data class RecordingCallback(
        var proceeded: Int = 0,
        var openedSettings: Int = 0,
        var cancelled: Int = 0,
    ) : PromptCallback {
        override fun proceed() { proceeded++ }
        override fun openSettings() { openedSettings++ }
        override fun cancel() { cancelled++ }
        fun reset() { proceeded = 0; openedSettings = 0; cancelled = 0 }
    }

    private class RecordingUi : PermissionUi {
        val shown = mutableListOf<PermissionPrompt>()
        override fun show(activity: Activity, prompt: PermissionPrompt, callback: PromptCallback): PromptHandle {
            shown += prompt
            return PromptHandle.NONE
        }
    }
}
