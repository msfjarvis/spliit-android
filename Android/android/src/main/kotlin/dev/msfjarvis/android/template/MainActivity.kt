/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
  private var incomingLink by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    incomingLink =
      if (savedInstanceState != null) savedInstanceState.getString(PENDING_LINK)
      else intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
    enableEdgeToEdge()
    setContent {
      val colors =
        if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF10B981))
        else lightColorScheme(primary = Color(0xFF059669))
      MaterialTheme(colorScheme = colors) {
        SpliitNavigation(incomingLink) { handled ->
          if (incomingLink == handled) incomingLink = null
        }
      }
    }
  }

  override fun onSaveInstanceState(outState: Bundle) {
    outState.putString(PENDING_LINK, incomingLink)
    super.onSaveInstanceState(outState)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    if (intent.action == Intent.ACTION_VIEW) incomingLink = intent.dataString
  }

  private companion object {
    const val PENDING_LINK = "pending-group-link"
  }
}
