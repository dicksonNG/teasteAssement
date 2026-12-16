import com.codingfeline.buildkonfig.compiler.FieldSpec
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.buildkonfig)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
       namespace = "com.example.teasteassement.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()
       compilerOptions {
           jvmTarget = JvmTarget.JVM_17
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
       withDeviceTestBuilder {
           sourceSetTreeName = "test"
       }.configure {
           instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
       }
    }
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    sourceSets {
        all {
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.koin.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.maps.compose)
            implementation(libs.play.services.location)
            implementation(libs.androidx.activity.compose) // location permission launcher
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.navigation.compose)

            // Concurrency & serialization
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)

            // DI
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            // Networking
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinx.json)

            // Local storage
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.datastore.preferences)

            // Images
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test) // runTest, virtual time, Dispatchers.setMain
            implementation(libs.ktor.client.mock)        // fake HTTP server (MockEngine)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
    // Room KSP processors for every target
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

room {
    schemaDirectory("$projectDir/schemas")
}

// ---- BuildKonfig: secrets from local.properties (never committed) ----
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

buildkonfig {
    packageName = "com.example.teasteassement"
    // Generated object stays `internal` to the :shared module.
    defaultConfigs {
        buildConfigField(
            FieldSpec.Type.STRING,
            "GEMINI_API_KEY",
            localProperties.getProperty("GEMINI_API_KEY") ?: "",
        )
        buildConfigField(
            FieldSpec.Type.STRING,
            "GEMINI_MODEL",
            localProperties.getProperty("GEMINI_MODEL") ?: "gemini-3.8-flash",
        )
        // Optional override; when blank, Places uses MAPS_API_KEY (one key for Maps SDK + Places API).
        buildConfigField(
            FieldSpec.Type.STRING,
            "PLACES_API_KEY",
            localProperties.getProperty("PLACES_API_KEY") ?: "",
        )
        // Google Maps SDK (Android map) + Places API (New) enrichment. Blank = static map + geocoder only.
        buildConfigField(
            FieldSpec.Type.STRING,
            "MAPS_API_KEY",
            localProperties.getProperty("MAPS_API_KEY") ?: "",
        )
        // Optional: Vapi AI voice calls (AI 代打訂位). Blank = realistic demo simulation, no real calls.
        buildConfigField(
            FieldSpec.Type.STRING,
            "VAPI_API_KEY",
            localProperties.getProperty("VAPI_API_KEY") ?: "",
        )
        buildConfigField(
            FieldSpec.Type.STRING,
            "VAPI_PHONE_NUMBER_ID",
            localProperties.getProperty("VAPI_PHONE_NUMBER_ID") ?: "",
        )
        buildConfigField(
            FieldSpec.Type.STRING,
            "GEMINI_FALLBACK_MODEL",
            localProperties.getProperty("GEMINI_FALLBACK_MODEL") ?: "gemini-2.5-flash",
        )
    }
}
