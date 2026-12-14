/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.search

import dev.msfjarvis.android.template.detail.ExpenseListItem
import dev.msfjarvis.android.template.detail.ExpensesListResult
import dev.msfjarvis.android.template.detail.GroupParticipant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseSearchViewModelTest {
  @Test
  fun `debounces and sends trimmed query to filtered page zero`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val requests = mutableListOf<Pair<Int, String>>()
      val viewModel =
        viewModel(scope, debounceMillis = 30) { cursor, filter ->
          requests += cursor to filter
          page(listOf(expense("first")), nextCursor = 20, hasMore = true)
        }

      viewModel.onQueryChanged("  groceries ")
      assertTrue(requests.isEmpty())
      val result = withTimeout(1_000) { viewModel.state.first { it.filter == "groceries" } }

      assertEquals(listOf(0 to "groceries"), requests)
      assertEquals(listOf("first"), result.expenses.map { it.id })
      assertTrue(result.hasMore)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `new input cancels pending query and blank input clears results`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val requests = mutableListOf<String>()
      val viewModel =
        viewModel(scope, debounceMillis = 30) { _, filter ->
          requests += filter
          page(listOf(expense(filter)))
        }

      viewModel.onQueryChanged("old")
      delay(5)
      viewModel.onQueryChanged("new")
      val result = withTimeout(1_000) { viewModel.state.first { it.filter == "new" } }

      assertEquals(listOf("new"), requests)
      assertEquals("new", result.expenses.single().id)
      viewModel.onQueryChanged("   ")
      assertEquals("   ", viewModel.state.value.query)
      assertTrue(viewModel.state.value.expenses.isEmpty())
      assertFalse(viewModel.state.value.hasMore)
      assertEquals(null, viewModel.state.value.filter)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `pagination uses returned cursor de-duplicates and ignores repeated triggers`() =
    runBlocking {
      val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
      try {
        val requests = mutableListOf<Pair<Int, String>>()
        val pageTwo = CompletableDeferred<ExpensesListResult>()
        val viewModel =
          viewModel(scope, debounceMillis = 0) { cursor, filter ->
            requests += cursor to filter
            if (cursor == 0) page(listOf(expense("existing")), 20, true) else pageTwo.await()
          }

        viewModel.onQueryChanged("coffee")
        viewModel.loadNextPage()
        viewModel.loadNextPage()
        assertEquals(listOf(0 to "coffee", 20 to "coffee"), requests)
        pageTwo.complete(page(listOf(expense("existing"), expense("next")), 40, false))
        val result = withTimeout(1_000) { viewModel.state.first { it.expenses.size == 2 } }

        assertEquals(listOf("existing", "next"), result.expenses.map { it.id })
        assertFalse(result.hasMore)
        assertFalse(result.isLoadingMore)
      } finally {
        scope.cancel()
      }
    }

  @Test
  fun `failures use caller supplied error text`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    try {
      val viewModel =
        viewModel(scope, debounceMillis = 0) { _, _ ->
          throw IllegalStateException("network")
        }
      viewModel.onQueryChanged("query")
      val result = withTimeout(1_000) { viewModel.state.first { it.errorMessage != null } }

      assertEquals("localized failure", result.errorMessage)
      assertFalse(result.isLoading)
    } finally {
      scope.cancel()
    }
  }

  private fun viewModel(
    scope: CoroutineScope,
    debounceMillis: Long,
    loader: suspend (cursor: Int, filter: String) -> ExpensesListResult,
  ) =
    ExpenseSearchViewModel(
      instance = "https://spliit.example.test",
      groupId = "group-id",
      loadError = "localized failure",
      debounceMillis = debounceMillis,
      pageLoader = loader,
      searchScope = scope,
    )

  private fun page(
    expenses: List<ExpenseListItem>,
    nextCursor: Int = 0,
    hasMore: Boolean = false,
  ) = ExpensesListResult(expenses = expenses, hasMore = hasMore, nextCursor = nextCursor)

  private fun expense(id: String) =
    ExpenseListItem(
      id = id,
      title = id,
      amount = 100,
      createdAt = "2026-01-01T00:00:00.000Z",
      expenseDate = "2026-01-01T00:00:00.000Z",
      isReimbursement = false,
      splitMode = "EVENLY",
      paidBy = GroupParticipant("participant", "Participant"),
      paidFor = emptyList(),
    )
}
