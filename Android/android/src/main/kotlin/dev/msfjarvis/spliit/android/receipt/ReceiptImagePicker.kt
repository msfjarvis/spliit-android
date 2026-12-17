/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.receipt

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import dev.msfjarvis.spliit.android.R

/** Selects an existing image or takes a photo for scanning or attachment. */
@Composable
fun ReceiptImagePicker(onDismiss: () -> Unit, onImage: (Uri) -> Unit) {
  val context = LocalContext.current
  var cameraOpen by rememberSaveable { mutableStateOf(false) }
  var error by rememberSaveable { mutableStateOf(false) }
  val permission =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) cameraOpen = true else error = true
    }
  val gallery =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onImage(uri) else onDismiss()
    }
  if (cameraOpen) {
    ReceiptCamera(onDismiss = { cameraOpen = false }, onImage = onImage)
  } else {
    AlertDialog(
      onDismissRequest = onDismiss,
      title = { Text(stringResource(R.string.receipt_image_source)) },
      text = { if (error) Text(stringResource(R.string.receipt_camera_unavailable)) },
      confirmButton = {
        TextButton(
          onClick = {
            if (
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            ) {
              cameraOpen = true
            } else {
              permission.launch(Manifest.permission.CAMERA)
            }
          }
        ) {
          Text(stringResource(R.string.receipt_take_photo))
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            gallery.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          }
        ) {
          Text(stringResource(R.string.receipt_choose))
        }
      },
    )
  }
}
