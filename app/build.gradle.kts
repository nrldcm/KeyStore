plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.keystore.app"
    compileSdk = 35

    // Auto version: 1.0.<build>. The patch is the CI run number so every build
    // gets a unique, increasing version; local builds fall back to 1.0.0.
    val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toIntOrNull() ?: 0
    val appVersionName = "1.0.$buildNumber"

    defaultConfig {
        applicationId = "com.keystore.app"
        minSdk = 26
        // 34 keeps traditional (non edge-to-edge) system bars so status/nav bars
        // stay readable and match the app theme cleanly. compileSdk stays 35.
        targetSdk = 34
        versionCode = 1 + buildNumber
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Vault data must never be extracted via adb / auto-backup.
        setProperty("archivesBaseName", "KeyStore-$appVersionName")

        // Optional baked-in crash-report target (developer's own Telegram bot),
        // supplied via env vars / gradle properties (CI secrets). Empty by default.
        val tgToken = System.getenv("TELEGRAM_BOT_TOKEN") ?: (findProperty("TELEGRAM_BOT_TOKEN") as String?) ?: ""
        val tgChat = System.getenv("TELEGRAM_CHAT_ID") ?: (findProperty("TELEGRAM_CHAT_ID") as String?) ?: ""
        buildConfigField("String", "TELEGRAM_BOT_TOKEN", "\"$tgToken\"")
        buildConfigField("String", "TELEGRAM_CHAT_ID", "\"$tgChat\"")
    }

    // A real release keystore is used when its coordinates are provided via env
    // vars or gradle properties (e.g. from CI secrets). Otherwise the release
    // build falls back to the debug key so a signed, installable APK is always
    // produced.
    val releaseStorePath = System.getenv("KEYSTORE_FILE") ?: (findProperty("KEYSTORE_FILE") as String?)
    val hasReleaseKeystore = releaseStorePath != null && file(releaseStorePath).exists()

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: (findProperty("KEYSTORE_PASSWORD") as String?)
                keyAlias = System.getenv("KEY_ALIAS") ?: (findProperty("KEY_ALIAS") as String?)
                keyPassword = System.getenv("KEY_PASSWORD") ?: (findProperty("KEY_PASSWORD") as String?)
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.biometric)
    // Force a modern fragment so Compose ActivityResult launchers don't hit the
    // "Can only use lower 16 bits for requestCode" crash under FragmentActivity.
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.zxing.android.embedded)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
