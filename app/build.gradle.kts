plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tim.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tim.launcher"
        minSdk = 33 // Android 13+ (AGSL shaders for gradients and glass later on)
        targetSdk = 35
        versionCode = 8
        versionName = "0.8.0-phase8"
    }

    buildTypes {
        release {
            // Debug builds of Compose are much slower than release, so test scrolling and animation speed
            // with this variant (Build > Select Build Variant > release). Signed with the debug key for testing.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Fold state and hinge position
    implementation("androidx.window:window:1.3.0")

    // The card look's colors, picked from the wallpaper on the phone itself
    implementation("androidx.palette:palette-ktx:1.0.0")

    // Animated weather icons (Meteocons, bundled in assets). Plays files from the app itself; no network.
    implementation("com.airbnb.android:lottie-compose:6.6.7")
}
