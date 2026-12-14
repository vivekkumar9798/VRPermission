package io.github.vivekkumar9798.permission.strings

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import io.github.vivekkumar9798.permission.R
import io.github.vivekkumar9798.permission.model.Permission
import io.github.vivekkumar9798.permission.model.PermissionTexts
import io.github.vivekkumar9798.permission.model.SpecialKind
import io.github.vivekkumar9798.permission.ui.PermissionPrompt
import io.github.vivekkumar9798.permission.ui.PromptDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class PermissionLabelsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val builtIns: List<Permission>
        get() = Permission.all.filter { !it.id.startsWith(PermissionIds.CUSTOM_PREFIX) }

    private fun localized(tag: String): Context {
        val config = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return app.createConfigurationContext(config)
    }

    @Test fun everyBuiltInPermissionHasALabelResource() {
        builtIns.forEach { assertNotNull("no label resource for $it", PermissionLabels.resFor(it)) }
        SpecialKind.entries.forEach { PermissionLabels.resFor(it) }
    }

    @Test fun englishResourcesMatchTheEnglishConstants() {
        builtIns.forEach { assertEquals(it.id, it.label, it.label(app)) }
        assertEquals(
            VRPermissionStrings.Labels.ACCESSIBILITY_SERVICE,
            Permission.accessibilityService("com.example/.Service").label(app),
        )
    }

    @Test fun labelsFollowTheLocale() {
        assertEquals("Cámara", Permission.CAMERA.label(localized("es")))
        assertEquals("Kamera", Permission.CAMERA.label(localized("de")))
        assertEquals("कैमरा", Permission.CAMERA.label(localized("hi")))
        assertEquals("Câmera", Permission.CAMERA.label(localized("pt-BR")))
        assertEquals("Appareil photo", Permission.CAMERA.label(localized("fr")))
    }

    @Test fun customPermissionFallsBackToManifestName() {
        val custom = Permission.runtime("com.example.permission.CUSTOM")
        assertEquals("com.example.permission.CUSTOM", custom.label(localized("de")))
    }

    @Test fun everyTranslationHasEveryStringAndKeepsPlaceholders() {
        val fields = R.string::class.java.fields.filter { it.name.startsWith("vrp_") }
        listOf("hi", "es", "fr", "de", "pt-BR").forEach { tag ->
            val context = localized(tag)
            fields.forEach { field ->
                val id = field.getInt(null)
                val english = app.getString(id)
                val translated = context.getString(id)
                assertTrue("$tag ${field.name} is blank", translated.isNotBlank())
                assertEquals("$tag ${field.name} placeholders", english.contains("%1\$s"), translated.contains("%1\$s"))
                if (field.name.startsWith("vrp_label_") && english !in UNTRANSLATED) {
                    assertTrue("$tag ${field.name} is not translated", translated != english)
                }
            }
        }
    }

    @Test fun promptTextUsesTranslatedLabels() {
        val prompt = PermissionPrompt.Rationale(listOf(Permission.CAMERA, Permission.MICROPHONE), PermissionTexts())
        val message = PromptDefaults.message(localized("es"), prompt).toString()
        assertTrue(message, message.contains("Cámara, Micrófono"))
    }

    private companion object {
        /** Words that are the same in some of the languages. */
        val UNTRANSLATED = setOf(
            "Notifications", "Photos", "Videos", "Contacts", "Calendar", "Microphone", "Storage",
            "Send SMS", "Read SMS", "Receive SMS", "Receive MMS",
        )
    }
}
