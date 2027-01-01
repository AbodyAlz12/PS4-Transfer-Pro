plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    buildFeatures { buildConfig = true }
    namespace = "com.abody.ps4transfer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.abody.ps4transfer"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2-BETA"
        buildConfigField("int", "BUILD_NUMBER", (project.findProperty("buildNumber")?.toString() ?: "0"))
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

dependencies {
    implementation("androidx.core:core:1.15.0")
    testImplementation("junit:junit:4.13.2")
}
