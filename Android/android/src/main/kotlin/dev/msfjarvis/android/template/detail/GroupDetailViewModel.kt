/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class GroupDetailViewModel(
  private val instance: String,
  private val groupId: String,
  private val loadError: String,
) : ViewModel() {
  private val api = GroupDetailApi(instance)
  private val operations = Mutex()
  private val mutableState = MutableStateFlow(GroupDetailUiState(isLoading = true))
  val state = mutableState.asStateFlow()
  private var cursor = 0

  init {
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      operations.withLock {
        mutableState.update { it.copy(isRefreshing = true, errorMessage = null) }
        try {
          val (group, page) =
            withContext(Dispatchers.IO) { api.groupDetails(groupId) to api.expenses(groupId) }
          cursor = page.nextCursor
          mutableState.update {
            it.copy(
              group = group.group,
              participantsWithExpenses = group.participantsWithExpenses,
              expenses = page.expenses,
              hasMore = page.hasMore,
              isLoading = false,
            )
          }
        } catch (error: CancellationException) {
          throw error
        } catch (_: Exception) {
          mutableState.update { it.copy(errorMessage = loadError, isLoading = false) }
        } finally {
          mutableState.update { it.copy(isRefreshing = false) }
        }
      }
    }
  }

  fun loadMore() {
    viewModelScope.launch {
      operations.withLock {
        if (!mutableState.value.hasMore) return@withLock
        mutableState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
          val page = withContext(Dispatchers.IO) { api.expenses(groupId, cursor = cursor) }
          cursor = page.nextCursor
          mutableState.update { state ->
            state.copy(
              expenses = (state.expenses + page.expenses).distinctBy { it.id },
              hasMore = page.hasMore,
            )
          }
        } catch (error: CancellationException) {
          throw error
        } catch (_: Exception) {
          mutableState.update { it.copy(errorMessage = loadError) }
        } finally {
          mutableState.update { it.copy(isLoading = false) }
        }
      }
    }
  }
}
