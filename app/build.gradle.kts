import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing key: keystore.properties (not in git) points to the .jks kept outside the project.
// Without the file the release build is simply unsigned; debug and qa builds don't need it.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "dev.weatherapp"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.weatherapp"
        minSdk = 34
        targetSdk = 36
        // Every release: versionCode + 1 (the update check compares it), versionName for people.
        versionCode = 1
        versionName = "1.0.0"
        // Public GitHub repository (code and releases); the app checks its latest release for a newer APK.
        buildConfigField("String", "UPDATE_REPO", "\"hutouski-aliaksei/weather-app\"")
        // The users' phones are all 64-bit ARM; skipping other ABIs keeps MapLibre's native code out of the APK.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) create("release") {
            storeFile = file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        // Stage 4: the release build (R8 minification, shrunk resources) signed with the debug key,
        // installable next to the debug app, for testing exactly what will be distributed.
        create("qa") {
            initWith(getByName("release"))
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    androidResources {
        // Builds locales_config.xml from values-* folders -> per-app language in system settings.
        generateLocaleConfig = true
        // Only our languages. Libraries ship many more (e.g. Lithuanian); with them in the APK a phone set to
        // "Lietuvių, Русский" picked lt, found none of our strings and fell back to English instead of Russian.
        localeFilters += listOf("en", "ru", "be")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        // Real API responses saved in stage 1 double as parser test fixtures.
        getByName("test").resources.srcDir(rootProject.file("docs/samples"))
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.suncalc)
    implementation(libs.play.services.location)
    implementation(libs.maplibre.android)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
