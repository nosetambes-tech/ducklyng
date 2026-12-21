plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
}

android {
    namespace = "com.ducklyng.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ducklyng.keyboard"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    // Llave fija para que cada APK nuevo se pueda instalar encima del anterior.
    // Es una llave de uso personal (no protege nada sensible). Ver README.
    signingConfigs {
        create("ducklyng") {
            storeFile = file("ducklyng.jks")
            storePassword = "ducklyng-local"
            keyAlias = "ducklyng"
            keyPassword = "ducklyng-local"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("ducklyng")
        }
        debug {
            signingConfig = signingConfigs.getByName("ducklyng")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        jvmToolchain(17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
}
