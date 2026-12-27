plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    dependencies {
        implementation("androidx.core:core:1.15.0")
    }
}

android {
    namespace = "com.abody.ps4transfer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.abody.ps4transfer"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.1-BETA"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
