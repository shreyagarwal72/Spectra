plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseStoreFile = providers.gradleProperty("RELEASE_STORE_FILE").orNull
val releaseStorePassword = providers.gradleProperty("RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.gradleProperty("RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull

android {
    namespace = "app.spectra.tweaker"
    compileSdk = 37
    // Compose UI 1.13 (needed for the native gradient blur) requires compileSdk 37.1+.
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.spectra.tweaker"
        minSdk = 31
        targetSdk = 37
        versionCode = 322
        versionName = "3.2.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Enforce Spectra versioning: X.Y (stable) or X.Y.Z (beta), minor/patch in 0..9,
        // and versionCode == major * 100 + minor * 10 + patch.
        val vName = versionName ?: error("versionName must be set")
        val vParts = vName.split(".")
        require(vParts.size in 2..3 && vParts.all { it.toIntOrNull() != null }) {
            "versionName '$vName' must be in X.Y (stable) or X.Y.Z (beta) format"
        }
        val vMajor = vParts[0].toInt()
        val vMinor = vParts[1].toInt()
        val vPatch = if (vParts.size == 3) vParts[2].toInt() else 0
        require(vParts.size == 2 || vPatch != 0) {
            "versionName '$vName': write a stable version with two parts (e.g. 2.1), not X.Y.0 (three parts mean beta)"
        }
        require(vMinor in 0..9 && vPatch in 0..9) {
            "versionName '$vName' minor ($vMinor) and patch ($vPatch) must be in 0..9"
        }
        val expectedCode = vMajor * 100 + vMinor * 10 + vPatch
        require(versionCode == expectedCode) {
            "versionCode ($versionCode) must equal major*100 + minor*10 + patch ($expectedCode) for versionName '$vName'"
        }

        // Rate & Review backend (Firebase, free Spark plan). Public web values; Firestore rules protect data.
        buildConfigField("String", "FIREBASE_API_KEY", "\"${providers.gradleProperty("SPECTRA_FIREBASE_API_KEY").getOrElse("")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${providers.gradleProperty("SPECTRA_FIREBASE_PROJECT_ID").getOrElse("")}\"")

        // Ship ARM ABIs only in universal APKs (drops emulator x86/x86_64 ~4.6 MB).
        ndk {
            // -PSPECTRA_ABI=arm64-v8a builds a single-ABI APK.
            abiFilters += providers.gradleProperty("SPECTRA_ABI").map { listOf(it) }
                .getOrElse(listOf("arm64-v8a", "armeabi-v7a"))
        }
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "ALLOW_SELF_UPDATE", "true")
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"github\"")
        }
        create("playstore") {
            dimension = "distribution"
            buildConfigField("boolean", "ALLOW_SELF_UPDATE", "false")
            buildConfigField("String", "DISTRIBUTION_CHANNEL", "\"playstore\"")
        }
    }

    signingConfigs {
        if (!releaseStoreFile.isNullOrBlank() &&
            !releaseStorePassword.isNullOrBlank() &&
            !releaseKeyAlias.isNullOrBlank() &&
            !releaseKeyPassword.isNullOrBlank()
        ) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    // Ship release-notes/v<version>.md as assets for the in-app Welcome screen.
    sourceSets {
        getByName("main") {
            assets.srcDir(rootProject.file("release-notes"))
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.addAll(
                "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
                "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
                "-Xadd-exports=java.base/sun.security.x509=ALL-UNNAMED"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = true
    }

    androidResources {
        localeFilters += listOf("en", "hi", "b+hi+Latn")
    }

    bundle {
        // Keep every language in the install so the in-app picker works.
        language { enableSplit = false }
        abi { enableSplit = true }
        density { enableSplit = true }
        language { enableSplit = true }
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/library_release.kotlin_module",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.version",
                "META-INF/versions/**",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
                "org/bouncycastle/pqc/**"
            )
        }
    }
}

dependencies {
    // Core Spectra + Material 3 Expressive Compose
    implementation(libs.androidx.core.ktx)
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    // Miuix (Apache-2.0): components for the optional "Miuix" UI style.
    implementation(libs.miuix.ui)
    // OS4 glass. miuix-blur declares minSdk 33; see the manifest override and useGlass().
    implementation(libs.miuix.blur)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    // Built-in ADB client: pairing, wireless/TCP connect and shell streams (no PC or Shizuku app needed).
    implementation(libs.libadb.android)
    implementation(libs.sun.security.android)
    implementation(libs.conscrypt.android)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests: the android.jar copy is a stub that returns defaults.
    testImplementation("org.json:json:20250517")

    // App Dependencies
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric.ktx)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.insetter)
    implementation(libs.appiconloader)
    implementation(libs.commons.text)
    implementation(libs.hiddenapibypass)
    compileOnly(project(":hidden-stubs"))

    // Utilities used by native Spectra features
    implementation(libs.gson)
    implementation(libs.colorpicker.compose)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    coreLibraryDesugaring(libs.desugar.jdk.libs)
}
