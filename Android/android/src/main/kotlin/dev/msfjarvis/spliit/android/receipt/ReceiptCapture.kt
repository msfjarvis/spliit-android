/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.receipt

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dev.msfjarvis.spliit.android.categories.ExpenseCategory
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptCategory
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptScan
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptText
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

private const val TAG = "SpliitReceiptOCR"

internal fun List<ExpenseCategory>.toReceiptCategories(): List<ReceiptCategory> = map {
  ReceiptCategory(it.id, it.grouping, it.name)
}

/** String resources required by [ReceiptCapture]. */
data class ReceiptCaptureStringIds(
  val chooseImage: Int,
  val scanning: Int,
  val scanFailed: Int,
  val noDetailsFound: Int,
  val titleLabel: Int,
  val totalLabel: Int,
  val dateLabel: Int,
  val notAttached: Int,
)

/**
 * Offers the system photo picker and scans a selected image entirely on-device. The returned scan
 * can be used to prefill an expense form; missing fields remain null.
 */
@Composable
fun ReceiptCapture(
  strings: ReceiptCaptureStringIds,
  categories: List<ReceiptCategory> = emptyList(),
  imageUri: Uri?,
  onScan: (ReceiptScan) -> Unit,
  onScanningChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current.applicationContext
  val scanner = remember(context) { MlKitReceiptScanner(context) }
  DisposableEffect(scanner) { onDispose(scanner::close) }

  var isScanning by remember { mutableStateOf(false) }
  var failed by remember { mutableStateOf(false) }
  var scan by remember { mutableStateOf<ReceiptScan?>(null) }

  LaunchedEffect(imageUri, scanner, categories) {
    val uri = imageUri ?: return@LaunchedEffect
    isScanning = true
    onScanningChanged(true)
    failed = false
    scan = null
    try {
      val result = scanner.scan(uri, categories)
      scan = result
      onScan(result)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      failed = true
    } finally {
      isScanning = false
      onScanningChanged(false)
    }
  }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(strings.notAttached), style = MaterialTheme.typography.bodySmall)
    if (isScanning) {
      CircularProgressIndicator()
      Text(stringResource(strings.scanning))
    }
    if (failed) Text(stringResource(strings.scanFailed), color = MaterialTheme.colorScheme.error)
    scan?.let { result ->
      if (result.isEmpty) {
        Text(stringResource(strings.noDetailsFound))
      } else {
        result.title?.let { Text(stringResource(strings.titleLabel, it)) }
        result.total?.let { Text(stringResource(strings.totalLabel, it.toPlainString())) }
        result.date?.let { Text(stringResource(strings.dateLabel, it.toString())) }
      }
    }
  }
}

/** A text line and its image-space bounds, with y increasing downwards as in ML Kit. */
internal data class ReceiptOcrLine(
  val text: String,
  val left: Double,
  val top: Double,
  val bottom: Double,
)

/**
 * Converts ML Kit's top-origin line bounds to the bottom-origin geometry expected by ReceiptText.
 */
internal object ReceiptOcrTranscript {
  fun fromLines(lines: List<ReceiptOcrLine>): String =
    ReceiptText.rows(
      lines.map { line ->
        ReceiptText.Block(
          text = line.text,
          minX = line.left,
          midY = -(line.top + line.bottom) / 2,
          height = line.bottom - line.top,
        )
      }
    )
}

/** ML Kit Latin text recognition adapter. It makes no network requests. */
internal class MlKitReceiptScanner(context: Context) : Closeable {
  private val appContext = context.applicationContext
  private val recognizer: TextRecognizer =
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

  suspend fun scan(uri: Uri, categories: List<ReceiptCategory>): ReceiptScan {
    val started = System.nanoTime()
    Log.i(TAG, "receipt scan start categories=${categories.size}")
    return try {
      val image = InputImage.fromFilePath(appContext, uri)
      Log.i(
        TAG,
        "image loaded width=${image.width} height=${image.height} rotation=${image.rotationDegrees}",
      )
      val recognized = recognizer.process(image).awaitResult()
      val blocks = recognized.textBlocks
      val lines =
        blocks
          .flatMap { block -> block.lines }
          .mapNotNull { line ->
            val bounds = line.boundingBox ?: return@mapNotNull null
            ReceiptOcrLine(
              text = line.text,
              left = bounds.left.toDouble(),
              top = bounds.top.toDouble(),
              bottom = bounds.bottom.toDouble(),
            )
          }
      val transcript =
        if (lines.isEmpty()) recognized.text else ReceiptOcrTranscript.fromLines(lines)
      val scan = ReceiptText.read(transcript, categories)
      Log.i(
        TAG,
        "receipt scan complete elapsedMs=${elapsedMs(started)} blocks=${blocks.size} lines=${lines.size} usedGeometry=${lines.isNotEmpty()} transcriptChars=${transcript.length} hasTitle=${scan.title != null} hasTotal=${scan.total != null} hasDate=${scan.date != null} categoryId=${scan.categoryId}",
      )
      scan
    } catch (cancelled: CancellationException) {
      Log.i(TAG, "receipt scan cancelled elapsedMs=${elapsedMs(started)}")
      throw cancelled
    } catch (error: Exception) {
      Log.e(TAG, "receipt scan failed elapsedMs=${elapsedMs(started)}", error)
      throw error
    }
  }

  override fun close() = recognizer.close()
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
  addOnSuccessListener { result -> if (continuation.isActive) continuation.resume(result) }
  addOnFailureListener { error ->
    if (continuation.isActive) continuation.resumeWithException(error)
  }
  addOnCanceledListener { continuation.cancel() }
}

private fun elapsedMs(started: Long): Long = (System.nanoTime() - started) / 1_000_000
