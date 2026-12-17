/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Resource identifiers supplied by app wiring; this screen declares no shared resources. */
data class SettingsStringIds(
  @param:StringRes val title: Int,
  @param:StringRes val done: Int,
  @param:StringRes val about: Int,
  @param:StringRes val visitWebsite: Int,
  @param:StringRes val viewOnGitHub: Int,
  @param:StringRes val aboutDescription: Int,
  @param:StringRes val feedback: Int,
  @param:StringRes val reportProblem: Int,
  @param:StringRes val feedbackDescription: Int,
  @param:StringRes val diagnostics: Int,
  @param:StringRes val exportDebugLogs: Int,
  @param:StringRes val exportDebugLogsDescription: Int,
  @param:StringRes val saveDebugLogs: Int,
  @param:StringRes val exportingDebugLogs: Int,
  @param:StringRes val exportDebugLogsFailed: Int,
  @param:StringRes val version: Int,
)

/**
 * Android-appropriate destinations; deliberately excludes a Play Store listing until one exists.
 */
enum class SettingsLink(val url: String) {
  WEBSITE("https://spliit.app/?ref=android-app"),
  GITHUB("https://github.com/spliit-app"),
  FEEDBACK("https://github.com/spliit-app/spliit-ios/issues"),
}

/**
 * Stateless settings/about screen. The caller provides localized resource IDs, the version string,
 * navigation, and external-link handling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  strings: SettingsStringIds,
  versionText: String,
  onDone: () -> Unit,
  onOpenExternalLink: (String) -> Unit,
  onExportDebugLogs: () -> Unit,
  onSaveDebugLogs: () -> Unit,
  isExportingDebugLogs: Boolean = false,
  isSavingDebugLogs: Boolean = false,
  debugLogExportError: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(strings.title)) },
        actions = {
          IconButton(onClick = onDone) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(strings.done))
          }
        },
      )
    },
  ) { contentPadding ->
    LazyColumn(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
      item(key = "about-heading") { SectionHeading(stringResource(strings.about)) }
      item(key = "website") {
        SettingsRow(stringResource(strings.visitWebsite)) {
          onOpenExternalLink(SettingsLink.WEBSITE.url)
        }
      }
      item(key = "github") {
        SettingsRow(stringResource(strings.viewOnGitHub)) {
          onOpenExternalLink(SettingsLink.GITHUB.url)
        }
      }
      item(key = "about-description") {
        SectionDescription(stringResource(strings.aboutDescription))
      }
      item(key = "about-divider") { HorizontalDivider() }
      item(key = "feedback-heading") { SectionHeading(stringResource(strings.feedback)) }
      item(key = "report-problem") {
        SettingsRow(stringResource(strings.reportProblem)) {
          onOpenExternalLink(SettingsLink.FEEDBACK.url)
        }
      }
      item(key = "feedback-description") {
        SectionDescription(stringResource(strings.feedbackDescription))
      }
      item(key = "feedback-divider") { HorizontalDivider() }
      item(key = "diagnostics-heading") { SectionHeading(stringResource(strings.diagnostics)) }
      val exportingLogs = isExportingDebugLogs || isSavingDebugLogs
      item(key = "export-debug-logs") {
        SettingsRow(
          label =
            stringResource(
              if (isExportingDebugLogs) strings.exportingDebugLogs else strings.exportDebugLogs
            ),
          description = stringResource(strings.exportDebugLogsDescription),
          enabled = !exportingLogs,
          onClick = onExportDebugLogs,
        )
      }
      item(key = "save-debug-logs") {
        SettingsRow(
          label =
            stringResource(
              if (isSavingDebugLogs) strings.exportingDebugLogs else strings.saveDebugLogs
            ),
          enabled = !exportingLogs,
          onClick = onSaveDebugLogs,
        )
      }
      if (debugLogExportError) {
        item(key = "debug-logs-error") {
          SettingsErrorText(stringResource(strings.exportDebugLogsFailed))
        }
      }
      item(key = "diagnostics-divider") { HorizontalDivider() }
      item(key = "version") {
        androidx.compose.foundation.layout.Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
          Text(
            text = stringResource(strings.version),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(versionText, style = MaterialTheme.typography.bodyLarge)
        }
      }
    }
  }
}

@Composable
private fun SectionHeading(text: String) {
  Text(
    text = text,
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
private fun SectionDescription(text: String) {
  Text(
    text = text,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun SettingsRow(
  label: String,
  description: String? = null,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color =
        if (enabled) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (description != null) {
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SettingsErrorText(text: String) {
  Text(
    text = text,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.error,
  )
}
