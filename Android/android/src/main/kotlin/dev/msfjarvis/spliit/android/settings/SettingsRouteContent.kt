/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.settings

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.msfjarvis.spliit.android.diagnostics.DIAGNOSTICS_TAG
import dev.msfjarvis.spliit.android.diagnostics.DebugLogExporter
import dev.msfjarvis.spliit.android.diagnostics.shareDebugLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
  var isExportingDebugLogs by remember { mutableStateOf(false) }
  var debugLogExportError by remember { mutableStateOf(false) }

  SettingsScreen(
    strings = strings,
    versionText = versionText,
    onDone = onDone,
    onOpenExternalLink = onOpenExternalLink,
    onExportDebugLogs = {
      if (!isExportingDebugLogs) {
        isExportingDebugLogs = true
        debugLogExportError = false
        scope.launch {
          try {
            val file = DebugLogExporter(context.applicationContext).export()
            shareDebugLog(context, file)
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (error: Exception) {
            Log.e(DIAGNOSTICS_TAG, "Debug log export failed", error)
            debugLogExportError = true
          } finally {
            isExportingDebugLogs = false
          }
        }
      }
    },
    isExportingDebugLogs = isExportingDebugLogs,
    debugLogExportError = debugLogExportError,
  )
}
