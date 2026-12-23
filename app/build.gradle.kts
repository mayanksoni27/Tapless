plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tapless.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tapless.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    // Har build ek hi key se sign hoti hai, taaki naya APK purane ke upar bina uninstall kiye install ho.
    signingConfigs {
        create("tapless") {
            storeFile = file("tapless.jks")
            storePassword = "tapless123"
            keyAlias = "tapless"
            keyPassword = "tapless123"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("tapless")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("tapless")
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
    // Koi external library nahi: sab kuch Android ke andar ka hai.
}
