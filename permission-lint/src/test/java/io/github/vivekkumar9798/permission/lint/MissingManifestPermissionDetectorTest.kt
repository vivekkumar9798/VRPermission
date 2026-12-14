package io.github.vivekkumar9798.permission.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue

class MissingManifestPermissionDetectorTest : LintDetectorTest() {
    override fun getDetector(): Detector = MissingManifestPermissionDetector()

    override fun getIssues(): List<Issue> = listOf(MissingManifestPermissionDetector.ISSUE)

    /** A stand-in for the library's Permission class with the members the tests use. */
    private val permissionStub: TestFile = kotlin(
        """
        package io.github.vivekkumar9798.permission.model

        sealed class Permission {
            class Runtime : Permission()
            class Special : Permission()
            companion object {
                val CAMERA: Runtime = Runtime()
                val NOTIFICATIONS: Runtime = Runtime()
                val READ_MEDIA_IMAGES: Runtime = Runtime()
                val EXACT_ALARM: Special = Special()
                val GROUP_CAMERA_AND_MIC: List<Permission> = emptyList()
                fun runtime(name: String): Runtime = Runtime()
            }
        }
        """,
    ).indented()

    private fun usage(body: String): TestFile = kotlin(
        """
        package com.example

        import io.github.vivekkumar9798.permission.model.Permission

        fun request() {
            $body
        }
        """,
    ).indented()

    private fun manifest(minSdk: Int = 24, targetSdk: Int = 36, vararg permissions: String): TestFile = manifest(
        """
        <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example">
            <uses-sdk android:minSdkVersion="$minSdk" android:targetSdkVersion="$targetSdk" />
            ${permissions.joinToString("\n    ")}
        </manifest>
        """,
    ).indented()

    private fun uses(name: String, maxSdk: Int? = null) =
        "<uses-permission android:name=\"android.permission.$name\"" + (maxSdk?.let { " android:maxSdkVersion=\"$it\"" } ?: "") + " />"

    fun testDeclaredPermissionIsClean() {
        lint().files(manifest(permissions = arrayOf(uses("CAMERA"))), permissionStub, usage("Permission.CAMERA"))
            .run()
            .expectClean()
    }

    fun testMissingPermissionWarns() {
        lint().files(manifest(), permissionStub, usage("Permission.CAMERA"))
            .run()
            .expectWarningCount(1)
            .expectContains("Permission.CAMERA needs android.permission.CAMERA in AndroidManifest.xml")
    }

    fun testNotificationsOnlyMatterFromApi33() {
        // Targeting 32, the library never needs POST_NOTIFICATIONS.
        lint().files(manifest(targetSdk = 32), permissionStub, usage("Permission.NOTIFICATIONS"))
            .run()
            .expectClean()
        lint().files(manifest(targetSdk = 33), permissionStub, usage("Permission.NOTIFICATIONS"))
            .run()
            .expectContains("android.permission.POST_NOTIFICATIONS")
    }

    fun testMediaNeedsTheRightPermissionForEachVersion() {
        // Only the legacy storage permission is declared, but Android 13+ needs READ_MEDIA_IMAGES.
        lint().files(
            manifest(permissions = arrayOf(uses("READ_EXTERNAL_STORAGE", maxSdk = 32))),
            permissionStub,
            usage("Permission.READ_MEDIA_IMAGES"),
        ).run()
            .expectWarningCount(1)
            .expectContains("android.permission.READ_MEDIA_IMAGES")

        lint().files(
            manifest(permissions = arrayOf(uses("READ_EXTERNAL_STORAGE", maxSdk = 32), uses("READ_MEDIA_IMAGES"))),
            permissionStub,
            usage("Permission.READ_MEDIA_IMAGES"),
        ).run()
            .expectClean()
    }

    fun testMaxSdkVersionThatStopsTooEarlyWarns() {
        lint().files(
            manifest(permissions = arrayOf(uses("READ_EXTERNAL_STORAGE", maxSdk = 28), uses("READ_MEDIA_IMAGES"))),
            permissionStub,
            usage("Permission.READ_MEDIA_IMAGES"),
        ).run()
            .expectContains("android.permission.READ_EXTERNAL_STORAGE")
    }

    fun testSpecialPermissionNeedsOneOfItsDeclarations() {
        lint().files(manifest(permissions = arrayOf(uses("USE_EXACT_ALARM"))), permissionStub, usage("Permission.EXACT_ALARM"))
            .run()
            .expectClean()
        lint().files(manifest(), permissionStub, usage("Permission.EXACT_ALARM"))
            .run()
            .expectContains("needs one of android.permission.SCHEDULE_EXACT_ALARM, android.permission.USE_EXACT_ALARM")
    }

    fun testGroupsCheckEveryMember() {
        lint().files(manifest(permissions = arrayOf(uses("CAMERA"))), permissionStub, usage("Permission.GROUP_CAMERA_AND_MIC"))
            .run()
            .expectWarningCount(1)
            .expectContains("android.permission.RECORD_AUDIO")
    }

    fun testUnrelatedNamesAreIgnored() {
        lint().files(
            manifest(),
            permissionStub,
            kotlin(
                """
                package com.example

                object Other { val CAMERA = 1 }

                fun use() = Other.CAMERA
                """,
            ).indented(),
        ).run()
            .expectClean()
    }
}
