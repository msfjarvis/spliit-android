/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msfjarvis.android.template.detail.GroupParticipant
import dev.msfjarvis.android.template.expense.transport.ExpenseDetails

/** Lifecycle-aware wiring between the expense state holder and its state-driven screen. */
@Composable
fun ExpenseDetailRoute(
  viewModel: ExpenseDetailViewModel,
  participants: List<GroupParticipant>,
  currency: String,
  currencyCode: String?,
  strings: ExpenseDetailStrings,
  onBack: () -> Unit,
  onDeleted: () -> Unit,
  onEdit: (ExpenseDetails) -> Unit,
) {
  val state = viewModel.state.collectAsStateWithLifecycle().value
  LaunchedEffect(state.deleted) {
    if (state.deleted) {
      onDeleted()
      viewModel.consumeDeleted()
    }
  }
  ExpenseDetailScreen(
    state = state,
    participants = participants,
    currency = currency,
    currencyCode = currencyCode,
    strings = strings,
    onBack = onBack,
    onRetry = viewModel::refresh,
    onRequestDelete = viewModel::requestDelete,
    onConfirmDelete = viewModel::confirmDelete,
    onCancelDelete = viewModel::cancelDelete,
    onEdit = { state.expense?.let(onEdit) },
  )
}
