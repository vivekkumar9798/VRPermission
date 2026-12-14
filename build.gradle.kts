// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.binary.compatibility.validator)
    alias(libs.plugins.dokka)
}

// One API reference site for the three libraries: ./gradlew dokkaGenerate, output in build/dokka/html.
dependencies {
    dokka(project(":permission"))
    dokka(project(":permission-ui"))
    dokka(project(":permission-compose"))
}

dokka {
    moduleName.set("VRPermission")
}

// Public API dumps live in each library's api/ folder. CI runs apiCheck, so a change to the
// public API fails the build until apiDump is run and the new dump is committed.
//
// The validator plugin only hooks into the standalone kotlin-android plugin, which AGP 9's
// built-in Kotlin no longer applies, so its tasks are registered here by hand.
apiValidation {
    ignoredProjects += listOf("app", "permission-lint")
    nonPublicMarkers += "kotlin.PublishedApi"
}

val publishedLibraries = setOf("permission", "permission-ui", "permission-compose")

subprojects {
    if (name !in publishedLibraries) return@subprojects
    plugins.withId("com.android.library") {
        val abiReader = configurations.create("bcvRuntimeClasspath") {
            isCanBeConsumed = false
            isCanBeResolved = true
        }
        dependencies {
            add(abiReader.name, "org.jetbrains.kotlin:kotlin-metadata-jvm:${libs.versions.kotlin.get()}")
            add(abiReader.name, "org.ow2.asm:asm:9.8")
            add(abiReader.name, "org.ow2.asm:asm-tree:9.8")
        }
        val apiBuild = tasks.register<kotlinx.validation.KotlinApiBuildTask>("apiBuild") {
            group = "verification"
            description = "Writes the current public API of this library to build/api."
            inputClassesDirs.from(
                tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileReleaseKotlin")
                    .flatMap { it.destinationDirectory },
            )
            runtimeClasspath.from(abiReader)
            outputApiFile.set(layout.buildDirectory.file("api/${project.name}.api"))
        }
        val committedApi = layout.projectDirectory.file("api/${project.name}.api")
        tasks.register<Sync>("apiDump") {
            group = "verification"
            description = "Updates api/${project.name}.api with the current public API. Commit the result."
            from(apiBuild.flatMap { it.outputApiFile })
            into(layout.projectDirectory.dir("api"))
        }
        val apiCheck = tasks.register<kotlinx.validation.KotlinApiCompareTask>("apiCheck") {
            group = "verification"
            description = "Fails if the public API differs from api/${project.name}.api."
            projectApiFile.set(committedApi)
            generatedApiFile.set(apiBuild.flatMap { it.outputApiFile })
        }
        tasks.named("check") { dependsOn(apiCheck) }
    }
}
