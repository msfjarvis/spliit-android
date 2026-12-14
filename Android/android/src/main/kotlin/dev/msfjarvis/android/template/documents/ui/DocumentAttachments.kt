/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.documents.ui

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.msfjarvis.android.template.documents.DocumentUploadException
import dev.msfjarvis.android.template.documents.DocumentUploader
import dev.msfjarvis.android.template.expense.transport.ExpenseDocument
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Caller-provided localized copy for the attachment section. */
data class DocumentAttachmentStrings(
  val addPhoto: String,
  val uploading: String,
  val unsupported: String,
  val failed: String,
  val remove: String,
)

/** A JPEG prepared for upload, with dimensions measured after orientation is applied. */
data class PreparedDocumentImage(val bytes: ByteArray, val width: Int, val height: Int) {
  init {
    require(bytes.isNotEmpty())
    require(width > 0 && height > 0)
    require(bytes.size <= DocumentImagePreparer.MAXIMUM_BYTES)
  }
}

/** Turns a picked image into an orientation-correct, metadata-free JPEG. */
fun interface DocumentImagePreparation {
  suspend fun prepare(contentUri: String): PreparedDocumentImage?
}

/**
 * State owned for the lifetime of one expense editor. Uploads complete before documents enter it.
 */
data class DocumentAttachmentState(
  val isUploading: Boolean = false,
  val documents: List<ExpenseDocument> = emptyList(),
  val unsupported: Boolean = false,
  val error: String? = null,
)

/** Coordinates image preparation and the existing bucket uploader away from the UI thread. */
class DocumentUploadStateHolder
internal constructor(
  private val prepareImage: suspend (String) -> PreparedDocumentImage?,
  private val uploadImage: suspend (ByteArray) -> String,
  private val scope: CoroutineScope,
  private val newId: () -> String = DocumentDocumentId::generate,
  initialDocuments: List<ExpenseDocument> = emptyList(),
) {
  private val mutableState = MutableStateFlow(DocumentAttachmentState(documents = initialDocuments))
  val state = mutableState.asStateFlow()
  private var activeUploads = 0

  fun attach(contentUri: String) {
    mutableState.update { it.copy(error = null) }
    activeUploads += 1
    mutableState.update { it.copy(isUploading = true) }
    scope.launch {
      try {
        val prepared = prepareImage(contentUri)
        if (prepared == null) {
          mutableState.update { it.copy(error = "unreadable") }
          return@launch
        }
        val url = uploadImage(prepared.bytes)
        val document =
          ExpenseDocument(
            id = newId(),
            url = url,
            width = prepared.width,
            height = prepared.height,
          )
        mutableState.update { it.copy(documents = it.documents + document, error = null) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: DocumentUploadException.Unsupported) {
        mutableState.update { it.copy(unsupported = true, error = null) }
      } catch (error: Exception) {
        mutableState.update { it.copy(error = error.message ?: "upload") }
      } finally {
        activeUploads -= 1
        mutableState.update { it.copy(isUploading = activeUploads > 0) }
      }
    }
  }

  fun remove(id: String) {
    mutableState.update { state ->
      state.copy(documents = state.documents.filterNot { it.id == id })
    }
  }
}

/**
 * Attachment section for an expense form. The caller supplies and retains the holder for the form's
 * lifetime, then submits [DocumentAttachmentState.documents] with the expense.
 */
@Composable
fun DocumentAttachments(
  holder: DocumentUploadStateHolder,
  strings: DocumentAttachmentStrings,
  enabled: Boolean = true,
  canModify: () -> Boolean = { true },
  modifier: Modifier = Modifier,
) {
  val state by holder.state.collectAsStateWithLifecycle()
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null && enabled && canModify()) holder.attach(uri.toString())
    }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Button(
      enabled = enabled && !state.unsupported,
      onClick = {
        if (canModify())
          picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
    ) {
      Text(strings.addPhoto, maxLines = 1)
    }
    if (state.isUploading) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator()
        Text(strings.uploading)
      }
    }
    if (state.unsupported) {
      Text(strings.unsupported, color = MaterialTheme.colorScheme.error)
    }
    state.error?.let { Text(strings.failed, color = MaterialTheme.colorScheme.error) }
    state.documents.forEach { document ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("${document.width} × ${document.height}")
          Text(document.url, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
        TextButton(onClick = { if (canModify()) holder.remove(document.id) }, enabled = enabled) {
          Text(strings.remove, maxLines = 1)
        }
      }
    }
  }
}

