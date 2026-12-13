import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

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
      // 3.22.1 is the CMake the proven CI core build (armsx2-android-core.yml) uses on this NDK.
      version = "3.22.1"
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

// ---- Native prerequisites the ARMSX2 core needs before CMake can configure -----------------------
// Done from Gradle (not only from CI YAML) so any workflow or a local build gets them:
//  * shaderc's third_party tree (SPIRV-Tools, SPIRV-Headers, glslang, ...) is NOT vendored in ARMSX2;
//    `utils/git-sync-deps` fetches the exact pinned revisions listed in shaderc/DEPS.
//  * librashader is Rust and needs the aarch64-linux-android target installed.
val shadercDir = armsx2Root.dir("platforms/android/app/src/main/cpp/3rdparty/shaderc").asFile
val syncShadercDeps by tasks.registering(Exec::class) {
  group = "armsx2"
  description = "Fetch shaderc's pinned SPIRV-Tools/SPIRV-Headers/glslang dependencies."
  // Locals only: a lambda that touches script-level vals cannot be serialized by the configuration cache.
  val dir = shadercDir
  val marker = File(dir, "third_party/spirv-tools/CMakeLists.txt")
  workingDir = dir
  commandLine("python3", "utils/git-sync-deps")
  onlyIf { !marker.exists() }
}
val addRustAndroidTarget by tasks.registering(Exec::class) {
  group = "armsx2"
  description = "Install the Rust target librashader is cross-compiled for."
  commandLine("rustup", "target", "add", "aarch64-linux-android")
  isIgnoreExitValue = true
}
tasks.matching { t ->
  t.name.contains("CMake") || t.name.startsWith("generateJsonModel") || t.name.startsWith("externalNativeBuild")
}.matching { t -> t.name != syncShadercDeps.name && t.name != addRustAndroidTarget.name }.configureEach {
  dependsOn(syncShadercDeps, addRustAndroidTarget)
}

