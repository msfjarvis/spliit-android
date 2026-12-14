/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryName
import dev.msfjarvis.spliit.android.expense.date.ExpenseDate
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

data class GroupDetailUiState(
  val group: GroupDetail? = null,
  val participantsWithExpenses: List<String> = emptyList(),
  val expenses: List<ExpenseListItem> = emptyList(),
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val hasMore: Boolean = false,
  val errorMessage: String? = null,
)

/** Caller-provided copy keeps this screen independent of the app's shared string resources. */
data class GroupDetailStrings(
  val title: String = "Group details",
  val participants: String = "Participants",
  val expenses: String = "Expenses",
  val noExpenses: String = "No expenses yet",
  val loading: String = "Load more",
  val addExpense: String = "Add expense",
  val refresh: String = "Refresh",
  val reimbursed: String = "Reimbursement",
  val paidBy: (String) -> String = { "Paid by $it" },
  val expenseDate: (String) -> String = { it },
  val documents: (Int) -> String = { count -> "$count documents" },
  val balances: String = "Balances",
  val totals: String = "Totals",
  val activity: String = "Activity",
  val identity: String = "Who are you?",
  val editGroup: String = "Edit group",
  val share: String = "Share",
  val search: String = "Search",
  val back: String = "Back",
)

/**
 * Stateless group-detail and expense-list UI. Navigation and all data operations belong to caller.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
  state: GroupDetailUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onExpenseClick: ((ExpenseListItem) -> Unit)? = null,
  onAddExpense: (() -> Unit)? = null,
  onBalances: (() -> Unit)? = null,
  onTotals: (() -> Unit)? = null,
  onActivity: (() -> Unit)? = null,
  onIdentity: (() -> Unit)? = null,
  onEditGroup: (() -> Unit)? = null,
  onShare: (() -> Unit)? = null,
  onSearch: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  strings: GroupDetailStrings = GroupDetailStrings(),
  showTopBar: Boolean = true,
  showNavigation: Boolean = true,
) {
  Scaffold(
    modifier = modifier,
    contentWindowInsets =
      if (showTopBar) androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
      else androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    topBar = {
      if (showTopBar) {
        TopAppBar(
          title = {
            Text(state.group?.name ?: strings.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
          },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
            }
          },
          actions = {
            if (onSearch != null)
              IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = strings.search)
              }
            if (onShare != null)
              IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = strings.share)
              }
          },
        )
      }
    },
    floatingActionButton = {
      if (state.group != null && onAddExpense != null)
        FloatingActionButton(onClick = onAddExpense) {
          Icon(Icons.Filled.Add, contentDescription = strings.addExpense)
        }
    },
  ) { padding ->
    when {
      state.isLoading && state.group == null -> {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      state.group == null && state.errorMessage != null -> {
        Box(
          Modifier.fillMaxSize().padding(24.dp).padding(padding),
          contentAlignment = Alignment.Center,
        ) {
          Text(state.errorMessage, color = MaterialTheme.colorScheme.error)
        }
      }
      state.group != null -> {
        val group = state.group
        PullToRefreshBox(
          isRefreshing = state.isRefreshing,
          onRefresh = onRefresh,
          modifier = Modifier.fillMaxSize().padding(padding),
        ) {
          LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (state.errorMessage != null)
              item(key = "detail-error") {
                Text(
                  state.errorMessage,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
              }
            if (showNavigation)
              item(key = "group-navigation") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                  if (onBalances != null)
                    androidx.compose.material3.TextButton(onClick = onBalances) {
                      Text(strings.balances)
                    }
                  if (onTotals != null)
                    androidx.compose.material3.TextButton(onClick = onTotals) {
                      Text(strings.totals)
                    }
                  if (onActivity != null)
                    androidx.compose.material3.TextButton(onClick = onActivity) {
                      Text(strings.activity)
                    }
                }
              }
            item(key = "group-information") {
              Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (onIdentity != null)
                    IconButton(onClick = onIdentity) {
                      Icon(Icons.Filled.Person, contentDescription = strings.identity)
                    }
                  if (onEditGroup != null)
                    IconButton(onClick = onEditGroup) {
                      Icon(Icons.Filled.Edit, contentDescription = strings.editGroup)
                    }
                }
                group.information?.takeIf(String::isNotBlank)?.let {
                  Text(it, style = MaterialTheme.typography.bodyMedium)
                  Spacer(Modifier.size(12.dp))
                }
                Text(strings.participants, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(4.dp))
                Text(
                  group.participants.joinToString(" · ") { it.name },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              HorizontalDivider()
            }
            item(key = "expenses-heading") {
              Text(
                strings.expenses,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
              )
            }
            if (state.expenses.isEmpty() && !state.isLoading) {
              item(key = "expenses-empty") {
                Text(
                  strings.noExpenses,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                )
              }
            }
            items(state.expenses, key = { it.id }) { expense ->
              ExpenseRow(
                expense = expense,
                currency = group.currency,
                currencyCode = group.currencyCode,
                onClick = onExpenseClick?.let { callback -> { callback(expense) } },
                strings = strings,
              )
            }
            if (state.isLoading && state.expenses.isNotEmpty()) {
              item(key = "expenses-loading") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator()
                }
              }
            }
            if (state.hasMore) {
              item(key = "expenses-more") {
                Text(
                  strings.loading,
                  modifier = Modifier.fillMaxWidth().clickable(onClick = onLoadMore).padding(16.dp),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExpenseRow(
  expense: ExpenseListItem,
  currency: String,
  currencyCode: String?,
  onClick: (() -> Unit)?,
  strings: GroupDetailStrings,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
        .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
      Text(
        expense.title,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        listOfNotNull(
            strings.expenseDate(displayDate(expense.expenseDate)),
            strings.paidBy(expense.paidBy.name),
            expense.category?.let {
              ExpenseCategoryName.name(LocalContext.current.resources, it.grouping, it.name)
            },
            if (expense.isReimbursement) strings.reimbursed else null,
          )
          .joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (expense.documentCount > 0) {
        Text(strings.documents(expense.documentCount), style = MaterialTheme.typography.labelSmall)
      }
    }
    Text(
      formatAmount(expense.amount, currency, currencyCode),
      style = MaterialTheme.typography.titleMedium,
    )
  }
  HorizontalDivider()
}

internal fun displayDate(value: String): String = runCatching {
  val date = ExpenseDate.fromWire(value)
  date.format(
    DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
      .withLocale(Locale.getDefault())
  )
}
  .getOrDefault(value)

internal fun formatAmount(amount: Long, symbol: String, currencyCode: String?): String {
  val currency = currencyCode?.let { runCatching { Currency.getInstance(it) }.getOrNull() }
  val digits = currency?.defaultFractionDigits?.takeIf { it >= 0 } ?: 2
  val number = BigDecimal.valueOf(amount).movePointLeft(digits)
  if (currency == null) return "$symbol${NumberFormat.getNumberInstance().format(number)}"
  return NumberFormat.getCurrencyInstance().apply { this.currency = currency }.format(number)
}
