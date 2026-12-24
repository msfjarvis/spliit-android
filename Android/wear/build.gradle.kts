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
  //noinspection UseTomlInstead
  implementation("com.google.android.gms:play-services-wearable:19.0.0")
  //noinspection UseTomlInstead
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  //noinspection UseTomlInstead
  implementation("androidx.work:work-runtime-ktx:${libs.versions.workmanager.get()}")
  implementation("androidx.wear.compose:compose-material3:1.8.0-beta01")
  testImplementation(libs.junit.jupiter.api)
  testRuntimeOnly(libs.junit.jupiter.engine)
  testRuntimeOnly(libs.junit.platform.launcher)
  //noinspection UseTomlInstead
  implementation("androidx.glance.wear:wear:1.0.0-alpha25")
  //noinspection UseTomlInstead
  implementation("androidx.glance.wear:wear-core:1.0.0-alpha25")
  //noinspection UseTomlInstead
  implementation("androidx.glance.wear:wear-tooling-preview:1.0.0-alpha25")
  //noinspection UseTomlInstead
  implementation("androidx.compose.remote:remote-creation-compose:1.0.0-alpha26")
  //noinspection UseTomlInstead
  implementation("androidx.compose.remote:remote-creation:1.0.0-alpha26")
  //noinspection UseTomlInstead
  implementation("androidx.compose.remote:remote-core:1.0.0-alpha26")
  //noinspection UseTomlInstead
  implementation("androidx.compose.remote:remote-tooling-preview:1.0.0-alpha26")
  //noinspection UseTomlInstead
  implementation("androidx.wear.compose.remote:remote-material3:1.0.0-alpha18")
  //noinspection UseTomlInstead
  implementation("androidx.wear.tiles:tiles:1.6.2")
  //noinspection UseTomlInstead
  implementation("androidx.wear.tiles:tiles-tooling-preview:1.6.2")
  //noinspection UseTomlInstead
  implementation("androidx.wear.protolayout:protolayout:1.4.2")
  //noinspection UseTomlInstead
  implementation("androidx.wear.protolayout:protolayout-material3:1.4.2")
  //noinspection UseTomlInstead
  implementation("androidx.wear.protolayout:protolayout-expression:1.4.2")
}
