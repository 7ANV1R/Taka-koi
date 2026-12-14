import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.takakoi.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.takakoi.app"
        minSdk = 26
        targetSdk = 37
        // CI passes -PversionCode / -PversionName so each release is a newer version.
        versionCode = providers.gradleProperty("versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("versionName").orNull ?: "1.0"
    }

    // Release key and passwords live in local.properties (git-ignored), never in this file.
    val local = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
    signingConfigs {
        if (local.getProperty("RELEASE_STORE_FILE") != null) create("release") {
            storeFile = file(local.getProperty("RELEASE_STORE_FILE"))
            storePassword = local.getProperty("RELEASE_STORE_PASSWORD")
            keyAlias = local.getProperty("RELEASE_KEY_ALIAS")
            keyPassword = local.getProperty("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        // Opt-in perf build: `./gradlew assembleDebug -Pperf` installs beside the real app as com.takakoi.app.perf,
        // not debuggable so timings are close to release.
        if (providers.gradleProperty("perf").isPresent) getByName("debug") { applicationIdSuffix = ".perf"; isDebuggable = false }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            // `-Pcheck`: the same release build as com.takakoi.app.check, to smoke-test R8 beside the installed app.
            if (providers.gradleProperty("check").isPresent) applicationIdSuffix = ".check"
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true }
    // Lint vital took ~170 s of a ~260 s release build on CI. ponytail: skipped; run `./gradlew lint` by hand before big releases.
    lint { checkReleaseBuilds = false }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.lucide)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.splashscreen)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.serialization.json)
    testImplementation(libs.junit)
}
