/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import android.content.Context
import android.util.Log
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class DebugLogExporter(private val context: Context) {
  suspend fun export(): File =
    withContext(Dispatchers.IO) {
      val now = Instant.now()
      val generatedAt =
        DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault()).format(now)
      Log.i(DIAGNOSTICS_TAG, "event=debug_export_start")
      val environment =
        DebugLogReport.environmentDocument(
          generatedAt,
          collectEnvironment(context.applicationContext),
        )
      val logcat = LogcatCapture.capture()
      val directory = File(context.cacheDir, DIRECTORY_NAME).apply { mkdirs() }
      directory.listFiles()?.filter(File::isFile)?.forEach(File::delete)
      val fileName = fileName(now)
      val output = File(directory, fileName)
      DebugLogReport.writeArchive(
        output,
        linkedMapOf(
          DebugLogReport.ENVIRONMENT_FILE to environment,
          DebugLogReport.LOGCAT_FILE to logcat,
        ),
      )
      Log.i(DIAGNOSTICS_TAG, "event=debug_export_complete file=$fileName bytes=${output.length()}")
      output
    }

  companion object {
    private const val DIRECTORY_NAME = "debug-logs"
    private val FILE_TIMESTAMP: DateTimeFormatter =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)

    fun suggestedFileName(): String = fileName(Instant.now())

    private fun fileName(now: Instant): String = "spliit-debug-${FILE_TIMESTAMP.format(now)}.zip"
  }
}
