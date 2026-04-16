plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.chirag.signagedemoone"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.chirag.signagedemoone"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // ── Media3 ExoPlayer ────────────────────────────────────────────────
    implementation("androidx.media3:media3-exoplayer:1.10.0")
    implementation("androidx.media3:media3-ui:1.10.0")          // PlayerView (used via AndroidView)
    implementation("androidx.media3:media3-common:1.10.0")

    // ── CameraX ─────────────────────────────────────────────────────────
    implementation("androidx.camera:camera-core:1.6.0")
    implementation("androidx.camera:camera-camera2:1.6.0")
    implementation("androidx.camera:camera-lifecycle:1.6.0")
    implementation("androidx.camera:camera-view:1.6.0")

    // ── Lifecycle Service (LifecycleOwner in a Service for CameraX) ─────
    implementation("androidx.lifecycle:lifecycle-service:2.10.0")
    implementation(libs.androidx.lifecycle.runtime.ktx.v270)
//    val bnbVersion = "1.35.1" // Check Banuba docs for the latest version
//    implementation("com.banuba.sdk:sdk_api:$bnbVersion")
//    implementation("com.banuba.sdk:sdk_core:$bnbVersion")
//    implementation("com.banuba.sdk:face_tracker:$bnbVersion")
//    val bnbComSdk = "com.banuba.sdk"
//    val bnbVersion = "1.35.1"
//    // Banuba SDK core (REQUIRED)
//    api("${bnbComSdk}:sdk_api:${bnbVersion}")
//// Face tracking (almost always needed)
//    api("${bnbComSdk}:face_tracker:${bnbVersion}")
    implementation("com.banuba.sdk:banuba_sdk:1.35.1")
}