/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.edit

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.spliit.android.categories.ExpenseCategory
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryInference
import dev.msfjarvis.spliit.android.categories.MlKitExpenseCategoryInference
import dev.msfjarvis.spliit.android.detail.GroupDetail
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.expense.date.ExpenseDate
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDetails
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDocument
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SpliitCategoryInference"

data class ExpenseEditUiState(
  val edit: ExpenseEditDraft,
  val date: LocalDate,
  val isSaving: Boolean = false,
  val hasError: Boolean = false,
  val saved: Boolean = false,
)

class ExpenseEditViewModel(
  private val instance: String,
  private val group: GroupDetail,
  expense: ExpenseDetails,
  private val actorId: String?,
  private val api: ExpenseEditApi = HttpsExpenseEditApi(),
  categoryInferenceFactory: () -> ExpenseCategoryInference = ::MlKitExpenseCategoryInference,
) : ViewModel() {
  private val categoryInference = lazy(categoryInferenceFactory)
  private var categories: List<ExpenseCategory> = emptyList()
  private var pendingReceiptTitle: String? = null
  private var categoryWasSelected = false
  private var categoryInferenceJob: Job? = null
  private val initialDate = ExpenseDate.fromWire(expense.expenseDate)
  private val mutableState =
    MutableStateFlow(
      ExpenseEditUiState(
        ExpenseEditDraft.from(expense, group.participants, group.currencyCode),
        initialDate,
      )
    )
  val state = mutableState.asStateFlow()

  fun updateDraft(draft: ExpenseFormDraft) {
    val titleChanged = mutableState.value.edit.draft.title != draft.title
    mutableState.update {
      if (it.isSaving) it else it.copy(edit = it.edit.copy(draft = draft), hasError = false)
    }
    if (titleChanged) {
      categoryInferenceJob?.cancel()
      categoryInferenceJob = null
      pendingReceiptTitle = null
    }
  }

  fun updateCategories(value: List<ExpenseCategory>) {
    categories = value
    val pending = pendingReceiptTitle ?: return
    if (mutableState.value.edit.draft.title == pending) inferReceiptCategory(pending)
  }

  fun applyReceipt(scan: dev.msfjarvis.spliit.android.domain.receipt.ReceiptScan) {
    val before = mutableState.value
    if (before.isSaving || before.saved) return
    mutableState.update { current ->
      if (current.isSaving || current.saved) current
      else {
        val draft = current.edit.draft
        val format =
          java.text.NumberFormat.getNumberInstance(draft.locale).apply {
            isGroupingUsed = false
            maximumFractionDigits = 3
          }
        current.copy(
          edit =
            current.edit.copy(
              draft =
                draft.copy(
                  title = scan.title ?: draft.title,
                  amountText =
                    if (!draft.conversionRequired)
                      scan.total?.let(format::format) ?: draft.amountText
                    else draft.amountText,
                  originalAmountText =
                    if (draft.conversionRequired)
                      scan.total?.let(format::format) ?: draft.originalAmountText
                    else draft.originalAmountText,
                ),
              categoryId = scan.categoryId ?: current.edit.categoryId,
            ),
          date = scan.date ?: current.date,
          hasError = false,
        )
      }
    }
    val current = mutableState.value
    if (current.isSaving || current.saved) return
    categoryWasSelected = false
    categoryInferenceJob?.cancel()
    categoryInferenceJob = null
    when {
      scan.categoryId != null -> {
        pendingReceiptTitle = null
        Log.i(TAG, "receipt category applied categoryId=${scan.categoryId}")
      }
      scan.title != null -> {
        pendingReceiptTitle = scan.title
        inferReceiptCategory(scan.title)
      }
    }
  }

  private fun inferReceiptCategory(title: String) {
    if (title.isBlank() || categories.isEmpty() || categoryWasSelected) return
    categoryInferenceJob?.cancel()
    val titleAtRequest = title
    val availableCategories = categories
    categoryInferenceJob = viewModelScope.launch {
      val suggestion = categoryInference.value.suggest(titleAtRequest, availableCategories)
      if (pendingReceiptTitle == titleAtRequest) pendingReceiptTitle = null
      if (suggestion == null) return@launch
      mutableState.update { current ->
        if (
          current.isSaving ||
            current.saved ||
            categoryWasSelected ||
            current.edit.draft.title != titleAtRequest
        )
          current
        else current.copy(edit = current.edit.copy(categoryId = suggestion))
      }
      Log.i(
        TAG,
        "receipt inference result categoryId=$suggestion titleLength=${titleAtRequest.length}",
      )
    }
  }

  fun updateDate(date: LocalDate) = mutableState.update {
    if (it.isSaving) it else it.copy(date = date, hasError = false)
  }

  fun updateCategory(value: Int) {
    categoryWasSelected = true
    pendingReceiptTitle = null
    categoryInferenceJob?.cancel()
    categoryInferenceJob = null
    mutableState.update {
      if (it.isSaving) it else it.copy(edit = it.edit.copy(categoryId = value), hasError = false)
    }
  }

  fun updateNotes(value: String) = mutableState.update {
    if (it.isSaving) it else it.copy(edit = it.edit.copy(notes = value), hasError = false)
  }

  fun updateReimbursement(value: Boolean) = mutableState.update {
    if (it.isSaving) it else it.copy(edit = it.edit.copy(isReimbursement = value), hasError = false)
  }

  fun save(documents: List<ExpenseDocument>) {
    val state = mutableState.value
    if (state.isSaving || state.saved || !state.edit.draft.isValid) return
    val date =
      if (state.date == initialDate) state.edit.expenseDate else ExpenseDate.toWire(state.date)
    val values =
      try {
        state.edit.copy(expenseDate = date, documents = documents).formValues()
      } catch (_: Exception) {
        mutableState.update { it.copy(hasError = true) }
        return
      }
    mutableState.update { it.copy(isSaving = true, hasError = false) }
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          api.update(instance, group.id, state.edit.expenseId, values, actorId)
        }
        mutableState.update { it.copy(saved = true) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        mutableState.update { it.copy(hasError = true) }
      } finally {
        mutableState.update { it.copy(isSaving = false) }
      }
    }
  }

  override fun onCleared() {
    categoryInferenceJob?.cancel()
    if (categoryInference.isInitialized()) {
      (categoryInference.value as? AutoCloseable)?.close()
    }
    super.onCleared()
  }
}
