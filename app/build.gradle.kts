plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The release key is not in this repository. CI writes it from an Actions secret and passes
// its path and passwords in the environment. A release build without them fails here
// instead of falling back to a debug signature.
val ksPath: String? = System.getenv("RELEASE_KEYSTORE_PATH")
val ksPass: String? = System.getenv("RELEASE_STORE_PASSWORD")
val kAlias: String? = System.getenv("RELEASE_KEY_ALIAS")
val kPass: String? = System.getenv("RELEASE_KEY_PASSWORD")
val keyReady: Boolean = !ksPath.isNullOrBlank() && !ksPass.isNullOrBlank() &&
        !kAlias.isNullOrBlank() && !kPass.isNullOrBlank() && file(ksPath!!).isFile

gradle.taskGraph.whenReady {
    if (keyReady) return@whenReady
    val wantsRelease = allTasks.any {
        it.name.startsWith("packageRelease") || it.name.startsWith("bundleRelease") ||
                it.name == "assembleRelease"
    }
    if (wantsRelease) throw GradleException(
        "Release signing key missing. Set RELEASE_KEYSTORE_PATH, RELEASE_STORE_PASSWORD, " +
                "RELEASE_KEY_ALIAS and RELEASE_KEY_PASSWORD. This app is never signed with a debug key."
    )
}

android {
    namespace = "com.mybot.igreply"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.mybot.igreply"
        minSdk = 24
        targetSdk = 34
        versionCode = 36
        versionName = "2.8.11"
    }
    signingConfigs {
        if (keyReady) {
            create("release") {
                storeFile = file(ksPath!!)
                storePassword = ksPass
                keyAlias = kAlias
                keyPassword = kPass
            }
        }
    }
    buildTypes {
        getByName("release") {
            if (keyReady) signingConfig = signingConfigs.getByName("release")
            // R8 full mode with resource shrinking: names are rewritten, unused code and
            // resources are dropped, so a packed copy is not the source of this app.
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
    testImplementation("androidx.test.ext:junit:1.1.5")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.6.8")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.6.8")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
