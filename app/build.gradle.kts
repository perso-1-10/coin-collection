plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "io.github.perso110.coins"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.perso110.coins"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.6.0"
    }
    // The key and password come from the environment and are never committed.
    val keyFile = System.getenv("SIGNING_KEY_FILE")
    val keyPassword = System.getenv("SIGNING_PASSWORD")
    if (keyFile != null) signingConfigs {
        create("release") {
            storeFile = file(keyFile)
            storePassword = keyPassword
            keyAlias = "coin"
            this.keyPassword = keyPassword
        }
    }
    buildTypes {
        release { if (keyFile != null) signingConfig = signingConfigs.getByName("release") }
        // Test builds install separately, so they can never clash with the signed release.
        debug { applicationIdSuffix = ".test"; versionNameSuffix = "-test" }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    testImplementation("junit:junit:4.13.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
