/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
@file:Suppress("UnstableApiUsage")

pluginManagement {
  repositories {
    exclusiveContent {
      forRepository { google() }
      filter {
        includeGroup("androidx.baselineprofile")
        includeGroup("androidx.benchmark")
        includeGroup("androidx.databinding")
        includeGroupAndSubgroups("androidx.navigation")
        includeGroup("com.google.testing.platform")
        includeGroupAndSubgroups("com.android")
      }
    }
    exclusiveContent {
      forRepository { gradlePluginPortal() }
      filter {
        includeModule("org.gradle.android.cache-fix", "org.gradle.android.cache-fix.gradle.plugin")
        includeModule("gradle.plugin.org.gradle.android", "android-cache-fix-gradle-plugin")
        includeModule("com.gradle", "develocity-gradle-plugin")
        includeModule("com.gradle.develocity", "com.gradle.develocity.gradle.plugin")
      }
    }
    includeBuild("build-logic")
    mavenCentral { mavenContent { releasesOnly() } }
  }
}

plugins {
  // Keep in sync with the AGP version in libs.versions.toml.
  id("com.android.settings") version "9.6.0-alpha09"
  id("com.gradle.develocity") version "4.6.2"
}

android {
  // Keep in sync with the Kotlin version in libs.versions.toml.
  kotlinGradlePluginVersion = "2.5.0"
  compileSdk {
    version = release(37) { minorApiLevel = 2 }
  }
  minSdk { version = release(28) }
  targetSdk { version = release(37) }
}

develocity {
  buildScan {
    termsOfUseUrl = "https://gradle.com/help/legal-terms-of-use"
    termsOfUseAgree = if (System.getenv("GITHUB_WORKFLOW").isNullOrEmpty()) "no" else "yes"
    publishing.onlyIf { !System.getenv("GITHUB_WORKFLOW").isNullOrEmpty() }
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google {
      content {
        includeGroupAndSubgroups("androidx")
        includeGroupAndSubgroups("com.android")
        includeGroupAndSubgroups("com.google.android.gms")
        includeGroupAndSubgroups("com.google.mlkit")
        includeGroupAndSubgroups("com.google.android.odml")
        includeGroupAndSubgroups("com.google.android.datatransport")
        includeGroupAndSubgroups("com.google.firebase")
        includeGroupAndSubgroups("com.google.android.libraries")
        includeModule("com.google.android.material", "material")
        includeGroup("com.google.testing.platform")
      }
    }
    maven("https://androidx.dev/storage/compose-compiler/repository") {
      name = "Compose Compiler Snapshots"
      content { includeGroup("androidx.compose.compiler") }
    }
    mavenCentral { mavenContent { releasesOnly() } }
  }
}

rootProject.name = "Android_Template"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include("android", "wear")