/** Builds a form-scoped holder using the existing [DocumentUploader]. */
@Composable
fun rememberDocumentUploadStateHolder(
  instanceUrl: String,
  initialDocuments: List<ExpenseDocument> = emptyList(),
): DocumentUploadStateHolder {
  val context = LocalContext.current.applicationContext
  val owner: DocumentUploadViewModel =
    viewModel(key = "documents:$instanceUrl") {
      DocumentUploadViewModel(context, instanceUrl, initialDocuments)
    }
  return owner.holder
}

private class DocumentUploadViewModel(
  context: Context,
  instanceUrl: String,
  initialDocuments: List<ExpenseDocument>,
) : ViewModel() {
  private val preparer = AndroidDocumentImagePreparation(context.applicationContext.contentResolver)
  val holder =
    DocumentUploadStateHolder(
      prepareImage = preparer::prepare,
      uploadImage = { bytes ->
        withContext(Dispatchers.IO) { DocumentUploader(instanceUrl).upload(bytes) }
      },
      scope = viewModelScope,
      initialDocuments = initialDocuments,
    )
}

private class AndroidDocumentImagePreparation(private val resolver: ContentResolver) :
  DocumentImagePreparation {
  override suspend fun prepare(contentUri: String): PreparedDocumentImage? =
    withContext(Dispatchers.IO) {
      runCatching {
        val uri = Uri.parse(contentUri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri) ?: return@withContext null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        val orientation =
          resolver.openInputStream(uri)?.use {
            ExifInterface(it)
              .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
          } ?: ExifInterface.ORIENTATION_NORMAL
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return@withContext null
        val sampleSize =
          Integer.highestOneBit(
            maxOf(
              1,
              (maxSide + DocumentImagePreparer.MAX_SIDE - 1) / DocumentImagePreparer.MAX_SIDE,
            )
          )
        val options = BitmapFactory.Options().apply { inSampleSize = maxOf(1, sampleSize) }
        val decoded =
          resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return@withContext null
        val oriented = decoded.withExifOrientation(orientation)
        if (oriented !== decoded) decoded.recycle()
        var candidate = oriented.scaleWithin(DocumentImagePreparer.MAX_SIDE)
        if (candidate !== oriented) oriented.recycle()
        repeat(3) {
          for (quality in intArrayOf(80, 55, 35)) {
            val output = ByteArrayOutputStream()
            if (!candidate.compress(Bitmap.CompressFormat.JPEG, quality, output))
              return@withContext null
            val bytes = output.toByteArray()
            if (bytes.size <= DocumentImagePreparer.MAXIMUM_BYTES) {
              val prepared = PreparedDocumentImage(bytes, candidate.width, candidate.height)
              candidate.recycle()
              return@withContext prepared
            }
          }
          if (it < 2) {
            val smaller =
              Bitmap.createScaledBitmap(
                candidate,
                maxOf(1, candidate.width / 2),
                maxOf(1, candidate.height / 2),
                true,
              )
            candidate.recycle()
            candidate = smaller
          }
        }
        candidate.recycle()
        null
      }
        .getOrNull()
    }
}

private object DocumentImagePreparer {
  const val MAX_SIDE = 2048
  const val MAXIMUM_BYTES = 5 * 1024 * 1024
}

private fun Bitmap.scaleWithin(maxSide: Int): Bitmap {
  val side = maxOf(width, height)
  if (side <= maxSide) return this
  val factor = maxSide.toFloat() / side
  return Bitmap.createScaledBitmap(
    this,
    maxOf(1, (width * factor).toInt()),
    maxOf(1, (height * factor).toInt()),
    true,
  )
}

private fun Bitmap.withExifOrientation(orientation: Int): Bitmap {
  val matrix = Matrix()
  when (orientation) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
    ExifInterface.ORIENTATION_TRANSPOSE -> {
      matrix.setRotate(90f)
      matrix.postScale(-1f, 1f)
    }
    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
    ExifInterface.ORIENTATION_TRANSVERSE -> {
      matrix.setRotate(-90f)
      matrix.postScale(-1f, 1f)
    }
    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
    else -> return this
  }
  return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

private object DocumentDocumentId {
  private const val ALPHABET = "-_0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
  private val random = SecureRandom()

  fun generate(): String =
    buildString(21) { repeat(21) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
}
