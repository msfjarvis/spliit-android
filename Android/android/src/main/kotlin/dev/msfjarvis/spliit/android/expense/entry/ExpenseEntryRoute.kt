/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.entry

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msfjarvis.spliit.android.R
import dev.msfjarvis.spliit.android.categories.CategoryPickerRoute
import dev.msfjarvis.spliit.android.documents.ui.DocumentAttachmentStrings
import dev.msfjarvis.spliit.android.documents.ui.DocumentAttachments
import dev.msfjarvis.spliit.android.documents.ui.rememberDocumentUploadStateHolder
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptCategory
import dev.msfjarvis.spliit.android.expense.ui.ExpenseFormScreen
import dev.msfjarvis.spliit.android.expense.ui.ExpenseFormStrings
import dev.msfjarvis.spliit.android.expense.ui.canSubmitExpense
import dev.msfjarvis.spliit.android.receipt.ReceiptCapture
import dev.msfjarvis.spliit.android.receipt.ReceiptCaptureStringIds
import dev.msfjarvis.spliit.android.receipt.ReceiptImagePicker
import dev.msfjarvis.spliit.android.receipt.toReceiptCategories

/** Connects the controlled expense form to its state holder and reports the saved record once. */
@Composable
fun ExpenseEntryRoute(
  viewModel: ExpenseEntryViewModel,
  instanceUrl: String,
  strings: ExpenseFormStrings,
  onCancel: () -> Unit,
  onCreated: (CreatedExpenseResult) -> Unit,
) {
  val state = viewModel.state.collectAsStateWithLifecycle().value
  val uploads = rememberDocumentUploadStateHolder(instanceUrl)
  val uploadState = uploads.state.collectAsStateWithLifecycle().value
  var receiptImage by remember { mutableStateOf<Uri?>(null) }
  var receiptScanPending by remember { mutableStateOf(false) }
  var receiptCategories by remember { mutableStateOf(emptyList<ReceiptCategory>()) }
  var imagePurpose by rememberSaveable { mutableStateOf<String?>(null) }
  imagePurpose?.let { purpose ->
    ReceiptImagePicker(
      onDismiss = { imagePurpose = null },
      onImage = { uri ->
        imagePurpose = null
        if (purpose == "attach") {
          if (
            !viewModel.state.value.isSubmitting &&
              viewModel.state.value.created == null &&
              !uploads.state.value.unsupported
          ) {
            uploads.attach(uri.toString())
          }
        } else {
          receiptImage = uri
          receiptScanPending = true
        }
      },
    )
  }
  val created = state.created
  LaunchedEffect(created, state.defaultSplitSaveError) {
    if (created != null && !state.defaultSplitSaveError) {
      onCreated(created)
      viewModel.consumeCreated()
    }
  }
  if (created != null && state.defaultSplitSaveError) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.expense_save)) },
      text = { Text(stringResource(R.string.split_save_error)) },
      confirmButton = {
        TextButton(
          onClick = {
            onCreated(created)
            viewModel.consumeCreated()
          }
        ) {
          Text(stringResource(R.string.common_ok))
        }
      },
    )
  }
  ExpenseFormScreen(
    draft = state.draft,
    expenseDate = state.expenseDate,
    expenseId = state.expenseId,
    isReimbursement = state.isReimbursement,
    strings = strings,
    saveAsDefault = state.saveAsDefault,
    showSaveAsDefault = true,
    onSaveAsDefaultChange = viewModel::updateSaveAsDefault,
    onDraftChange = viewModel::updateDraft,
    onExpenseDateChange = viewModel::updateDate,
    onReimbursementChange = viewModel::updateReimbursement,
    onSubmit = {
      val latest = uploads.state.value
      if (canSubmitExpense(latest.isUploading, receiptScanPending)) {
        viewModel.submit(latest.documents)
      }
    },
    onCancel = onCancel,
    isSubmitting = state.isSubmitting || uploadState.isUploading || receiptScanPending,
    hasSaveError = state.errorMessage != null,
    onAttachPhoto = {
      if (
        !viewModel.state.value.isSubmitting &&
          !uploads.state.value.isUploading &&
          viewModel.state.value.created == null &&
          !uploads.state.value.unsupported
      ) {
        imagePurpose = "attach"
      }
    },
    canAttachPhoto = !uploadState.unsupported,
    onReadReceiptPhoto = {
      receiptImage = null
      imagePurpose = "scan"
    },
    additionalContent = {
      CategoryPickerRoute(
        instanceUrl = instanceUrl,
        selected = state.categoryId,
        onSelected = viewModel::updateCategory,
        onCategoriesLoaded = {
          receiptCategories = it.toReceiptCategories()
          viewModel.updateCategories(it)
        },
      )
      OutlinedTextField(
        value = state.notes,
        onValueChange = viewModel::updateNotes,
        label = { Text(stringResource(R.string.expense_notes)) },
        modifier = Modifier.fillMaxWidth(),
      )
    },
    receiptContent = {
      DocumentAttachments(
        holder = uploads,
        enabled = !state.isSubmitting,
        canModify = {
          !viewModel.state.value.isSubmitting && viewModel.state.value.created == null
        },
        strings =
          DocumentAttachmentStrings(
            uploading = stringResource(R.string.document_uploading),
            unsupported = stringResource(R.string.document_unsupported),
            failed = stringResource(R.string.document_failed),
            remove = stringResource(R.string.document_remove),
            openImage = stringResource(R.string.document_open_image),
            closeImage = stringResource(R.string.document_close_image),
          ),
      )
      ReceiptCapture(
        imageUri = receiptImage,
        categories = receiptCategories,
        strings =
          ReceiptCaptureStringIds(
            chooseImage = R.string.receipt_choose,
            scanning = R.string.receipt_scanning,
            scanFailed = R.string.receipt_failure,
            noDetailsFound = R.string.receipt_empty,
            titleLabel = R.string.receipt_title,
            totalLabel = R.string.receipt_total,
            dateLabel = R.string.receipt_date,
            notAttached = R.string.receipt_not_attached,
          ),
        onScan = viewModel::applyReceipt,
        onScanningChanged = { receiptScanPending = it },
      )
    },
  )
}
