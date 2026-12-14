/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.spliit.android.detail.ExpenseListItem
import dev.msfjarvis.spliit.android.detail.ExpensesListResult
import dev.msfjarvis.spliit.android.detail.GroupDetailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Search state for one group's independent, server-filtered expense list. */
data class ExpenseSearchUiState(
  val query: String = "",
  /** Query corresponding to [expenses], not necessarily the latest text in [query]. */
  val filter: String? = null,
  val expenses: List<ExpenseListItem> = emptyList(),
  val hasMore: Boolean = false,
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val errorMessage: String? = null,
)

/** Debounced group expense search; rendering and string resources remain with the caller. */
class ExpenseSearchViewModel(
  instance: String,
  private val groupId: String,
  private val loadError: String,
  private val debounceMillis: Long = SEARCH_DEBOUNCE_MILLIS,
  private val pageLoader: (suspend (cursor: Int, filter: String) -> ExpensesListResult)? = null,
  private val searchScope: CoroutineScope? = null,
) : ViewModel() {
  private val ownerScope: CoroutineScope
    get() = searchScope ?: viewModelScope

  private val api = GroupDetailApi(instance)
  private val mutableState = MutableStateFlow(ExpenseSearchUiState())
  val state = mutableState.asStateFlow()

  private var searchJob: Job? = null
  private var paginationJob: Job? = null
  private var cursor = 0
  private var requestVersion = 0L

  init {
    require(debounceMillis >= 0) { "debounceMillis must not be negative" }
  }

  /** Updates the visible input immediately and replaces the pending or in-flight search. */
  fun onQueryChanged(query: String) {
    mutableState.update { it.copy(query = query) }
    searchJob?.cancel()
    paginationJob?.cancel()
    val version = ++requestVersion
    val filter = query.trim()

    if (filter.isEmpty()) {
      cursor = 0
      mutableState.value = ExpenseSearchUiState(query = query)
      return
    }

    cursor = 0
    mutableState.update {
      it.copy(
        filter = null,
        expenses = emptyList(),
        hasMore = false,
        isLoading = true,
        isLoadingMore = false,
        errorMessage = null,
      )
    }
    searchJob = ownerScope.launch {
      try {
        delay(debounceMillis)
        val page = loadPage(cursor = 0, filter = filter)
        if (version != requestVersion) return@launch
        cursor = page.nextCursor
        mutableState.update {
          it.copy(
            filter = filter,
            expenses = page.expenses.distinctBy(ExpenseListItem::id),
            hasMore = page.hasMore,
            isLoading = false,
            isLoadingMore = false,
            errorMessage = null,
          )
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        if (version == requestVersion) {
          mutableState.update { it.copy(isLoading = false, errorMessage = loadError) }
        }
      }
    }
  }

  /** Cancels in-flight work and clears this search when the user leaves it. */
  fun cancelSearch() {
    searchJob?.cancel()
    paginationJob?.cancel()
    searchJob = null
    paginationJob = null
    requestVersion++
    cursor = 0
    mutableState.value = ExpenseSearchUiState()
  }

  /** Loads the next server page for the last completed query, ignoring repeated triggers. */
  fun loadNextPage() {
    val snapshot = mutableState.value
    val filter = snapshot.filter ?: return
    if (!snapshot.hasMore || snapshot.isLoading || snapshot.isLoadingMore) return
    val version = requestVersion
    mutableState.update { it.copy(isLoadingMore = true, errorMessage = null) }
    paginationJob = ownerScope.launch {
      try {
        val page = loadPage(cursor = cursor, filter = filter)
        if (version != requestVersion) return@launch
        cursor = page.nextCursor
        mutableState.update { current ->
          current.copy(
            expenses = (current.expenses + page.expenses).distinctBy(ExpenseListItem::id),
            hasMore = page.hasMore,
            isLoadingMore = false,
            errorMessage = null,
          )
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        if (version == requestVersion) {
          mutableState.update { it.copy(isLoadingMore = false, errorMessage = loadError) }
        }
      }
    }
  }

  private suspend fun loadPage(cursor: Int, filter: String): ExpensesListResult =
    pageLoader?.invoke(cursor, filter)
      ?: withContext(Dispatchers.IO) { api.expenses(groupId, cursor = cursor, filter = filter) }

  private companion object {
    const val SEARCH_DEBOUNCE_MILLIS = 250L
  }
}
