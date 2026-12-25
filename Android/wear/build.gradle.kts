/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
plugins {
  id("dev.msfjarvis.android-application")
  id("dev.msfjarvis.kotlin-android")
  alias(libs.plugins.kotlin.composeCompiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "dev.msfjarvis.spliit.wear"
  defaultConfig.applicationId = "dev.msfjarvis.spliit.android"
  defaultConfig.minSdk = 29
  buildFeatures.compose = true
  defaultConfig.versionCode = 2
  defaultConfig.versionName = "1.1"
  buildTypes.create("internal") {
    matchingFallbacks += "release"
    signingConfig = signingConfigs["debug"]
    applicationIdSuffix = ".internal"
    isDebuggable = true
  }
}

dependencies {
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.play.services.wearable)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.wear.compose.material3)
  testImplementation(libs.junit.jupiter.api)
  testRuntimeOnly(libs.junit.jupiter.engine)
  testRuntimeOnly(libs.junit.platform.launcher)
  implementation(libs.androidx.glance.wear)
  implementation(libs.androidx.glance.wear.core)
  implementation(libs.androidx.glance.wear.tooling.preview)
  implementation(libs.androidx.compose.remote.creation.compose)
  implementation(libs.androidx.compose.remote.creation)
  implementation(libs.androidx.compose.remote.core)
  implementation(libs.androidx.compose.remote.tooling.preview)
  implementation(libs.androidx.wear.compose.remote.material3)
  implementation(libs.androidx.wear.tiles)
  implementation(libs.androidx.wear.tiles.tooling.preview)
  implementation(libs.androidx.wear.protolayout)
  implementation(libs.androidx.wear.protolayout.material3)
  implementation(libs.androidx.wear.protolayout.expression)
}
