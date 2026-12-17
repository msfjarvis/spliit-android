/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.StatFs
import dev.msfjarvis.spliit.android.BuildConfig
import java.util.Locale
import java.util.TimeZone

internal fun collectEnvironment(context: Context): List<DebugEnvironmentSection> {
  val app = context.applicationContext
  val displayMetrics = app.resources.displayMetrics
  val runtime = Runtime.getRuntime()
  val memory = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
  val memoryInfo = memory?.let { manager ->
    ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
  }
  val cacheStats = runCatching { StatFs(app.cacheDir.absolutePath) }.getOrNull()

  return listOf(
    DebugEnvironmentSection(
      heading = "App",
      fields =
        listOf(
          DebugEnvironmentField("package", BuildConfig.APPLICATION_ID),
          DebugEnvironmentField("versionName", BuildConfig.VERSION_NAME),
          DebugEnvironmentField("versionCode", BuildConfig.VERSION_CODE.toString()),
          DebugEnvironmentField("buildType", BuildConfig.BUILD_TYPE),
          DebugEnvironmentField("debuggable", BuildConfig.DEBUG.toString()),
        ),
    ),
    DebugEnvironmentSection(
      heading = "Android",
      fields =
        listOf(
          DebugEnvironmentField("release", Build.VERSION.RELEASE),
          DebugEnvironmentField("sdkInt", Build.VERSION.SDK_INT.toString()),
          DebugEnvironmentField(
            "securityPatch",
            Build.VERSION.SECURITY_PATCH.ifBlank { "unknown" },
          ),
          DebugEnvironmentField("buildId", Build.ID),
          DebugEnvironmentField("buildDisplay", Build.DISPLAY),
        ),
    ),
    DebugEnvironmentSection(
      heading = "Device",
      fields =
        listOf(
          DebugEnvironmentField("manufacturer", Build.MANUFACTURER),
          DebugEnvironmentField("brand", Build.BRAND),
          DebugEnvironmentField("model", Build.MODEL),
          DebugEnvironmentField("device", Build.DEVICE),
          DebugEnvironmentField("hardware", Build.HARDWARE),
          DebugEnvironmentField("supportedAbis", Build.SUPPORTED_ABIS.joinToString(", ")),
        ),
    ),
    DebugEnvironmentSection(
      heading = "Runtime",
      fields =
        listOf(
          DebugEnvironmentField("locale", Locale.getDefault().toLanguageTag()),
          DebugEnvironmentField("locales", app.resources.configuration.locales.toLanguageTags()),
          DebugEnvironmentField("timeZone", TimeZone.getDefault().id),
          DebugEnvironmentField("pid", Process.myPid().toString()),
          DebugEnvironmentField("availableProcessors", runtime.availableProcessors().toString()),
          DebugEnvironmentField("jvmMaxMemoryMb", (runtime.maxMemory() / 1_048_576L).toString()),
          DebugEnvironmentField(
            "deviceMemoryAvailableMb",
            if (memoryInfo != null) (memoryInfo.availMem / 1_048_576L).toString() else "unknown",
          ),
          DebugEnvironmentField(
            "deviceMemoryTotalMb",
            if (memoryInfo != null) (memoryInfo.totalMem / 1_048_576L).toString() else "unknown",
          ),
          DebugEnvironmentField(
            "cacheAvailableMb",
            cacheStats?.let { (it.availableBytes / 1_048_576L).toString() } ?: "unknown",
          ),
          DebugEnvironmentField(
            "cacheTotalMb",
            cacheStats?.let { (it.totalBytes / 1_048_576L).toString() } ?: "unknown",
          ),
          DebugEnvironmentField(
            "displayPixels",
            "${displayMetrics.widthPixels}x${displayMetrics.heightPixels}",
          ),
          DebugEnvironmentField("displayDensityDpi", displayMetrics.densityDpi.toString()),
        ),
    ),
    DebugEnvironmentSection(
      heading = "ML Kit dependencies",
      fields =
        listOf(
          DebugEnvironmentField(
            "googlePlayServices",
            installedPackageVersion(app, "com.google.android.gms"),
          ),
          DebugEnvironmentField(
            "aicore",
            installedPackageVersion(app, "com.google.android.aicore"),
          ),
          DebugEnvironmentField(
            "androidSystemIntelligence",
            installedPackageVersion(app, "com.google.android.as"),
          ),
        ),
    ),
  )
}

private fun installedPackageVersion(context: Context, packageName: String): String =
  try {
    val info =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION") context.packageManager.getPackageInfo(packageName, 0)
      }
    info.versionName ?: "installed (unknown version)"
  } catch (_: PackageManager.NameNotFoundException) {
    "not installed"
  }
