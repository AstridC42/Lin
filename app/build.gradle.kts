/*
 * Copyright 2026 The Yoru Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * Version, supplied by the release workflow.
 *
 * The fallbacks are what a local build gets. CI packs the semantic version and a build number into
 * versionCode so that every build Android sees is newer than the last - literals here would make
 * them all look identical and block the upgrade.
 */
val linVersionName: String = System.getenv("LIN_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.1.0"
val linVersionCode: Int = System.getenv("LIN_VERSION_CODE")?.toIntOrNull() ?: 1

/**
 * The signing key, supplied by CI.
 *
 * This matters more than it looks. A downloaded model lives in the app's own files directory, so
 * uninstalling takes two and a half gigabytes with it - which means builds that cannot be
 * installed over each other cost a full re-download every time. Debug keys are generated per
 * machine, so CI has to sign with one stable key or every update is an uninstall.
 *
 * Without one configured, the release build falls back to the debug key: `assembleRelease` still
 * works on a fresh clone, and the result is installable but not upgrade-compatible.
 */
val linKeystoreFile: File? =
    System.getenv("LIN_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.hilt.application)
  alias(libs.plugins.ksp)
}

android {
  namespace = "com.lin.agent"
  compileSdk { this.version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    // Stays `com.lin.agent` although the app is now called Yoru, and the rename must not
    // touch it. Android has no notion of an app being renamed: the id *is* the identity, so
    // changing it does not rename the installed app, it describes a different one. The new
    // id would install beside the old app rather than over it, and everything the old one
    // holds - remembered things, the server address, MCP servers, the persona answers - lives
    // in that app's own private storage, which nothing with a different id can read. The
    // cost of keeping it is a package name nobody sees; the cost of changing it is the
    // user's memories stranded in an app the launcher no longer shows.
    //
    // It is also not a replacement for the archived fork's com.lin.assistant, which is why
    // both can install side by side.
    applicationId = "com.lin.agent"
    minSdk = 31
    targetSdk = 37
    versionCode = linVersionCode
    versionName = linVersionName
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    if (linKeystoreFile != null) {
      create("release") {
        storeFile = linKeystoreFile
        storePassword = System.getenv("LIN_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("LIN_KEY_ALIAS")
        keyPassword = System.getenv("LIN_KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      signingConfig =
        if (linKeystoreFile != null) signingConfigs.getByName("release")
        else signingConfigs.getByName("debug")
    }
  }

  // One APK per ABI, plus a universal fallback. The LiteRT native libraries dominate the download
  // - the universal APK is around 87 MB and a device-matched one is closer to 40 - and on a phone
  // connection that difference is worth the extra build time.
  // Yoru's APKs are arm64, armeabi-v7a and x86_64 (below). The speech library also carries
  // 32-bit x86, which no split wants and which would add 37 MB to the universal APK.
  // Compressed inside the APK: a much smaller download, unpacked once at install.
  packaging { jniLibs { excludes += "lib/x86/**"; useLegacyPackaging = true } }

  splits {
    abi {
      isEnable = true
      reset()
      include("arm64-v8a", "armeabi-v7a", "x86_64")
      isUniversalApk = true
    }
  }

  // Note for later: AGP 9 generates unit tests for one build type only, and it
  // defaults to debug - which is what CI runs here. When releases start, this
  // needs testBuildType = "release" or the release test task will not exist.
  // The fork's CI failed on exactly that.

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    // Off by default since AGP 8, and Yoru has one interface: the privileged service Shizuku
    // starts for us. Without this the .aidl is not compiled and IPrivileged does not exist.
    aidl = true
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_11)
    // LiteRT-LM 0.18 ships against the Kotlin 2.4.0 stdlib, whose metadata version this
    // compiler (2.2.21) refuses to read. The archived fork carries the same flag for the same
    // reason, which is how this toolchain is known to work with these models.
    //
    // It suppresses a real check, so it is worth stating what the risk is: if the library used a
    // 2.4 language feature in its public API, this would compile and fail at runtime. Bumping
    // Kotlin instead would mean moving AGP and KSP too, which is a bigger change than this app
    // should make before it has run on a phone once.
    freeCompilerArgs.addAll("-Xskip-metadata-version-check")
  }
}

dependencies {
  implementation(project(":core"))
  implementation(project(":engine"))
  // Photo cut-out: the interactive segmenter. See model/Segmenter.
  implementation(libs.tasks.vision)
  // The watch app talks to the phone over Wear OS's Data Layer. See wear/WearBridge.
  implementation(libs.play.services.wearable)
  implementation(libs.kotlinx.coroutines.play.services)
  // Home screen widgets. See widget/.
  implementation(libs.glance.appwidget)
  // Yoru's own voice and hearing, on the phone. See voice/LinVoice and voice/LinEars.
  implementation(libs.sherpa.onnx)
  implementation(libs.glance.material3)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  // ProcessLifecycleOwner, for one question: does this app have a window on screen? It decides
  // whether the wake word may open the panel at all - see WakeRoute. Already on the classpath
  // through something else, and declared here because a transitive dependency is not a promise.
  implementation(libs.androidx.lifecycle.process)
  // The hinge, through Jetpack rather than Samsung's SDK: the same answer on every foldable,
  // and already on the classpath through material3-adaptive. Declared because Fold.kt reads
  // it directly, and a transitive dependency is not a promise.
  implementation(libs.androidx.window)
  // Borrowing the ADB shell's privileges, with the user's consent, so that "turn wi-fi off"
  // turns wi-fi off instead of opening the panel. `api` is the client; `provider` is the
  // ContentProvider in the manifest that Shizuku uses to find this app.
  implementation(libs.shizuku.api)
  implementation(libs.shizuku.provider)
  // The screen Android Auto shows. `app` is the templates and the host protocol; `projected`
  // is the Android Auto half of it, as opposed to a car with Android built in.
  implementation(libs.androidx.car.app)
  implementation(libs.androidx.car.app.projected)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.ui)
  implementation(libs.androidx.ui.graphics)
  implementation(libs.androidx.ui.tooling.preview)
  implementation(libs.androidx.material3)
  implementation(libs.androidx.material.icons.core)
  implementation(libs.androidx.material3.adaptive)
  implementation(libs.androidx.splashscreen)
  implementation(libs.hilt.android)
  implementation(libs.hilt.navigation.compose)
  ksp(libs.hilt.android.compiler)
  debugImplementation(libs.androidx.ui.tooling)

  testImplementation(libs.junit)
}
