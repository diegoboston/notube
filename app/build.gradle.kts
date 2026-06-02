plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.ytdlp.downloader"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ytdlp.downloader"
        // minSdk 26 lets us rely solely on adaptive launcher icons (no PNG
        // assets to ship) and matches the floor recommended by youtubedl-android.
        minSdk = 26
        targetSdk = 34
        // versionCode auto-bumps on CI based on GITHUB_RUN_NUMBER, so each
        // workflow run produces a *strictly higher* code than the previous
        // one and Android lets the user install on top of an older build
        // without uninstalling. Local builds default to 1, which is fine
        // because they're always reinstallable as long as the signature
        // matches (see signingConfigs below).
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = (System.getenv("GITHUB_RUN_NUMBER")?.let { "1.0.$it" } ?: "1.0")

        ndk {
            // youtubedl-android ships native python/ffmpeg/aria2c/quickjs binaries
            // per CPU ABI. CI and sideload builds use -Pabi=arm64-v8a
            // (~73 MB, OnePlus + most phones since ~2017). Omit -Pabi for
            // a universal ~226 MB APK (all four ABIs).
            val allowedAbis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            val singleAbi = project.findProperty("abi")?.toString()
            if (singleAbi != null) {
                require(singleAbi in allowedAbis) {
                    "Unknown abi '$singleAbi'. Use one of: ${allowedAbis.joinToString()}"
                }
            }
            abiFilters.clear()
            abiFilters.addAll(
                if (singleAbi != null) listOf(singleAbi) else allowedAbis
            )
        }
    }

    // Stable signing key checked into the repo. This lets every machine
    // (and every CI run) sign with the **same** certificate, which is the
    // only way Android lets you install an APK on top of an existing
    // installation without uninstalling first. The default `debug`
    // signingConfig that AGP wires up uses a per-machine keystore in
    // `~/.android/debug.keystore`, so two builds from different runners
    // (or after a keystore wipe) can't update each other — that's the bug
    // we're fixing here.
    //
    // The key in `app/keystore/notube.keystore` is a self-signed RSA-2048
    // valid for ~100 years. It's a **personal sideload key**, not a
    // production / Play Store key, so checking it (and its password) into
    // the repo is fine.
    signingConfigs {
        create("notube") {
            storeFile = file("keystore/notube.keystore")
            storePassword = "notubeapp"
            keyAlias = "notube"
            keyPassword = "notubeapp"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("notube")
        }
        release {
            // Minification is intentionally OFF. R8 + resource shrinking
            // adds 30s–2min to a clean build and is the slowest single step
            // in the release pipeline; for a sideload app the size win
            // doesn't justify the time cost (and we avoid the entire class
            // of R8-induced breakage in Room / kotlinx.serialization /
            // youtubedl-android JNI). The proguardFiles entry and
            // app/proguard-rules.pro are kept around so flipping this back
            // on is a one-line change.
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("notube")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*"
            )
        }
        // Required by youtubedl-android: native libraries (python, ffmpeg, ...)
        // must remain extractable so the runtime can dlopen them.
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-service:2.8.6")
    implementation("androidx.navigation:navigation-compose:2.8.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // DataStore for persisted user settings (cache-size limit etc.).
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Used to serialise the on-disk state manifest in Movies/NoTube/.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Media3 / ExoPlayer for playback + background audio
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")

    // youtubedl-android: yt-dlp + ffmpeg + aria2c. Version 0.18.1 ships
    // QuickJS bundled with the python runtime so the JS challenges that
    // YouTube now requires (formerly handled by an external "ytdlp-jsc"
    // helper) are solved on-device with no extra dependency.
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:aria2c:0.18.1")

    // Image loading for thumbnails
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.2")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
