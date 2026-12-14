plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.nbafantasy"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.example.nbafantasy"
        minSdk = 25
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        // Robolectric needs the merged resources and manifest to start real activities.
        unitTests.isIncludeAndroidResources = true
        // Robolectric loads a full Android framework per test class; the 512 MB default isn't enough.
        unitTests.all { it.maxHeapSize = "2g" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    // Compose UI tests that run on the JVM through Robolectric (no emulator needed)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // Fake image loader so headshot tests never touch the network
    testImplementation("io.coil-kt:coil-test:2.7.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Retrofit (for API calls)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")

    // Gson Converter (to parse JSON from your Spring Boot app)
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // Kotlin Coroutines (for asynchronous network requests)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // ViewModel utilities for Compose (state management)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // OkHttp (REQUIRED for JWT Interceptor logic)
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    // OkHttp Logging Interceptor (Good for debugging network issues)
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")

    // Android DataStore (To safely persist the JWT)
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Coil (async image loading + caching for player headshots)
    implementation("io.coil-kt:coil-compose:2.7.0")
}