/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.detail.ExpenseListItem

/** All copy is supplied by the host so this feature adds no app-level string dependency. */
data class ExpenseSearchStrings(
  val fieldLabel: String,
  val promptTitle: String,
  val promptDescription: String,
  val noResultsTitle: String,
  val noResultsDescription: (String) -> String,
  val loading: String,
  val loadMore: String,
  val retry: String,
  val paidBy: (String) -> String,
  val amount: (ExpenseListItem) -> String,
  val date: (ExpenseListItem) -> String,
  val loadingMore: String,
)

/** Stateless search content. The parent owns query/state and supplies every event callback. */
@Composable
fun ExpenseSearchScreen(
  state: ExpenseSearchUiState,
  onQueryChanged: (String) -> Unit,
  onLoadNextPage: () -> Unit,
  onExpenseClick: (ExpenseListItem) -> Unit,
  modifier: Modifier = Modifier,
  strings: ExpenseSearchStrings,
) {
  val textFieldState = rememberTextFieldState(initialText = state.query)
  val searchBarState = rememberSearchBarState()
  LaunchedEffect(textFieldState) {
    snapshotFlow { textFieldState.text.toString() }.collect(onQueryChanged)
  }
  LaunchedEffect(state.query) {
    if (textFieldState.text.toString() != state.query) {
      textFieldState.edit { replace(0, length, state.query) }
    }
  }

  Column(modifier.fillMaxSize()) {
    SearchBar(
      state = searchBarState,
      inputField = {
        SearchBarDefaults.InputField(
          textFieldState = textFieldState,
          searchBarState = searchBarState,
          onSearch = onQueryChanged,
          modifier = Modifier.fillMaxWidth(),
          placeholder = { Text(strings.fieldLabel) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        )
      },
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )

    when {
      state.query.trim().isEmpty() ->
        SearchMessage(
          title = strings.promptTitle,
          description = strings.promptDescription,
          modifier = Modifier.weight(1f),
        )
      state.errorMessage != null ->
        Column(
          Modifier.weight(1f).fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(state.errorMessage, color = MaterialTheme.colorScheme.error)
          TextButton(onClick = { onQueryChanged(state.query) }) { Text(strings.retry) }
        }
      state.isLoading && state.expenses.isEmpty() ->
        Box(
          Modifier.fillMaxSize().weight(1f),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
          Text(strings.loading, modifier = Modifier.padding(top = 64.dp))
        }
      state.expenses.isEmpty() ->
        SearchMessage(
          title = strings.noResultsTitle,
          description = strings.noResultsDescription(state.filter.orEmpty()),
          modifier = Modifier.weight(1f),
        )
      else ->
        LazyColumn(
          modifier = Modifier.weight(1f),
          contentPadding = PaddingValues(bottom = 16.dp),
        ) {
          items(state.expenses, key = ExpenseListItem::id) { expense ->
            SearchExpenseRow(
              expense = expense,
              onClick = { onExpenseClick(expense) },
              strings = strings,
            )
          }
          if (state.hasMore) {
            item(key = "search-load-more") {
              if (state.isLoadingMore) {
                Row(
                  Modifier.fillMaxWidth().padding(16.dp),
                  horizontalArrangement = Arrangement.Center,
                ) {
                  CircularProgressIndicator()
                  Text(strings.loadingMore, modifier = Modifier.padding(start = 12.dp))
                }
              } else {
                Text(
                  strings.loadMore,
                  color = MaterialTheme.colorScheme.primary,
                  modifier =
                    Modifier.fillMaxWidth().clickable(onClick = onLoadNextPage).padding(16.dp),
                )
              }
            }
          }
        }
    }
  }
}

@Composable
private fun SearchMessage(
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  isError: Boolean = false,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      title,
      style = MaterialTheme.typography.titleMedium,
      color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    Text(
      description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun SearchExpenseRow(
  expense: ExpenseListItem,
  onClick: () -> Unit,
  strings: ExpenseSearchStrings,
) {
  Row(
    Modifier.fillMaxWidth()
      .clickable(onClick = onClick)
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
        listOf(strings.date(expense), strings.paidBy(expense.paidBy.name)).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Text(strings.amount(expense), style = MaterialTheme.typography.titleMedium, maxLines = 1)
  }
  HorizontalDivider()
}
