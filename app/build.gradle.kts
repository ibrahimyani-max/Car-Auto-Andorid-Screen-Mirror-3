plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ibrahim.arabayansit"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ibrahim.arabayansit"
        minSdk = 29          // Android 10+
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    // Sabit imza: yeni sürümler eskisinin üstüne kurulur (kaldırıp yeniden kurmak gerekmez).
    signingConfigs {
        create("sabit") {
            storeFile = rootProject.file("keystore/release.jks")
            storePassword = "arabayansit123"
            keyAlias = "arabayansit"
            keyPassword = "arabayansit123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("sabit")
        }
        debug {
            signingConfig = signingConfigs.getByName("sabit")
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
    // Android Auto şablon kütüphanesi (navigasyon yüzeyi = serbest çizim alanı)
    implementation("androidx.car.app:app:1.4.0")
    implementation("androidx.car.app:app-projected:1.4.0")
}
