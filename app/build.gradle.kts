import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Upload key details live outside git, in keystore.properties at the project root
val keystore = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { file ->
    Properties().apply { file.inputStream().use { load(it) } }
}

// The one number to change for a release; Play's version code follows it (1.2.3 -> 10203)
val appVersion = "1.0.26"

fun versionCodeOf(name: String): Int {
    val (major, minor, patch) = name.split(".").map { it.toInt() }
    return major * 10000 + minor * 100 + patch
}

android {
    namespace = "com.readqurantoday.quran"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.readqurantoday.quran"
        minSdk = 24
        targetSdk = 36
        versionName = appVersion
        versionCode = versionCodeOf(appVersion)
    }

    // Page fonts packaged at the root of assets
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", "src/main/fonts-qcf4", "src/main/fonts-tajweed")
        }
    }

    // Uncompressed so the fonts can be memory-mapped
    androidResources {
        noCompress += listOf("ttf")
    }

    // The in-app language switch needs both languages installed, whatever the phone's language
    bundle {
        language {
            enableSplit = false
        }
    }

    signingConfigs {
        if (keystore != null) {
            create("upload") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // Installs beside the Play version, which is signed with another key
        debug {
            applicationIdSuffix = ".dev"
        }
        release {
            // R8: a smaller app, and the code optimisation Play's vitals measure; the bundle carries its own mapping
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystore != null) signingConfig = signingConfigs.getByName("upload")
        }
    }

    // Tints are set with android:tint; AppCompat would rather they were app:tint
    lint {
        disable += "UseAppTint"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.8.0")
    // The pager and the index lists
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    // The index lists, a swipe apart
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    // WindowInsetsControllerCompat for the system bars
    implementation("androidx.core:core-ktx:1.19.0")
    // ExoPlayer seeks accurately in VBR MP3s, where MediaPlayer.seekTo() fails silently
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    // Recitation videos: the pictures and the clipped recitation made into one MP4 on the phone
    implementation("androidx.media3:media3-transformer:1.11.1")
    // MediaSession and MediaStyle for the player notification
    implementation("androidx.media:media:1.8.0")
    // HSV colour picker with a hex field
    implementation("com.jaredrummler:colorpicker:1.1.0")
    // Quran ID's sign-in page in a browser tab over the app
    implementation("androidx.browser:browser:1.10.0")
}

// --- before a release: the data ---
// A release bundle first checks the app's Quran data against ../Quran_Data, where it is kept (a copy edited here
// stops the release), and prints what its sources have newer or new; the second never stops it.
val quranData = rootProject.file("../Quran_Data")

val checkDataCopies by tasks.registering(Exec::class) {
    group = "release"
    description = "Fails when a data copy in the app differs from Quran_Data"
    onlyIf("Quran_Data is beside the project") { quranData.isDirectory }
    workingDir = quranData
    commandLine("python", "tools/sync.py", "--check", "android")
}

val checkDataUpdates by tasks.registering(Exec::class) {
    group = "release"
    description = "Prints which of the data's sources have updates or something new"
    onlyIf("Quran_Data is beside the project") { quranData.isDirectory }
    workingDir = quranData
    commandLine("node", "tools/check-updates.js")
    isIgnoreExitValue = true
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    dependsOn(checkDataCopies, checkDataUpdates)
}
