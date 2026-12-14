/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.entry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msfjarvis.android.template.R
import dev.msfjarvis.android.template.documents.ui.DocumentAttachmentStrings
import dev.msfjarvis.android.template.documents.ui.DocumentAttachments
import dev.msfjarvis.android.template.documents.ui.rememberDocumentUploadStateHolder
import dev.msfjarvis.android.template.expense.ui.ExpenseFormScreen
import dev.msfjarvis.android.template.expense.ui.ExpenseFormStrings
import dev.msfjarvis.android.template.receipt.ReceiptCapture
import dev.msfjarvis.android.template.receipt.ReceiptCaptureStringIds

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
  val created = state.created
  LaunchedEffect(created) {
    if (created != null) {
      onCreated(created)
      viewModel.consumeCreated()
    }
  }
  ExpenseFormScreen(
    draft = state.draft,
    expenseDate = state.expenseDate,
    isReimbursement = state.isReimbursement,
    strings = strings,
    onDraftChange = viewModel::updateDraft,
    onExpenseDateChange = viewModel::updateDate,
    onReimbursementChange = viewModel::updateReimbursement,
    onSubmit = { if (!uploadState.isUploading) viewModel.submit(uploadState.documents) },
    onCancel = onCancel,
    isSubmitting = state.isSubmitting || uploadState.isUploading,
    hasSaveError = state.errorMessage != null,
    receiptContent = {
      DocumentAttachments(
        holder = uploads,
        strings =
          DocumentAttachmentStrings(
            addPhoto = stringResource(R.string.document_add),
            uploading = stringResource(R.string.document_uploading),
            unsupported = stringResource(R.string.document_unsupported),
            failed = stringResource(R.string.document_failed),
            remove = stringResource(R.string.document_remove),
          ),
      )
      ReceiptCapture(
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
      )
    },
  )
}