// ---- Automatic integration check, run after every assembleDebug ----------------------------------
// Proves (without running a game) that the APK really contains the ARMSX2 ARM64 core, that the
// core exports the JNI entry points AetherV's Kotlin calls, that the Java classes the native code
// binds to are present, and that no Play!/placeholder engine is packaged.
val verifyEngineApk by tasks.registering {
  group = "verification"
  description = "Verify the debug APK contains libemucore.so (arm64) with the expected JNI symbols."
  val apkDir = layout.buildDirectory.dir("outputs/apk/debug")
  val reportFile = layout.buildDirectory.file("reports/engine-verify.txt")
  onlyIf { apkDir.get().asFile.listFiles()?.any { it.extension == "apk" } == true }
  doLast {
    val lines = mutableListOf<String>()
    fun flush() = reportFile.get().asFile.apply { parentFile.mkdirs() }.writeText(lines.joinToString("\n") + "\n")
    fun ok(msg: String) { lines += "OK   $msg"; println("OK   $msg") }
    fun fail(msg: String): Nothing {
      lines += "FAIL $msg"; println("FAIL $msg"); flush()
      throw GradleException("Engine verification failed: $msg")
    }
    val apk = apkDir.get().asFile.listFiles()!!.first { it.extension == "apk" }
    ok("APK ${apk.name} (${apk.length() / 1024 / 1024} MB)")
    // NB: plain imports above, because inside a Gradle script `java` resolves to the `java {}` extension.
    ZipFile(apk).use { zip ->
      val names = zip.entries().toList().map { it.name }
      val so = "lib/arm64-v8a/libemucore.so"
      if (so !in names) fail("$so tidak ada di APK")
      ok("$so ada di APK")
      val abis = names.filter { it.startsWith("lib/") }.map { it.split('/')[1] }.toSet()
      if (abis != setOf("arm64-v8a")) fail("ABI di APK bukan hanya arm64-v8a: $abis")
      ok("hanya ABI arm64-v8a")
      names.firstOrNull { it.startsWith("lib/") && (it.contains("libPlay") || it.contains("aetherv_ps2")) }
        ?.let { fail("library Play!/placeholder masih ada: $it") }
      ok("tidak ada libPlay / libaetherv_ps2")
      val resCount = names.count { it.startsWith("assets/resources/") && !it.endsWith("/") }
      if (resCount < 5) fail("resource ARMSX2 tidak ter-bundle (hanya $resCount file)")
      ok("$resCount file resource ARMSX2 ter-bundle")

      // --- ELF: architecture and exported JNI symbols
      val bytes = zip.getInputStream(zip.getEntry(so)).readBytes()
      val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
      if (bytes[0] != 0x7f.toByte() || bytes[1] != 'E'.code.toByte()) fail("$so bukan file ELF")
      val machine = bb.getShort(18).toInt() and 0xFFFF
      if (machine != 183) fail("$so bukan AArch64 (e_machine=$machine)")
      ok("$so adalah ELF AArch64 (${bytes.size / 1024 / 1024} MB)")
      val shoff = bb.getLong(0x28)
      val shentsize = bb.getShort(0x3A).toInt() and 0xFFFF
      val shnum = bb.getShort(0x3C).toInt() and 0xFFFF
      val symbols = mutableSetOf<String>()
      for (i in 0 until shnum) {
        val sh = (shoff + i.toLong() * shentsize).toInt()
        if (bb.getInt(sh + 4) != 11) continue // SHT_DYNSYM
        val off = bb.getLong(sh + 0x18).toInt()
        val size = bb.getLong(sh + 0x20).toInt()
        val link = bb.getInt(sh + 0x28)
        val entsize = bb.getLong(sh + 0x38).toInt()
        val strOff = bb.getLong((shoff + link.toLong() * shentsize).toInt() + 0x18).toInt()
        for (k in 0 until size / entsize) {
          val e = off + k * entsize
          if ((bb.getShort(e + 6).toInt() and 0xFFFF) == 0) continue // undefined symbol
          var p = strOff + bb.getInt(e)
          val sb = StringBuilder()
          while (bytes[p] != 0.toByte()) { sb.append(bytes[p].toInt().toChar()); p++ }
          symbols += sb.toString()
        }
      }
      val jni = symbols.filter { it.startsWith("Java_kr_co_iefriends_pcsx2_NativeApp_") }
      ok("${jni.size} simbol JNI NativeApp diekspor oleh libemucore.so")
      val required = listOf(
        "initialize", "setSetting", "commitSettings", "runVMThread", "pause", "resume", "shutdown",
        "hasActiveVM", "onNativeSurfaceCreated", "onNativeSurfaceChanged", "onNativeSurfaceDestroyed",
        "setPadButton", "getBiosInfoFromFd", "getLastBootError", "getLastBootResult", "getFPS",
        "getBuildVersion", "setAspectRatio", "resetKeyStatus"
      )
      for (name in required) {
        if ("Java_kr_co_iefriends_pcsx2_NativeApp_$name" !in symbols) fail("simbol JNI hilang: $name")
      }
      ok("${required.size} simbol JNI yang dipanggil AetherV semuanya ada")

      // --- DEX: classes the native code binds to / calls back into
      val dex = names.filter { it.matches(Regex("classes\\d*\\.dex")) }
        .joinToString("") { String(zip.getInputStream(zip.getEntry(it)).readBytes(), Charsets.ISO_8859_1) }
      for (cls in listOf("Lkr/co/iefriends/pcsx2/NativeApp;", "Lcom/armsx2/BiosInfo;", "Lorg/libsdl/app/SDLControllerManager;")) {
        if (cls !in dex) fail("kelas $cls tidak ada di DEX")
      }
      ok("NativeApp, BiosInfo, dan SDL glue ada di DEX")
      if ("com/virtualapplications/play" in dex) fail("kelas PlayCore masih ada di DEX")
      ok("tidak ada kelas PlayCore di DEX")
    }
    flush()
  }
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(verifyEngineApk) }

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
