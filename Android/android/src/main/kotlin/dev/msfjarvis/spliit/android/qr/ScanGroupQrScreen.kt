/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CAMERA_INITIALIZATION_TIMEOUT_MILLIS = 6_000L
private const val TAG = "SpliitQr"

/** Resource IDs and localized dynamic copy supplied by the integrating navigation host. */
data class ScanGroupQrStrings(
  val title: Int,
  val cancel: Int,
  val scan: Int,
  val permissionDenied: Int,
  val permissionRationale: Int,
  val openSettings: Int,
  val cameraUnavailable: Int,
  val pointCamera: Int,
  val adding: Int,
  val invalidCode: Int,
  val notFound: (String) -> String,
  val lookupFailed: Int,
)

/**
 * Resolves a validated group ID on the QR code's instance and returns its display name, if found.
 */
data class ScannedGroup(val instanceUrl: String, val groupId: String, val name: String)

/** Camera scanner and lookup flow; persistence and navigation remain owned by the caller. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanGroupQrScreen(
  strings: ScanGroupQrStrings,
  resolveGroup: suspend (GroupQrPayload) -> String?,
  onAdded: (ScannedGroup) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var cameraGranted by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      Log.i(TAG, "camera permission granted=$it")
      cameraGranted = it
    }
  var requestAttempted by remember { mutableStateOf(false) }
  var cameraUnavailable by remember { mutableStateOf(false) }
  var activePayload by remember { mutableStateOf<String?>(null) }
  var refusedPayload by remember { mutableStateOf<String?>(null) }
  var message by remember { mutableStateOf<Int?>(null) }
  var notFoundMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    Log.i(TAG, "qr screen opened cameraGranted=$cameraGranted")
    if (!cameraGranted) {
      requestAttempted = true
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }
  LaunchedEffect(cameraGranted) {
    Log.i(TAG, "camera availability changed granted=$cameraGranted")
    if (cameraGranted) cameraUnavailable = false
  }
  LaunchedEffect(activePayload) {
    val raw = activePayload ?: return@LaunchedEffect
    Log.i(TAG, "group payload received chars=${raw.length}")
    val parsed = parseGroupQrPayload(raw)
    if (parsed == null) {
      Log.i(TAG, "group payload rejected reason=invalid_payload")
      refusedPayload = raw
      message = strings.invalidCode
      activePayload = null
      return@LaunchedEffect
    }
    Log.i(TAG, "group payload parsed instance=${parsed.instanceUrl} groupId=${parsed.groupId}")
    message = strings.adding
    try {
      val name = resolveGroup(parsed)
      if (name == null) {
        Log.i(TAG, "group lookup not_found instance=${parsed.instanceUrl}")
        refusedPayload = raw
        notFoundMessage = strings.notFound(parsed.instanceUrl)
      } else {
        Log.i(TAG, "group lookup found instance=${parsed.instanceUrl}")
        onAdded(ScannedGroup(parsed.instanceUrl, parsed.groupId, name))
      }
    } catch (cancelled: CancellationException) {
      Log.i(TAG, "group lookup cancelled")
      throw cancelled
    } catch (error: Exception) {
      Log.e(TAG, "group lookup failed instance=${parsed.instanceUrl}", error)
      // The code is valid; keep it eligible for retry when the user presents it again.
      refusedPayload = null
      message = strings.lookupFailed
    } finally {
      activePayload = null
    }
  }

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(strings.title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(strings.cancel))
          }
        },
      )
    },
  ) { insets ->
    Box(Modifier.fillMaxSize().padding(insets)) {
      if (cameraGranted && !cameraUnavailable) {
        GroupQrCamera(
          scanning = activePayload == null,
          refusedPayload = refusedPayload,
          onCameraUnavailable = { cameraUnavailable = true },
          onCode = { payload ->
            if (activePayload == null && payload != refusedPayload) {
              message = null
              notFoundMessage = null
              activePayload = payload
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
      }
      Column(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        when {
          cameraUnavailable ->
            Text(stringResource(strings.cameraUnavailable), color = MaterialTheme.colorScheme.error)
          !cameraGranted -> {
            Text(
              stringResource(
                if (requestAttempted) strings.permissionDenied else strings.permissionRationale
              ),
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (requestAttempted && !cameraGranted) {
              Button(
                onClick = {
                  context.startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                      data = Uri.fromParts("package", context.packageName, null)
                    }
                  )
                }
              ) {
                Text(stringResource(strings.openSettings))
              }
            }
          }
          activePayload != null -> {
            CircularProgressIndicator()
            Text(stringResource(strings.adding))
          }
          notFoundMessage != null ->
            Text(notFoundMessage!!, color = MaterialTheme.colorScheme.error)
          message != null ->
            Text(stringResource(message!!), color = MaterialTheme.colorScheme.error)
          else -> Text(stringResource(strings.pointCamera))
        }
      }
    }
  }
}

@Composable
private fun GroupQrCamera(
  scanning: Boolean,
  refusedPayload: String?,
  onCameraUnavailable: () -> Unit,
  onCode: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val scanner = remember {
    Log.i(TAG, "barcode scanner created")
    BarcodeScanning.getClient()
  }
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  val acceptedThisFrame = remember { AtomicBoolean(false) }
  val loggedNonQr = remember { AtomicBoolean(false) }
  val currentScanning by rememberUpdatedState(scanning)
  val currentRefusedPayload by rememberUpdatedState(refusedPayload)
  val currentOnCode by rememberUpdatedState(onCode)
  val currentOnCameraUnavailable by rememberUpdatedState(onCameraUnavailable)
  val previewView = remember {
    PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
  }

  val cameraScope = rememberCoroutineScope()
  DisposableEffect(lifecycleOwner, scanner, analysisExecutor) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    var provider: ProcessCameraProvider? = null
    val bound = AtomicBoolean(false)
    // CameraX retries a failing provider initialization internally and never reports it, so an
    // emulator or a phone with no usable camera would sit on the viewfinder forever.
    val fallback = cameraScope.launch {
      delay(CAMERA_INITIALIZATION_TIMEOUT_MILLIS)
      if (!bound.get()) {
        Log.w(
          TAG,
          "camera initialization timed out after ${CAMERA_INITIALIZATION_TIMEOUT_MILLIS}ms",
        )
        currentOnCameraUnavailable()
      }
    }
    val listener = Runnable {
      try {
        provider = providerFuture.get()
        bound.set(true)
        fallback.cancel()
        val preview =
          Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis =
          ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(analysisExecutor) { proxy ->
          val mediaImage = proxy.image
          if (mediaImage == null || !currentScanning || acceptedThisFrame.get()) {
            proxy.close()
          } else {
            val image = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
            scanner
              .process(image)
              .addOnSuccessListener { barcodes ->
                val value = barcodes.firstNotNullOfOrNull { barcode ->
                  if (barcode.format == Barcode.FORMAT_QR_CODE) barcode.rawValue else null
                }
                if (value != null) {
                  val accepted =
                    value != currentRefusedPayload && acceptedThisFrame.compareAndSet(false, true)
                  Log.i(
                    TAG,
                    "barcode detected format=QR chars=${value.length} accepted=$accepted",
                  )
                  if (accepted) currentOnCode(value)
                } else if (barcodes.isNotEmpty() && loggedNonQr.compareAndSet(false, true)) {
                  Log.i(
                    TAG,
                    "barcode detected without QR format=${barcodes.first().format} count=${barcodes.size}",
                  )
                }
              }
              .addOnFailureListener { error ->
                Log.e(TAG, "barcode scan failed", error)
              }
              .addOnCompleteListener { proxy.close() }
          }
        }
        provider?.unbindAll()
        provider?.bindToLifecycle(
          lifecycleOwner,
          CameraSelector.DEFAULT_BACK_CAMERA,
          preview,
          analysis,
        )
      } catch (error: Exception) {
        Log.e(TAG, "camera initialization failed", error)
        fallback.cancel()
        currentOnCameraUnavailable()
      }
    }
    providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
    onDispose {
      fallback.cancel()
      provider?.unbindAll()
      scanner.close()
      analysisExecutor.shutdown()
    }
  }

  LaunchedEffect(scanning, refusedPayload) {
    if (scanning) acceptedThisFrame.set(false)
  }
  AndroidView(factory = { previewView }, modifier = modifier)
}
