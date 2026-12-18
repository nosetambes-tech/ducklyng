plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.ducklyng.chat"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ducklyng.chat"
        minSdk = 29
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
    buildFeatures {
        compose = true
    }
    packaging {
        jniLibs {
            // El motor carga las variantes de CPU desde nativeLibraryDir: hay que extraerlas.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(project(":lib"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
}
