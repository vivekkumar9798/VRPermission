plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
    alias(libs.plugins.dokka)
}

android {
    namespace = "io.github.vivekkumar9798.permission"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 24
        aarMetadata {
            minCompileSdk = 34
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all { it.systemProperty("updateLintTable", project.hasProperty("updateLintTable").toString()) }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}


kotlin {
    explicitApi()
    coreLibrariesVersion = libs.versions.libKotlin.get()
    compilerOptions {
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_1)
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_1)
        freeCompilerArgs.add("-Xsuppress-version-warnings")
    }
}

dependencies {
    // Only the checks jar: lint already provides the Kotlin standard library at runtime.
    lintPublish(project(":permission-lint")) { isTransitive = false }
    api(libs.lib.fragment)
    api(libs.lib.activity)
    api(libs.lib.coroutines.android)
    implementation(libs.lib.core.ktx)
    implementation(libs.lib.lifecycle.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "com.github.vivekkumar9798"
            artifactId = "VRPermission".let { if (System.getenv("GITHUB_PACKAGES") == "true") it.lowercase() else it }
            version = System.getenv("VERSION") ?: "1.1.0"
            afterEvaluate {
                from(components["release"])
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/vivekkumar9798/VRPermission")
            credentials {
                username = System.getenv("GITHUB_ACTOR")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
}
