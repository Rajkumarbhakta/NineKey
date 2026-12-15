// NineKey bridge: the only module that talks to the emulator core (:app).
// The UI calls this module's API and never imports core classes directly.
plugins {
    id("com.android.library")
}

android {
    namespace = "com.rkexus.ninekey.bridge"
    compileSdk = rootProject.extra["COMPILE_SDK"] as Int

    defaultConfig {
        minSdk = rootProject.extra["MIN_SDK"] as Int
        // The core has a 'default' flavour dimension; NineKey builds against 'play' only for now.
        missingDimensionStrategy("default", "play")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(project(":app"))
    implementation("androidx.fragment:fragment-ktx:1.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
