/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.entry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msfjarvis.android.template.expense.ui.ExpenseFormScreen
import dev.msfjarvis.android.template.expense.ui.ExpenseFormStrings

/** Connects the controlled expense form to its state holder and reports the saved record once. */
@Composable
fun ExpenseEntryRoute(
  viewModel: ExpenseEntryViewModel,
  strings: ExpenseFormStrings,
  onCancel: () -> Unit,
  onCreated: (CreatedExpenseResult) -> Unit,
) {
  val state = viewModel.state.collectAsStateWithLifecycle().value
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
    onSubmit = viewModel::submit,
    onCancel = onCancel,
    isSubmitting = state.isSubmitting,
    hasSaveError = state.errorMessage != null,
  )
}
