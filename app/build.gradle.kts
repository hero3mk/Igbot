plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.mybot.igreply"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.mybot.igreply"
        minSdk = 24
        targetSdk = 34
        versionCode = 10
        versionName = "2.5.3"
    }
    // One fixed key for every build, so an update installs over the old app
    // without uninstalling: rules, points and the notification access stay.
    signingConfigs {
        create("release") {
            storeFile = file("../keystore/replix.jks")
            storePassword = "replix2026"
            keyAlias = "replix"
            keyPassword = "replix2026"
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
