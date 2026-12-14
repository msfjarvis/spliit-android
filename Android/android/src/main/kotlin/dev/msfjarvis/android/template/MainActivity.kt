/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.msfjarvis.android.template.ui.GroupsListScreen

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val model: GroupsViewModel = viewModel()
      val state = model.state.collectAsStateWithLifecycle()
      val colors =
        if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF10B981))
        else lightColorScheme(primary = Color(0xFF059669))
      MaterialTheme(colorScheme = colors) {
        GroupsListScreen(
          state = state.value,
          onRefresh = model::refresh,
          onAddGroupUrl = model::addGroup,
        )
      }
    }
  }
}
