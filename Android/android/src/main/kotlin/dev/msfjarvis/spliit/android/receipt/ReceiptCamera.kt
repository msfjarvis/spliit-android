/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.receipt

import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.msfjarvis.spliit.android.R
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "SpliitReceiptCamera"

@Composable
internal fun ReceiptCamera(onDismiss: () -> Unit, onImage: (Uri) -> Unit) {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current
  val scope = rememberCoroutineScope()
  val currentOnImage by rememberUpdatedState(onImage)
  val previewView = remember { PreviewView(context) }
  val active = remember(lifecycle) { AtomicBoolean(false) }
  var capture by remember { mutableStateOf<ImageCapture?>(null) }
  var streaming by remember { mutableStateOf(false) }
  var unavailable by remember { mutableStateOf(false) }
  var captureFailed by remember { mutableStateOf(false) }
  var saving by remember { mutableStateOf(false) }

  DisposableEffect(lifecycle, previewView) {
    val future = ProcessCameraProvider.getInstance(context)
    val preview =
      Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
    val still =
      ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(
          ResolutionSelector.Builder()
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
        )
        .build()
    var provider: ProcessCameraProvider? = null
    active.set(true)
    val observer =
      Observer<PreviewView.StreamState> { state ->
        streaming = state == PreviewView.StreamState.STREAMING
        if (streaming) unavailable = false
      }
    previewView.previewStreamState.observe(lifecycle, observer)
    val timeout = scope.launch {
      delay(6000)
      if (!streaming) {
        Log.w(TAG, "camera preview timed out after 6000ms")
        unavailable = true
      }
    }
    future.addListener(
      {
        if (active.get()) {
          try {
            provider = future.get()
            provider?.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, still)
            capture = still
          } catch (error: Exception) {
            Log.e(TAG, "camera initialization failed", error)
            unavailable = true
          }
        }
      },
      ContextCompat.getMainExecutor(context),
    )
    onDispose {
      active.set(false)
      timeout.cancel()
      previewView.previewStreamState.removeObserver(observer)
      capture = null
      provider?.unbind(preview, still)
    }
  }

  Dialog(
    onDismissRequest = {
      active.set(false)
      onDismiss()
    },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().weight(1f))
      if (unavailable || captureFailed) {
        Text(
          stringResource(R.string.receipt_camera_unavailable),
          color = MaterialTheme.colorScheme.error,
        )
      }
      if (saving) CircularProgressIndicator()
      Button(
        enabled = capture != null && streaming && !saving && !unavailable,
        onClick = {
          val camera = capture ?: return@Button
          val file =
            try {
              val directory = File(context.cacheDir, "receipt-captures").apply { mkdirs() }
              File.createTempFile("receipt-", ".jpg", directory)
            } catch (error: java.io.IOException) {
              Log.e(TAG, "unable to create receipt photo file", error)
              unavailable = true
              return@Button
            }
          captureFailed = false
          saving = true
          camera.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
          camera.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
              override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                if (active.get()) {
                  saving = false
                  currentOnImage(
                    FileProvider.getUriForFile(context, "${context.packageName}.receipts", file)
                  )
                } else {
                  file.delete()
                }
              }

              override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "receipt photo capture failed", exception)
                file.delete()
                if (active.get()) {
                  saving = false
                  captureFailed = true
                }
              }
            },
          )
        },
      ) {
        Text(stringResource(R.string.receipt_take_photo))
      }
      TextButton(
        onClick = {
          active.set(false)
          onDismiss()
        }
      ) {
        Text(stringResource(R.string.groups_cancel))
      }
    }
  }
}
