package io.github.vivekkumar9798.permission.lint

import com.android.SdkConstants.ANDROID_URI
import com.android.SdkConstants.ATTR_NAME
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiMember
import org.jetbrains.uast.UReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.w3c.dom.Element

/**
 * Warns when an app uses a Permission constant whose manifest permission is not declared.
 * At runtime the library reports such a permission as Unavailable(NOT_DECLARED) and never shows
 * the permission dialog for it, which is easy to miss.
 */
class MissingManifestPermissionDetector : Detector(), SourceCodeScanner {

    override fun getApplicableReferenceNames(): List<String> = Requirements.entries.keys.toList()

    override fun visitReference(context: JavaContext, reference: UReferenceExpression, referenced: PsiElement) {
        val owner = (referenced as? PsiMember)?.containingClass?.qualifiedName ?: return
        if (owner != PERMISSION_CLASS && owner != "$PERMISSION_CLASS.Companion") return
        // A library module usually leaves permissions to the app that uses it.
        if (context.project.isLibrary) return
        val name = (reference as? USimpleNameReferenceExpression)?.identifier ?: return
        val entry = Requirements.entries[name] ?: return
        val manifest = context.project.mergedManifest?.documentElement ?: return

        val declared = declarations(manifest)
        val minSdk = context.project.minSdkVersion.featureLevel
        val targetSdk = context.project.targetSdkVersion.featureLevel
        val missing = missing(entry, declared, minSdk, targetSdk)
        if (missing.isEmpty()) return

        context.report(ISSUE, reference, context.getLocation(reference), message(name, entry, missing))
    }

    /** Declared permission name to the highest device API level it applies to. */
    private fun declarations(manifest: Element): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        listOf("uses-permission", "uses-permission-sdk-23").forEach { tag ->
            val nodes = manifest.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as Element
                val permission = element.getAttributeNS(ANDROID_URI, ATTR_NAME).takeIf { it.isNotEmpty() } ?: continue
                val maxSdk = element.getAttributeNS(ANDROID_URI, "maxSdkVersion").toIntOrNull() ?: Int.MAX_VALUE
                result[permission] = maxOf(result[permission] ?: 0, maxSdk)
            }
        }
        return result
    }

    private fun missing(
        entry: Requirements.Entry,
        declared: Map<String, Int>,
        minSdk: Int,
        targetSdk: Int,
    ): List<String> = when (entry) {
        is Requirements.Runtime -> (minSdk..maxOf(minSdk, Requirements.maxLevel)).flatMap { device ->
            entry.at(minOf(device, targetSdk)).filter { (declared[it] ?: 0) < device }
        }.distinct()
        is Requirements.Special -> if (entry.anyOf.any(declared::containsKey)) emptyList() else entry.anyOf
        is Requirements.Group -> entry.members.flatMap { member ->
            Requirements.entries[member]?.let { missing(it, declared, minSdk, targetSdk) }.orEmpty()
        }.distinct()
    }

    private fun message(name: String, entry: Requirements.Entry, missing: List<String>): String {
        val list = missing.joinToString(", ") { "`$it`" }
        val need = if (entry is Requirements.Special) "needs one of $list" else "needs $list"
        return "`Permission.$name` $need in AndroidManifest.xml. Without it the library reports " +
            "`Unavailable(NOT_DECLARED)` and never shows the permission dialog."
    }

    companion object {
        private const val PERMISSION_CLASS = "io.github.vivekkumar9798.permission.model.Permission"

        @JvmField
        val ISSUE: Issue = Issue.create(
            id = "VRPermissionNotDeclared",
            briefDescription = "Permission used but not declared in the manifest",
            explanation = """
                VRPermission only asks for permissions that are declared with `<uses-permission>` in \
                AndroidManifest.xml. A permission that is missing is reported as \
                `Unavailable(NOT_DECLARED)`, and the system dialog never appears.

                The check covers every API level from your minSdk up, using your targetSdk, so it \
                also catches permissions that only newer Android versions need, such as \
                `POST_NOTIFICATIONS` or `READ_MEDIA_IMAGES`, and declarations limited by \
                `maxSdkVersion`.
                """,
            category = Category.CORRECTNESS,
            priority = 6,
            severity = Severity.WARNING,
            implementation = Implementation(MissingManifestPermissionDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
