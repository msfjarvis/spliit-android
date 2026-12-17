/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.settings

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.msfjarvis.spliit.android.diagnostics.DIAGNOSTICS_TAG
import dev.msfjarvis.spliit.android.diagnostics.DebugLogExporter
import dev.msfjarvis.spliit.android.diagnostics.saveDebugLog
import dev.msfjarvis.spliit.android.diagnostics.shareDebugLog
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class DebugLogAction {
  SHARE,
  SAVE,
}

/** Hosts the settings screen and owns the asynchronous debug log export lifecycle. */
@Composable
internal fun SettingsRouteContent(
  strings: SettingsStringIds,
  versionText: String,
  onDone: () -> Unit,
  onOpenExternalLink: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var activeAction by remember { mutableStateOf<DebugLogAction?>(null) }
  var debugLogExportError by remember { mutableStateOf(false) }

  fun startExport(action: DebugLogAction, deliver: suspend (File) -> Unit) {
    if (activeAction != null) return
    activeAction = action
    debugLogExportError = false
    scope.launch {
      try {
        val file = DebugLogExporter(context.applicationContext).export()
        deliver(file)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        Log.e(DIAGNOSTICS_TAG, "Debug log export failed", error)
        debugLogExportError = true
      } finally {
        activeAction = null
      }
    }
  }

  val saveLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {
      destination ->
      if (destination != null) {
        startExport(DebugLogAction.SAVE) { file -> saveDebugLog(context, file, destination) }
      }
    }

  SettingsScreen(
    strings = strings,
    versionText = versionText,
    onDone = onDone,
    onOpenExternalLink = onOpenExternalLink,
    onExportDebugLogs = {
      startExport(DebugLogAction.SHARE) { file -> shareDebugLog(context, file) }
    },
    onSaveDebugLogs = {
      if (activeAction == null) {
        saveLauncher.launch(DebugLogExporter.suggestedFileName())
      }
    },
    isExportingDebugLogs = activeAction == DebugLogAction.SHARE,
    isSavingDebugLogs = activeAction == DebugLogAction.SAVE,
    debugLogExportError = debugLogExportError,
  )
}
