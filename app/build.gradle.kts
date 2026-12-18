import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.fieldnav.kxpqzm"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// App libraries (defined cleanly in gradle/libs.versions.toml).
// Unused templates remain commented out to keep the APK fast and small.
dependencies {
  // --- Jetpack Compose UI Framework (modern declarative Android screens) ---
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose) // Hosts Compose inside MainActivity
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)     // Standard Material vector icons
  implementation(libs.androidx.compose.material.icons.extended) // Extended agricultural/navigation icons
  implementation(libs.androidx.compose.material3)               // Material 3 buttons, cards, sheets
  implementation(libs.androidx.compose.ui)                      // Core Compose rendering engine
  implementation(libs.androidx.compose.ui.graphics)             // Custom Canvas/Path drawing (lightbar, thumbnails)
  implementation(libs.androidx.compose.ui.tooling.preview)      // Android Studio layout previews
  implementation(libs.androidx.core.ktx)                        // Kotlin extension helpers for Android APIs

  // --- Offline Storage & Preferences ---
  implementation(libs.androidx.datastore.preferences) // Async key-value storage for themes, map URL, backend profile
  implementation(libs.androidx.room.ktx)              // Kotlin Coroutines/Flow support for SQLite database
  implementation(libs.androidx.room.runtime)          // Room local SQLite database (saved tracks & tractor setup)

  // --- Lifecycle, State Management & Navigation ---
  implementation(libs.androidx.lifecycle.runtime.compose)    // Safely observes StateFlow when screen is visible
  implementation(libs.androidx.lifecycle.runtime.ktx)        // Lifecycle-aware coroutine helpers
  implementation(libs.androidx.lifecycle.viewmodel.compose)  // Holds FieldNavViewModel across phone rotations
  implementation(libs.androidx.navigation.compose)           // Type-safe screen routing & nested backstack

  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)

  // --- Coroutines & JSON Serialization ---
  implementation(libs.kotlinx.coroutines.android) // Keeps GPS, math & database reads off the main UI thread
  implementation(libs.kotlinx.coroutines.core)    // Flow streams and async primitives
  implementation(libs.kotlinx.serialization.json) // Type-safe navigation route keys & JSON models
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)

  // --- Cloud Sync, Real GPS Hardware & OpenGL Big-Farm Mapping ---
  implementation(libs.okhttp)                 // Real-time WebSocket client streaming tractor telemetry
  implementation(libs.play.services.location) // FusedLocationProviderClient for real tractor/phone GPS hardware
  implementation(libs.retrofit)               // Typed REST API contract for syncing fields & saved tracks
  implementation(libs.maplibre.android.opengl) // MapLibre Native OpenGL SDK: GPU-accelerated farm map & GeoJSON layers

  // --- Automated JVM Unit Testing ---
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
