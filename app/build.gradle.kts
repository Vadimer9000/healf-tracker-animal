import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
}

val isCi: Boolean = System.getenv("CI") == "true"
val ciRunNumber: Int? = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
val baseVersionName = "0.1.0"
val computedVersionCode = if (ciRunNumber != null) 100 + ciRunNumber else 1
val computedVersionName = if (ciRunNumber != null) "$baseVersionName-b$ciRunNumber" else baseVersionName

val keystoreFilePath: String = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() } ?: "release.keystore"
val keystorePassword: String? = System.getenv("KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias: String? = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPassword: String? = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val resolvedKeystoreFile = file(keystoreFilePath)
val hasReleaseSigning = resolvedKeystoreFile.exists() &&
    keystorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

if (isCi && !hasReleaseSigning) {
    val missing = buildList {
        if (!resolvedKeystoreFile.exists()) add("KEYSTORE_FILE (${resolvedKeystoreFile.path} not found)")
        if (keystorePassword == null) add("KEYSTORE_PASSWORD")
        if (releaseKeyAlias == null) add("KEY_ALIAS")
        if (releaseKeyPassword == null) add("KEY_PASSWORD")
    }
    throw GradleException(
        "CI release signing configuration is incomplete. Missing: ${missing.joinToString(", ")}. " +
            "Fallback to debug keystore is disabled in CI."
    )
}

android {
    namespace = "com.petpulse.tracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.petpulse.tracker"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        buildConfigField("String", "DEFAULT_API_BASE_URL", "\"https://rvha-home.duckdns.org:8443/petpulse\"")
        val entitlementsPubKey = (System.getenv("ENTITLEMENTS_PUBLIC_KEY_SPKI") ?: "").trim()
        buildConfigField("String", "ENTITLEMENTS_PUBLIC_KEY_SPKI", "\"$entitlementsPubKey\"")
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = resolvedKeystoreFile
                storePassword = keystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning || isCi) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.haze)
    implementation(libs.okhttp)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
