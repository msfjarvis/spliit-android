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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.msfjarvis.android.template.ui.theme.SpliitTheme

class MainActivity : ComponentActivity() {
  private var incomingLink by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    incomingLink =
      if (savedInstanceState != null) savedInstanceState.getString(PENDING_LINK)
      else intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString
    enableEdgeToEdge()
    setContent {
      SpliitTheme {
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
