import com.android.build.api.variant.ResValue
import java.io.File
import java.util.Properties
import java.util.jar.Attributes
import java.util.jar.Manifest

// NineKey: this module is the emulator core (upstream J2ME Loader), built as a library.
// The NineKey app (:ninekey) owns applicationId, versioning, signing and shrinking.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.room)
}

var midletArchivesBaseName = ""

android {
    compileSdk = libs.versions.compileSdk.get().toInt()
    ndkVersion = libs.versions.ndk.get()
    namespace = "ru.playsoftware.j2meloader"

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        // NineKey: no targetSdk here; the :ninekey app sets it
        // NineKey: library BuildConfig has no VERSION_NAME; core code reads it, so keep upstream's value here
        buildConfigField("String", "VERSION_NAME", "\"1.9.1\"")
        resValue("string", "app_name", rootProject.name)
        vectorDrawables.useSupportLibrary = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("proguard-rules.pro", "proguard-common.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
        debug {
            isJniDebuggable = true
        }
    }

    lint {
        disable += listOf("MissingTranslation", "ExtraTranslation")
    }

    flavorDimensions += "default"
    productFlavors {
        create("play") {
            buildConfigField("boolean", "FULL_EMULATOR", "true")
        }
        create("open") {
            buildConfigField("boolean", "FULL_EMULATOR", "true")
        }
        create("fdroid") {
            buildConfigField("boolean", "FULL_EMULATOR", "true")
        }
        create("dev") {
            buildConfigField("boolean", "FULL_EMULATOR", "true")
        }
        // variant dimension for create android port from J2ME app source
        // NineKey: not built for now (needs an app module of its own; returns with the homebrew-dev feature)
        create("midlet") {
            buildConfigField("boolean", "FULL_EMULATOR", "false")
            // configure midlet's port project params here, as default it read from app manifest,
            // placed to 'app/src/midlet/resources/MIDLET-META-INF/MANIFEST.MF'
            val props = getMidletManifestProperties(
                file("src/midlet/resources/MIDLET-META-INF/MANIFEST.MF"),
            )
            val midletName = props.getValue("MIDlet-Name").trim()
            val apkName = midletName.replace(Regex("""[/\\:*?"<>|]"""), "").replace(" ", "_")
            resValue("string", "app_name", midletName)
            midletArchivesBaseName = apkName
        }
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        viewBinding = true
        prefab = true
        buildConfig = true
        resValues = true
    }
}

fun generateVersionCode(): Int {
    val process = ProcessBuilder("git", "rev-list", "HEAD", "--count")
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
    process.waitFor()
    return output.toInt()
}

fun getMidletManifestProperties(manifestFile: File): Attributes {
    val manifest = Manifest()
    if (manifestFile.exists()) {
        manifestFile.inputStream().use { manifest.read(it) }
    }
    return manifest.mainAttributes
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(project(":dexlib"))

    // Android Jetpack
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.rxjava2)
    annotationProcessor(libs.androidx.room.compiler)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.androidx.preference)

    // Networking && APIs
    implementation(libs.volley)
    implementation(libs.gson)
    implementation(libs.guava)

    // Threads, Streams and Archives
    implementation(libs.rxandroid)
    implementation(libs.zip4j)

    // Audio/Video/Graphics
    implementation(libs.pngj)
    implementation(libs.ffmpeg.kit)
    implementation(libs.oboe)
    implementation(libs.bundles.camerax)

    // Android UI
    implementation(libs.filepicker)
    implementation(libs.ambilwarna)

    // Testing && CrashReports
    androidTestImplementation(libs.bundles.android.testing)
    testImplementation(libs.junit)
    implementation(libs.acra.dialog)

    annotationProcessor(libs.kotlin.metadata.jvm)
    compileOnly(libs.auto.service.annotations)
    annotationProcessor(libs.auto.service)
}
