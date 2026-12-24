plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
    id("com.android.application")
}

kotlin {
    jvmToolchain(21)
    androidTarget()

    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.11.0")
            // yt-dlp and ffmpeg, packaged to run on the phone
            implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
            implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
        }
    }
}

android {
    namespace = "com.vidsave.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.vidsave.app"
        minSdk = 29 // from here on, saving to Downloads needs no storage permission
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
        // Real phones. For an Intel emulator, build with -Pabis=x86_64
        ndk.abiFilters += (findProperty("abis") as String? ?: "arm64-v8a,armeabi-v7a").split(",")
    }
    // yt-dlp runs as a program, so its files must be unpacked at install.
    packaging.jniLibs.useLegacyPackaging = true

    // The family signing key. It is private, so it isn't in git; without it, builds can't update installed apps.
    file("vidsave.keystore").takeIf { it.exists() }?.let { signingConfigs.getByName("debug").storeFile = it }
    buildTypes.getByName("release").signingConfig = signingConfigs.getByName("debug")
}
