// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // NineKey: Compose compiler for the new Kotlin modules (must match the Kotlin version AGP uses)
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
    id("com.google.dagger.hilt.android") version "2.61" apply false
    // NineKey: Firebase (Crashlytics, Analytics)
    id("com.google.gms.google-services") version "4.6.0" apply false
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
}

// NineKey: shared by :bridge and :ninekey (the core reads the same values from the version catalog)
extra["COMPILE_SDK"] = 37
extra["MIN_SDK"] = 26 // raised from 21 (plan: Android 8.0+)
extra["TARGET_SDK"] = 36
extra["NDK_VERSION"] = "29.0.14206865"

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}
