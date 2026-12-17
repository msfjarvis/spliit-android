/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import dev.msfjarvis.spliit.android.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun shareDebugLog(context: Context, file: File) {
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.debug-logs", file)
  val send =
    Intent(Intent.ACTION_SEND).apply {
      type = "application/zip"
      putExtra(Intent.EXTRA_STREAM, uri)
      clipData = ClipData.newRawUri("debug logs", uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  context.startActivity(
    Intent.createChooser(send, context.getString(R.string.settings_debug_logs_share))
  )
}

internal suspend fun saveDebugLog(context: Context, file: File, destination: Uri) =
  withContext(Dispatchers.IO) {
    val output =
      context.contentResolver.openOutputStream(destination, "wt")
        ?: throw IOException("Unable to open selected debug log file")
    output.use { stream ->
      file.inputStream().use { input -> input.copyTo(stream) }
    }
  }
