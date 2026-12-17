// NineKey bridge: the only module that talks to the emulator core (:app).
// The UI calls this module's API and never imports core classes directly.
plugins {
    id("com.android.library")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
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
    // The core's screenshot API returns an RxJava Single; the core brings RxJava at runtime.
    compileOnly("io.reactivex.rxjava2:rxjava:2.2.9")
    implementation("androidx.fragment:fragment-ktx:1.9.1")
    // BridgeGameActivity extends the core's MicroActivity, an AppCompatActivity.
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // NineKey's own data (favourites, last played): the core's DB stays untouched
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // SPIKE (AI upscaling): LiteRT runtime bundled in the APK, with its GPU accelerator.
    implementation("com.google.ai.edge.litert:litert:2.3.0")
    implementation("com.google.ai.edge.litert:litert-gpu:2.3.0")
    // AI HD Quality model download (Cloud Storage for Firebase; the app module holds the config)
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-storage")

    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
}
