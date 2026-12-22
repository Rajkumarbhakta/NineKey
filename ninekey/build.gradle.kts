// NineKey app: new Compose UI. Talks to the emulator only through :bridge.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    // Firebase: reads ninekey/google-services.json (not in git; one client per package name)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.rkexus.ninekey"
    // Compose 1.13 requires API 37.1 (minor SDK version); the core module stays on 37.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    ndkVersion = rootProject.extra["NDK_VERSION"] as String

    defaultConfig {
        applicationId = "com.rkexus.ninekey"
        minSdk = rootProject.extra["MIN_SDK"] as Int
        targetSdk = rootProject.extra["TARGET_SDK"] as Int
        versionCode = 1
        versionName = "0.1.0-spike"
        // The core has a 'default' flavour dimension; NineKey builds against 'play' only for now.
        missingDimensionStrategy("default", "play")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // R8: shrink and optimise. The core's keep rules (games call javax.** and the
            // vendor APIs at run time) come in through its consumerProguardFiles.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":bridge"))

    // Firebase: crash reports and usage statistics
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")
    // Only so Hilt can see NineKeyApplication's superclass (the core's EmulatorApplication).
    // UI code must not import core classes; everything else goes through :bridge.
    compileOnly(project(":app"))

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    // AppCompatActivity + a Material Components theme: the core's installer dialog needs both
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.14.0")

    // Navigation 3
    implementation("androidx.navigation3:navigation3-runtime:1.2.2")
    implementation("androidx.navigation3:navigation3-ui:1.2.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")

    // DI
    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
    implementation("androidx.hilt:hilt-lifecycle-viewmodel-compose:1.4.0")

    // Tile colour from the game icon
    implementation("androidx.palette:palette-ktx:1.1.0")
}
