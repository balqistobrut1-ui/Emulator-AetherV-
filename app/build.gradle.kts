import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk = 36
  // Pinned like upstream ARMSX2; the core is built with this exact NDK.
  ndkVersion = "29.0.14206865"

  defaultConfig {
    applicationId = "com.aistudio.aetherv.kxmpzq"
    // ARMSX2's core requires API 26+ (same floor as upstream ARMSX2's own app).
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      abiFilters += listOf("arm64-v8a")
    }

    externalNativeBuild {
      cmake {
        // Same flags as upstream ARMSX2's release build (platforms/android/app/build.gradle.kts),
        // minus LTO/debug info so CI finishes in reasonable time.
        arguments += listOf(
          "-DANDROID=true",
          "-DANDROID_STL=c++_static",
          "-DCMAKE_BUILD_TYPE=Release",
          "-DLTO_PCSX2_CORE=OFF",
          "-DCMAKE_C_FLAGS=-O2",
          "-DCMAKE_CXX_FLAGS=-O2",
          "-DARMSX2_ENABLE_LSFG=OFF"
        )
        // libemucore.so is the only native library AetherV loads.
        targets += listOf("emucore")
        // CI sets AETHERV_CCACHE=1 so repeat builds of the huge PCSX2 tree reuse object files.
        if (System.getenv("AETHERV_CCACHE") == "1") {
          arguments += listOf(
            "-DCMAKE_C_COMPILER_LAUNCHER=ccache",
            "-DCMAKE_CXX_COMPILER_LAUNCHER=ccache"
          )
        }
      }
    }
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
  // Build the real ARMSX2/PCSX2 ARM64 core straight from its own Android CMake entry point
  // (pinned git submodule third_party/ARMSX2). No AetherV-side JNI shim, no placeholder library.
  externalNativeBuild {
    cmake {
      path = file("${rootDir}/third_party/ARMSX2/platforms/android/app/src/main/cpp/CMakeLists.txt")
      version = "3.31.6"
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

// ---- ARMSX2 inputs taken from the pinned submodule at build time --------------------------------
// 1) SDL's Java glue (org.libsdl.app): SDL3 is linked statically into libemucore and registers
//    natives on these classes in JNI_OnLoad, so they must be in the APK.
// 2) Runtime resources the core reads from its data folder (fonts, controller DB, patches, ...).
// AGP 9 rejects a Provider in sourceSets (android.sourceset.disallowProvider), so concrete Files are
// passed and the task dependencies are declared explicitly below.
val armsx2Root = rootProject.layout.projectDirectory.dir("third_party/ARMSX2")
val armsx2JavaDir = layout.buildDirectory.dir("generated/armsx2-java")
val armsx2AssetsDir = layout.buildDirectory.dir("generated/armsx2-assets")

val copyArmsx2Java by tasks.registering(Sync::class) {
  from(armsx2Root.dir("platforms/android/app/src/main/java/org/libsdl")) { into("org/libsdl") }
  into(armsx2JavaDir)
}
val copyArmsx2Assets by tasks.registering(Sync::class) {
  from(armsx2Root.dir("bin/resources")) {
    exclude("shaders/**", "GameIndex.yaml", "fonts/Twemoji*")
    into("resources")
  }
  from(armsx2Root.dir("platforms/android/app/src/main/assets/resources")) { into("resources") }
  into(armsx2AssetsDir)
}
android.sourceSets.getByName("main").java.srcDir(armsx2JavaDir.get().asFile)
android.sourceSets.getByName("main").assets.srcDir(armsx2AssetsDir.get().asFile)
tasks.matching { t ->
  t.name == "preBuild" || t.name.startsWith("compile") || t.name.startsWith("ksp") ||
    t.name.endsWith("Assets") || t.name.contains("Lint")
}.matching { t -> !t.name.startsWith("copyArmsx2") }.configureEach {
  dependsOn(copyArmsx2Java, copyArmsx2Assets)
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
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
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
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
  // "ksp"(libs.moshi.kotlin.codegen)
}
