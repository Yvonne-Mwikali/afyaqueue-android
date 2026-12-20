import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Firebase config: app/google-services.json (preferred) when present;
// otherwise the public client values from local.properties (never committed).
// See README → Firebase setup. Admin/service-account keys never go here.
// Crashlytics' Gradle plugin (R8 mapping upload) needs the google_app_id that
// google-services generates, so it rides along with it. The runtime SDK works
// either way; without the json, release stack traces stay obfuscated.
val hasGoogleServices = file("google-services.json").exists()
if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun firebaseProp(key: String): String =
    (localProps.getProperty("afyaqueue.firebase.$key") ?: "").replace("\"", "")

android {
    namespace = "com.afyaqueue.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.afyaqueue.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("boolean", "HAS_GOOGLE_SERVICES", hasGoogleServices.toString())
        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebaseProp("apiKey")}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebaseProp("appId")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebaseProp("projectId")}\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${firebaseProp("storageBucket")}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${firebaseProp("messagingSenderId")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Firebase exception types touch Android stubs in their static init (plain JVM tests).
    testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.crashlytics)
    implementation(libs.timber)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
}
