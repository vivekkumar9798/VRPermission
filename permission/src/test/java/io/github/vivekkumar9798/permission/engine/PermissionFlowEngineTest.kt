package io.github.vivekkumar9798.permission.engine

import android.Manifest
import io.github.vivekkumar9798.permission.model.ApiLevel
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionOptions
import io.github.vivekkumar9798.permission.model.PermissionRequest
import io.github.vivekkumar9798.permission.model.PermissionStatus
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.RationalePolicy
import io.github.vivekkumar9798.permission.model.UnavailableReason
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionFlowEngineTest {
    private val env = FakeEnvironment()
    private val engine = PermissionFlowEngine(env)
    private val texts = PermissionTexts()
    private val camera = Manifest.permission.CAMERA
    private val mic = Manifest.permission.RECORD_AUDIO

    private fun request(vararg p: Permission, options: PermissionOptions = PermissionOptions.DEFAULT) =
        PermissionRequest(p.toList(), options, tag = "t")

    private val answered = mapOf(camera to false)

    private fun Effect.finished() = (this as Effect.Finish).result

    @Test fun alreadyGrantedFinishesImmediately() {
        env.granted += camera
        val result = engine.start(request(Permission.CAMERA)).finished()
        assertTrue(result.allGranted)
        assertEquals("t", result.tag)
        assertFalse(engine.isActive)
    }

    @Test fun grantedThroughSystemDialog() {
        val launch = engine.start(request(Permission.CAMERA, Permission.MICROPHONE))
        assertEquals(Effect.LaunchRuntime(listOf(camera, mic)), launch)
        env.userGrants(camera, mic)
        assertTrue(engine.onRuntimeResult(answered).finished().allGranted)
    }

    @Test fun deniedWithoutPromptsFinishesDenied() {
        engine.start(request(Permission.CAMERA))
        env.userDeniesFirstTime(camera)
        val result = engine.onRuntimeResult(answered).finished()
        assertEquals(PermissionStatus.Denied(true), result[Permission.CAMERA])
    }

    @Test fun firstRequestDismissedIsNotPermanent() {
        engine.start(request(Permission.CAMERA))
        val result = engine.onRuntimeResult(answered).finished()
        assertEquals(PermissionStatus.Denied(false), result[Permission.CAMERA])
    }

    @Test fun secondDenialIsPermanent() {
        env.rationale += camera
        engine.start(request(Permission.CAMERA))
        env.userDeniesForever(camera)
        assertEquals(PermissionStatus.PermanentlyDenied, engine.onRuntimeResult(answered).finished()[Permission.CAMERA])
    }

    @Test fun answerWithoutDialogIsPermanent() {
        env.history.markRequested(camera)
        env.answerDelay = 50
        engine.start(request(Permission.CAMERA))
        assertEquals(PermissionStatus.PermanentlyDenied, engine.onRuntimeResult(answered).finished()[Permission.CAMERA])
    }

    @Test fun dismissingDialogTwiceIsNotPermanent() {
        env.history.markRequested(camera)
        engine.start(request(Permission.CAMERA))
        assertEquals(PermissionStatus.Denied(false), engine.onRuntimeResult(answered).finished()[Permission.CAMERA])
        engine.start(request(Permission.CAMERA))
        assertEquals(PermissionStatus.Denied(false), engine.onRuntimeResult(answered).finished()[Permission.CAMERA])
        assertFalse(camera in env.history.permanent)
    }

    @Test fun emptyResultDoesNotMarkPermanent() {
        env.answerDelay = 10
        engine.start(request(Permission.CAMERA))
        engine.onRuntimeResult(emptyMap()).finished()
        assertFalse(camera in env.history.permanent)
    }

    @Test fun selectedPhotosOnSecondRequestIsNotPermanent() {
        env.history.markRequested(Manifest.permission.READ_MEDIA_IMAGES)
        env.answerDelay = 50
        engine.start(request(Permission.READ_MEDIA_IMAGES))
        env.granted += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        assertTrue(engine.onRuntimeResult(answered).finished().allUsable)
        assertFalse(Manifest.permission.READ_MEDIA_IMAGES in env.history.permanent)
    }

    @Test fun blockedPermissionIsAskedAgainSoSettingsResetWorks() {
        env.history.markPermanentlyDenied(camera)
        assertEquals(Effect.LaunchRuntime(listOf(camera)), engine.start(request(Permission.CAMERA)))
        env.userGrants(camera)
        assertTrue(engine.onRuntimeResult(answered).finished().allGranted)
        assertFalse(camera in env.history.permanent)
    }

    @Test fun dialogShownAgainClearsPermanentMark() {
        env.history.markPermanentlyDenied(camera)
        engine.start(request(Permission.CAMERA))
        assertEquals(PermissionStatus.Denied(false), engine.onRuntimeResult(answered).finished()[Permission.CAMERA])
    }

    @Test fun rationaleShownWhenSystemSuggests() {
        env.rationale += camera
        val options = PermissionOptions(rationale = texts)
        val effect = engine.start(request(Permission.CAMERA, options = options))
        assertTrue((effect as Effect.ShowPrompt).prompt is PermissionPrompt.Rationale)
        assertEquals(Effect.LaunchRuntime(listOf(camera)), engine.onPromptDecision(PromptDecision.PROCEED))
    }

    @Test fun rationaleSkippedOnFirstRequestWithDefaultPolicy() {
        val effect = engine.start(request(Permission.CAMERA, options = PermissionOptions(rationale = texts)))
        assertTrue(effect is Effect.LaunchRuntime)
    }

    @Test fun rationaleAlwaysPolicyMatchesTedPermission() {
        val options = PermissionOptions(rationale = texts, rationalePolicy = RationalePolicy.ALWAYS)
        assertTrue(engine.start(request(Permission.CAMERA, options = options)) is Effect.ShowPrompt)
    }

    @Test fun rationaleCancelSkipsStage() {
        val options = PermissionOptions(rationale = texts, rationalePolicy = RationalePolicy.ALWAYS)
        engine.start(request(Permission.CAMERA, options = options))
        val result = engine.onPromptDecision(PromptDecision.CANCEL).finished()
        assertEquals(PermissionStatus.NotRequested, result[Permission.CAMERA])
    }

    @Test fun deniedPromptRetryThenGrant() {
        engine.start(request(Permission.CAMERA, options = PermissionOptions(denied = texts, maxRetries = 1)))
        env.userDeniesFirstTime(camera)
        val prompt = (engine.onRuntimeResult(answered) as Effect.ShowPrompt).prompt as PermissionPrompt.Denied
        assertTrue(prompt.canRetry)
        assertEquals(Effect.LaunchRuntime(listOf(camera)), engine.onPromptDecision(PromptDecision.PROCEED))
        env.userGrants(camera)
        assertTrue(engine.onRuntimeResult(answered).finished().allGranted)
    }

    @Test fun retriesAreLimited() {
        engine.start(request(Permission.CAMERA, options = PermissionOptions(denied = texts, maxRetries = 1)))
        env.userDeniesFirstTime(camera)
        engine.onRuntimeResult(answered)
        engine.onPromptDecision(PromptDecision.PROCEED)
        val prompt = (engine.onRuntimeResult(answered) as Effect.ShowPrompt).prompt as PermissionPrompt.Denied
        assertFalse(prompt.canRetry)
    }

    @Test fun permanentDenialOpensAppSettingsAndRechecks() {
        env.history.markPermanentlyDenied(camera)
        env.answerDelay = 50
        assertEquals(Effect.LaunchRuntime(listOf(camera)), engine.start(request(Permission.CAMERA, options = PermissionOptions(denied = texts))))
        val effect = engine.onRuntimeResult(answered)
        assertTrue((effect as Effect.ShowPrompt).prompt is PermissionPrompt.PermanentlyDenied)
        assertEquals(Effect.LaunchSettings(SettingsTarget.AppDetails), engine.onPromptDecision(PromptDecision.OPEN_SETTINGS))
        env.userGrants(camera)
        assertTrue(engine.onSettingsReturned().finished().allGranted)
    }

    @Test fun permanentDenialWithoutTextsFinishes() {
        env.history.markPermanentlyDenied(camera)
        env.answerDelay = 50
        engine.start(request(Permission.CAMERA))
        val result = engine.onRuntimeResult(answered).finished()
        assertEquals(PermissionStatus.PermanentlyDenied, result[Permission.CAMERA])
    }

    @Test fun deniedPromptSettingsButton() {
        engine.start(request(Permission.CAMERA, options = PermissionOptions(denied = texts)))
        env.userDeniesFirstTime(camera)
        engine.onRuntimeResult(answered)
        assertEquals(Effect.LaunchSettings(SettingsTarget.AppDetails), engine.onPromptDecision(PromptDecision.OPEN_SETTINGS))
    }

    @Test fun backgroundLocationIsSeparateAndAfterForeground() {
        val launch = engine.start(request(Permission.LOCATION_FINE, Permission.LOCATION_BACKGROUND))
        assertEquals(
            Effect.LaunchRuntime(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)),
            launch,
        )
        env.userGrants(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(Effect.LaunchRuntime(listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)), engine.onRuntimeResult(answered))
        env.userGrants(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        assertTrue(engine.onRuntimeResult(answered).finished().allGranted)
    }

    @Test fun backgroundAloneAddsForegroundPrerequisite() {
        val launch = engine.start(request(Permission.LOCATION_BACKGROUND))
        assertEquals(Effect.LaunchRuntime(listOf(Manifest.permission.ACCESS_COARSE_LOCATION)), launch)
        env.userGrants(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(Effect.LaunchRuntime(listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)), engine.onRuntimeResult(answered))
    }

    @Test fun backgroundSkippedWhenForegroundDenied() {
        engine.start(request(Permission.LOCATION_COARSE, Permission.LOCATION_BACKGROUND))
        val result = engine.onRuntimeResult(answered).finished()
        assertEquals(setOf(Permission.LOCATION_COARSE, Permission.LOCATION_BACKGROUND), result.statuses.keys)
        assertFalse(result.statuses.values.any { it.isGranted })
    }

    @Test fun sequentialRequestsOneByOne() {
        val options = PermissionOptions(sequential = true)
        assertEquals(Effect.LaunchRuntime(listOf(camera)), engine.start(request(Permission.CAMERA, Permission.MICROPHONE, options = options)))
        env.userGrants(camera)
        assertEquals(Effect.LaunchRuntime(listOf(mic)), engine.onRuntimeResult(answered))
    }

    @Test fun specialPermissionGoesToItsSettingsScreen() {
        val effect = engine.start(request(Permission.OVERLAY))
        assertEquals(Effect.LaunchSettings(SettingsTarget.ForSpecial(Permission.OVERLAY)), effect)
        env.specialGranted += Permission.OVERLAY.id
        assertTrue(engine.onSettingsReturned().finished().allGranted)
    }

    @Test fun specialPermissionExplanationAndRetry() {
        val options = PermissionOptions(settingsRationale = texts, denied = texts)
        val effect = engine.start(request(Permission.EXACT_ALARM, options = options))
        assertTrue((effect as Effect.ShowPrompt).prompt is PermissionPrompt.SettingsRequired)
        engine.onPromptDecision(PromptDecision.PROCEED)
        val denied = engine.onSettingsReturned() as Effect.ShowPrompt
        assertTrue(denied.prompt is PermissionPrompt.Denied)
        assertEquals(Effect.LaunchSettings(SettingsTarget.ForSpecial(Permission.EXACT_ALARM)), engine.onPromptDecision(PromptDecision.PROCEED))
        assertEquals(PermissionStatus.SettingsRequired, engine.onSettingsReturned().finished()[Permission.EXACT_ALARM])
    }

    @Test fun runtimeFirstThenSpecials() {
        val effect = engine.start(request(Permission.OVERLAY, Permission.CAMERA))
        assertEquals(Effect.LaunchRuntime(listOf(camera)), effect)
        env.userGrants(camera)
        assertEquals(Effect.LaunchSettings(SettingsTarget.ForSpecial(Permission.OVERLAY)), engine.onRuntimeResult(answered))
    }

    @Test fun legacyNotificationsOpenNotificationSettings() {
        env.apiLevel = ApiLevel(30, 36)
        env.notificationsEnabled = false
        assertEquals(Effect.LaunchSettings(SettingsTarget.AppNotifications), engine.start(request(Permission.NOTIFICATIONS)))
    }

    @Test fun undeclaredIsReportedWithoutDialog() {
        env.declared = mutableSetOf()
        val result = engine.start(request(Permission.CAMERA)).finished()
        assertEquals(PermissionStatus.Unavailable(UnavailableReason.NOT_DECLARED), result[Permission.CAMERA])
    }

    @Test fun limitedMediaCanBeRequestedAgain() {
        env.granted += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        val effect = engine.start(request(Permission.READ_MEDIA_IMAGES))
        assertEquals(
            Effect.LaunchRuntime(listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)),
            effect,
        )
        assertTrue(engine.onRuntimeResult(answered).finished().allUsable)
    }

    @Test fun legacyMediaUsesExternalStorage() {
        env.apiLevel = ApiLevel(32, 36)
        assertEquals(
            Effect.LaunchRuntime(listOf(Manifest.permission.READ_EXTERNAL_STORAGE)),
            engine.start(request(Permission.READ_MEDIA_IMAGES)),
        )
    }

    @Test fun restorePromptAfterRecreation() {
        env.rationale += camera
        engine.start(request(Permission.CAMERA, options = PermissionOptions(rationale = texts)))
        val saved = engine.snapshot!!
        val recreated = PermissionFlowEngine(env)
        recreated.restore(saved)
        assertTrue((recreated.resume() as Effect.ShowPrompt).prompt is PermissionPrompt.Rationale)
    }

    @Test fun restoreWhileAwaitingWaitsForResult() {
        engine.start(request(Permission.CAMERA))
        val recreated = PermissionFlowEngine(env)
        recreated.restore(engine.snapshot!!)
        assertEquals(Effect.None, recreated.resume())
        env.userGrants(camera)
        assertTrue(recreated.onRuntimeResult(answered).finished().allGranted)
    }

    @Test fun inputsOutOfPhaseAreIgnored() {
        assertEquals(Effect.None, engine.onRuntimeResult(answered))
        engine.start(request(Permission.CAMERA))
        assertEquals(Effect.None, engine.onSettingsReturned())
        assertEquals(Effect.None, engine.onPromptDecision(PromptDecision.PROCEED))
    }

    @Test fun cancelReportsCurrentStatuses() {
        engine.start(request(Permission.CAMERA))
        val result = engine.cancel()!!.result
        assertFalse(engine.isActive)
        assertEquals(setOf(Permission.CAMERA), result.statuses.keys)
    }

    @Test(expected = IllegalStateException::class)
    fun oneFlowAtATime() {
        engine.start(request(Permission.CAMERA))
        engine.start(request(Permission.MICROPHONE))
    }
}
