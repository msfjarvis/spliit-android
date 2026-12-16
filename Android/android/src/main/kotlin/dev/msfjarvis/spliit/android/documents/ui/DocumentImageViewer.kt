/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.documents.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent

/** A cached Coil thumbnail that opens its full-resolution source in a dismissible overlay. */
@Composable
fun DocumentImageViewer(
  url: String,
  openDescription: String,
  closeDescription: String,
  modifier: Modifier = Modifier,
) {
  var isOpen by remember(url) { mutableStateOf(false) }
  SubcomposeAsyncImage(
    model = url,
    contentDescription = openDescription,
    contentScale = ContentScale.Crop,
    modifier =
      modifier.size(width = 112.dp, height = 112.dp).clip(RoundedCornerShape(8.dp)).clickable {
        isOpen = true
      },
    loading = {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    },
    success = { SubcomposeAsyncImageContent() },
    error = { Box(Modifier.fillMaxSize().background(Color.DarkGray)) },
  )
  if (isOpen) {
    Dialog(
      onDismissRequest = { isOpen = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
      ) {
        AsyncImage(
          model = url,
          contentDescription = openDescription,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        IconButton(
          onClick = { isOpen = false },
          modifier = Modifier.align(Alignment.TopEnd).size(56.dp),
        ) {
          Icon(Icons.Filled.Close, contentDescription = closeDescription, tint = Color.White)
        }
      }
    }
  }
}
