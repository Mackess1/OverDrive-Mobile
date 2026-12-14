plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.overdrive.remote"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.overdrive.remote"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 6)
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "5")
    }

    // Your own signing key: set KEYSTORE_FILE (+ passwords) or put it at keystore/overdrive-remote.jks.
    // The key is not in the public repo; without it, builds use Android's debug key.
    val envStore = System.getenv("KEYSTORE_FILE")
    val ksFile = if (envStore != null) file(envStore) else rootProject.file("keystore/overdrive-remote.jks")
    signingConfigs {
        if (ksFile.exists()) create("release") {
            storeFile = ksFile
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "odremote"
            keyAlias = System.getenv("KEY_ALIAS") ?: "odremote"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "odremote"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        debug {
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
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
}
