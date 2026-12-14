/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.android.template.expense.transport.ExpenseDetails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Durable state rendered by the expense detail route. */
data class ExpenseDetailUiState(
  val expense: ExpenseDetails? = null,
  val isLoading: Boolean = false,
  val isDeleting: Boolean = false,
  val showDeleteConfirmation: Boolean = false,
  val errorMessage: String? = null,
  val deleted: Boolean = false,
)

/** Loads a real expense and coordinates its confirmed delete mutation. */
class ExpenseDetailViewModel(
  private val groupId: String,
  private val expenseId: String,
  private val actorId: String?,
  private val api: ExpenseDetailApi,
) : ViewModel() {
  private val mutableState = MutableStateFlow(ExpenseDetailUiState())
  val state = mutableState.asStateFlow()

  init {
    refresh()
  }

  fun refresh() {
    if (mutableState.value.isLoading || mutableState.value.isDeleting) return
    mutableState.update { it.copy(isLoading = true, errorMessage = null) }
    viewModelScope.launch {
      try {
        val expense = withContext(Dispatchers.IO) { api.get(groupId, expenseId) }
        mutableState.update { it.copy(expense = expense, isLoading = false) }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        mutableState.update { it.copy(isLoading = false, errorMessage = error.message) }
      }
    }
  }

  fun requestDelete() {
    mutableState.update {
      if (it.isDeleting || it.deleted) it else it.copy(showDeleteConfirmation = true)
    }
  }

  fun cancelDelete() {
    mutableState.update { it.copy(showDeleteConfirmation = false) }
  }

  fun confirmDelete() {
    val current = mutableState.value
    if (!current.showDeleteConfirmation || current.isDeleting || current.deleted) return
    mutableState.update {
      it.copy(showDeleteConfirmation = false, isDeleting = true, errorMessage = null)
    }
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) { api.delete(groupId, expenseId, actorId) }
        mutableState.update { it.copy(isDeleting = false, deleted = true) }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        mutableState.update { it.copy(isDeleting = false, errorMessage = error.message) }
      }
    }
  }

  fun consumeDeleted() {
    mutableState.update { it.copy(deleted = false) }
  }
}
