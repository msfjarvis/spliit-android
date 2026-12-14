/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.documents.ui

import dev.msfjarvis.android.template.documents.DocumentUploadException
import dev.msfjarvis.android.template.expense.transport.ExpenseDocument
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DocumentUploadStateHolderTest {
  @Test
  fun editingStartsWithExistingDocumentsAndRemovesOnlyTheSelectedOne() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val first = ExpenseDocument("one", "https://example.com/1", 100, 200)
      val second = ExpenseDocument("two", "https://example.com/2", 300, 400)
      val holder =
        DocumentUploadStateHolder(
          prepareImage = { null },
          uploadImage = { error("not called") },
          scope = scope,
          initialDocuments = listOf(first, second),
        )
      holder.remove("one")
      assertEquals(listOf(second), holder.state.value.documents)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun successfulUploadAddsServerUrlAndPreparedDimensions() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val holder =
        DocumentUploadStateHolder(
          prepareImage = { PreparedDocumentImage(byteArrayOf(1, 2), 1200, 800) },
          uploadImage = { "https://bucket.example/document.jpg" },
          scope = scope,
          newId = { "document-id" },
        )

      holder.attach("content://photo")

      assertFalse(holder.state.value.isUploading)
      assertEquals(
        listOf(
          ExpenseDocument(
            id = "document-id",
            url = "https://bucket.example/document.jpg",
            width = 1200,
            height = 800,
          )
        ),
        holder.state.value.documents,
      )
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun unsupportedStorageIsAnOptionalStateNotAnUploadFailure() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val holder =
        DocumentUploadStateHolder(
          prepareImage = { PreparedDocumentImage(byteArrayOf(1), 10, 20) },
          uploadImage = { throw DocumentUploadException.Unsupported },
          scope = scope,
        )

      holder.attach("content://photo")

      assertTrue(holder.state.value.unsupported)
      assertFalse(holder.state.value.isUploading)
      assertTrue(holder.state.value.documents.isEmpty())
      assertEquals(null, holder.state.value.error)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun preparationAndUploadFailuresDoNotCreateDocuments() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val unreadable =
        DocumentUploadStateHolder(
          prepareImage = { null },
          uploadImage = { error("must not upload an unreadable image") },
          scope = scope,
        )
      unreadable.attach("content://bad-photo")
      assertEquals("unreadable", unreadable.state.value.error)
      assertTrue(unreadable.state.value.documents.isEmpty())

      val failedUpload =
        DocumentUploadStateHolder(
          prepareImage = { PreparedDocumentImage(byteArrayOf(1), 10, 20) },
          uploadImage = { error("offline") },
          scope = scope,
        )
      failedUpload.attach("content://photo")
      assertEquals("offline", failedUpload.state.value.error)
      assertTrue(failedUpload.state.value.documents.isEmpty())
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun uploadingRemainsTrueUntilAllConcurrentUploadsFinish() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val firstUpload = CompletableDeferred<String>()
    var calls = 0
    try {
      val holder =
        DocumentUploadStateHolder(
          prepareImage = { PreparedDocumentImage(byteArrayOf(1), 10, 20) },
          uploadImage = {
            calls += 1
            if (calls == 1) firstUpload.await() else "https://bucket.example/second.jpg"
          },
          scope = scope,
          newId = { "id-$calls" },
        )

      holder.attach("content://first")
      holder.attach("content://second")
      assertTrue(holder.state.value.isUploading)
      firstUpload.complete("https://bucket.example/first.jpg")

      assertFalse(holder.state.value.isUploading)
      assertEquals(2, holder.state.value.documents.size)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun removingDocumentOnlyForgetsItsExpenseReference() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val holder =
        DocumentUploadStateHolder(
          prepareImage = { PreparedDocumentImage(byteArrayOf(1), 10, 20) },
          uploadImage = { "https://bucket.example/document.jpg" },
          scope = scope,
          newId = { "document-id" },
        )
      holder.attach("content://photo")

      holder.remove("document-id")

      assertTrue(holder.state.value.documents.isEmpty())
    } finally {
      scope.cancel()
    }
  }
}
