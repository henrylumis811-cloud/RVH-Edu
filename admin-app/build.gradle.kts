plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.henrylumis.rvhadmin"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.henrylumis.rvhedu.admin"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    val signingStorePath = System.getenv("RVH_SIGNING_KEYSTORE_PATH")
    val signingStorePassword = System.getenv("RVH_SIGNING_STORE_PASSWORD")
    val signingKeyAlias = System.getenv("RVH_SIGNING_KEY_ALIAS")
    val signingKeyPassword = System.getenv("RVH_SIGNING_KEY_PASSWORD")
    val signingConfigured = !signingStorePath.isNullOrBlank() && !signingStorePassword.isNullOrBlank() &&
        !signingKeyAlias.isNullOrBlank() && !signingKeyPassword.isNullOrBlank()
    if (signingConfigured) {
        signingConfigs.create("rvhStable") {
            storeFile = file(signingStorePath!!)
            storePassword = signingStorePassword
            keyAlias = signingKeyAlias
            keyPassword = signingKeyPassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (signingConfigured) signingConfig = signingConfigs.getByName("rvhStable")
        }
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
