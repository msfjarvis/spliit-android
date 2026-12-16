/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
@file:Suppress("UnstableApiUsage")

plugins {
  id("dev.msfjarvis.android-application")
  id("dev.msfjarvis.rename-artifacts")
  id("dev.msfjarvis.kotlin-android")
  id("dev.msfjarvis.versioning-plugin")
  alias(libs.plugins.kotlin.composeCompiler)
  alias(libs.plugins.kotlin.serialization)
}

dependencies {
  implementation(libs.coil3.compose)
  implementation(libs.coil3.network.okhttp)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.mlkit.barcode)
  implementation(libs.mlkit.text)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.kotlinx.serialization.json)
  debugImplementation(libs.androidx.compose.ui.tooling)
  testImplementation(libs.junit.jupiter.api)
  testRuntimeOnly(libs.junit.jupiter.engine)
  testRuntimeOnly(libs.junit.platform.launcher)
}

android {
  namespace = "dev.msfjarvis.spliit.android"
  defaultConfig.applicationId = "dev.msfjarvis.spliit.android"
  defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  buildFeatures.compose = true
  testOptions.customSuites {
    create("resourceSuite") {
      targetVariants += "debug"
      hostJar {
        enableAndroidResources = true
        dependencies {
          implementation(libs.junit.jupiter.api)
          implementation(libs.androidx.compose.runtime)
        }
      }
      useJunitEngine {
        includeEngines += "junit-jupiter"
        enginesDependencies.add(libs.junit.jupiter.engine)
        enginesDependencies.add(libs.junit.platform.launcher)
      }
      targets { create("default") }
    }
  }
  buildTypes.getByName("release") { ndk { abiFilters += "arm64-v8a" } }
  buildTypes.create("internal") {
    matchingFallbacks += "release"
    signingConfig = signingConfigs["debug"]
    applicationIdSuffix = ".internal"
    isDebuggable = true
  }
}
