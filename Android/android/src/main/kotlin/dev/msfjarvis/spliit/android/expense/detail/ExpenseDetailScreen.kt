/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryName
import dev.msfjarvis.spliit.android.detail.GroupParticipant
import dev.msfjarvis.spliit.android.detail.formatAmount
import dev.msfjarvis.spliit.android.documents.ui.DocumentImageViewer
import dev.msfjarvis.spliit.android.expense.date.ExpenseDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** User-facing copy is supplied by the caller so it can be resolved from Android resources. */
data class ExpenseDetailStrings(
  val title: String,
  val loading: String,
  val retry: String,
  val amount: String,
  val date: String,
  val category: String,
  val paidBy: String,
  val paidFor: String,
  val notes: String,
  val reimbursement: String,
  val splitMode: String,
  val documents: String,
  val edit: String,
  val back: String,
  val delete: String,
  val deleting: String,
  val deleteTitle: String,
  val deleteMessage: String,
  val cancel: String,
  val confirmDelete: String,
  val error: String,
  val document: (Int, Int) -> String,
  val openImage: String,
  val closeImage: String,
  val participant: (String) -> String,
  val categoryValue: (String) -> String,
  val splitModeValue: (String) -> String,
)

/** Renders the current expense state and emits user intents; it owns no network operations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
  state: ExpenseDetailUiState,
  participants: List<GroupParticipant>,
  currency: String,
  currencyCode: String?,
  strings: ExpenseDetailStrings,
  onBack: () -> Unit,
  onRetry: () -> Unit,
  onRequestDelete: () -> Unit,
  onConfirmDelete: () -> Unit,
  onCancelDelete: () -> Unit,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = {
          Text(
            state.expense?.title ?: strings.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
          }
        },
        actions = {
          IconButton(onClick = onEdit, enabled = state.expense != null && !state.isDeleting) {
            Icon(Icons.Filled.Edit, contentDescription = strings.edit)
          }
          IconButton(
            onClick = onRequestDelete,
            enabled = state.expense != null && !state.isDeleting,
          ) {
            if (state.isDeleting) {
              CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Filled.Delete, contentDescription = strings.delete)
            }
          }
        },
      )
    },
  ) { padding ->
    when {
      state.isLoading && state.expense == null -> {
        Column(
          Modifier.fillMaxSize().padding(padding),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          CircularProgressIndicator()
          Spacer(Modifier.height(12.dp))
          Text(strings.loading)
        }
      }
      state.expense == null -> {
        Column(
          Modifier.fillMaxSize().padding(padding).padding(24.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(strings.error, color = MaterialTheme.colorScheme.error)
          Spacer(Modifier.height(12.dp))
          OutlinedButton(onClick = onRetry) { Text(strings.retry) }
        }
      }
      else -> {
        val expense = state.expense
        val participantNames = participants.associate { it.id to it.name }
        Column(
          Modifier.fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(expense.title, style = MaterialTheme.typography.headlineSmall)
          DetailRow(
            strings.amount,
            formatAmount(expense.amount, currency, currencyCode),
          )
          HorizontalDivider()
          DetailRow(strings.date, displayDate(expense.expenseDate))
          val category = expense.category
          DetailRow(
            strings.category,
            strings.categoryValue(
              if (category == null) ""
              else
                ExpenseCategoryName.name(
                  LocalContext.current.resources,
                  category.grouping,
                  category.name,
                )
            ),
          )
          DetailRow(strings.paidBy, expense.paidBy.name)
          if (expense.isReimbursement) {
            Text(strings.reimbursement, color = MaterialTheme.colorScheme.primary)
          }
          DetailRow(strings.splitMode, strings.splitModeValue(expense.splitMode.name))
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(strings.paidFor, style = MaterialTheme.typography.titleMedium)
            expense.paidFor.forEach { share ->
              Text(
                strings.participant(participantNames[share.participantId] ?: share.participantId)
              )
            }
          }
          expense.notes?.takeIf(String::isNotBlank)?.let { notes ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(strings.notes, style = MaterialTheme.typography.titleMedium)
              Text(notes, style = MaterialTheme.typography.bodyMedium)
            }
          }
          if (expense.documents.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(strings.documents, style = MaterialTheme.typography.titleMedium)
              expense.documents.forEachIndexed { index, document ->
                Text(
                  strings.document(index + 1, expense.documents.size),
                  style = MaterialTheme.typography.bodyMedium,
                )
                DocumentImageViewer(
                  url = document.url,
                  openDescription = strings.openImage,
                  closeDescription = strings.closeImage,
                )
              }
            }
          }
          if (state.isDeleting) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
              CircularProgressIndicator()
            }
          }
          state.errorMessage?.let {
            Text(strings.error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onRetry) { Text(strings.retry) }
          }
        }
      }
    }
  }

  if (state.showDeleteConfirmation) {
    AlertDialog(
      onDismissRequest = onCancelDelete,
      title = { Text(strings.deleteTitle) },
      text = { Text(strings.deleteMessage) },
      confirmButton = {
        Button(onClick = onConfirmDelete, enabled = !state.isDeleting) {
          Text(strings.confirmDelete)
        }
      },
      dismissButton = { TextButton(onClick = onCancelDelete) { Text(strings.cancel) } },
    )
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Text(
      value,
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

private fun displayDate(value: String): String = runCatching {
  val date = ExpenseDate.fromWire(value)
  date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))
}
  .getOrDefault(value)
