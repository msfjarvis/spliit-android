/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.entry

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.spliit.android.categories.ExpenseCategory
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryInference
import dev.msfjarvis.spliit.android.categories.MlKitExpenseCategoryInference
import dev.msfjarvis.spliit.android.detail.GroupParticipant
import dev.msfjarvis.spliit.android.domain.ExpenseShareRow
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.defaultsplit.DefaultSplit
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.domain.expense.ParticipantShareDraft
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDocument
import dev.msfjarvis.spliit.android.expense.transport.ExpenseFormValues
import dev.msfjarvis.spliit.android.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.spliit.android.expense.transport.ExpenseSplitMode
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SpliitCategoryInference"

/** Successful mutation result intended for the caller to consume as a navigation result. */
data class CreatedExpenseResult(val groupId: String, val expenseId: String)

data class ExpenseEntryUiState(
  val draft: ExpenseFormDraft,
  val expenseId: String? = null,
  val expenseDate: LocalDate = LocalDate.now(),
  val notes: String = "",
  val categoryId: Int = 0,
  val isReimbursement: Boolean = false,
  val isSubmitting: Boolean = false,
  val showValidation: Boolean = false,
  val errorMessage: String? = null,
  val created: CreatedExpenseResult? = null,
  val saveAsDefault: Boolean = false,
  val defaultSplitSaveError: Boolean = false,
)

/** Coordinates the domain draft, participant data and create mutation for the expense form. */
class ExpenseEntryViewModel(
  private val instanceUrl: String,
  private val groupId: String,
  participants: List<GroupParticipant>,
  groupCurrencyCode: String?,
  /** Nil means the server should accurately attribute the action to “Someone”. */
  private val actorId: String? = null,
  private val api: ExpenseEntryApi = HttpsExpenseEntryApi(),
  private val idGenerator: () -> String = NanoExpenseId::generate,
  defaultSplit: DefaultSplit? = null,
  lastPaidCurrencyCode: String? = null,
  private val onRememberPaidCurrency: (suspend (String) -> Unit)? = null,
  private val onSaveDefaultSplit: (suspend (DefaultSplit) -> Unit)? = null,
  /**
   * Answers whether an ambiguous create actually reached the server. Nil keeps the historical
   * behaviour of always minting a new ID for the retry.
   */
  private val submittedExpenseExists: (suspend (expenseId: String) -> Boolean)? = null,
  categoryInferenceFactory: () -> ExpenseCategoryInference = ::MlKitExpenseCategoryInference,
) : ViewModel() {
  private val categoryInference = lazy(categoryInferenceFactory)
  private val expenseIds = ExpenseAttemptIds(idGenerator)
  private var categories: List<ExpenseCategory> = emptyList()
  private var categoryWasSelected = false
  private var categoryWasInferred = false
  private var categoryInferenceJob: kotlinx.coroutines.Job? = null
  private val mutableState =
    MutableStateFlow(
      ExpenseEntryUiState(
        expenseId = expenseIds.currentId,
        draft =
          ExpenseFormDraft(
              paidById =
                participants.firstOrNull { it.id == actorId }?.id ?: participants.firstOrNull()?.id,
              participants =
                participants.map { ParticipantShareDraft(it.id, it.name, isIncluded = true) },
              minorUnitDigits = ExpenseFormDraft.currencyDigits(groupCurrencyCode),
              groupCurrencyCode = groupCurrencyCode,
              originalCurrencyCode = lastPaidCurrencyCode.validExpenseCurrencyCode(),
            )
            .applyDefaultSplit(defaultSplit, participants.map(GroupParticipant::id)),
      )
    )
  val state = mutableState.asStateFlow()

  fun applyReceipt(scan: dev.msfjarvis.spliit.android.domain.receipt.ReceiptScan) {
    val before = mutableState.value
    if (before.isSubmitting || before.created != null) return
    val previousTitle = before.draft.title
    mutableState.update { current ->
      if (current.isSubmitting || current.created != null) current
      else {
        val format =
          java.text.NumberFormat.getNumberInstance(current.draft.locale).apply {
            isGroupingUsed = false
            maximumFractionDigits = 3
          }
        current.copy(
          draft =
            current.draft.copy(
              title = scan.title ?: current.draft.title,
              amountText = scan.total?.let(format::format) ?: current.draft.amountText,
              originalAmountText =
                scan.total?.let(format::format) ?: current.draft.originalAmountText,
            ),
          expenseDate = scan.date ?: current.expenseDate,
          categoryId = scan.categoryId ?: current.categoryId,
        )
      }
    }
    val current = mutableState.value
    if (current.isSubmitting || current.created != null) return
    if (scan.categoryId != null) {
      categoryInferenceJob?.cancel()
      categoryInferenceJob = null
      categoryWasSelected = false
      categoryWasInferred = true
      Log.i(TAG, "receipt category applied categoryId=${scan.categoryId}")
    } else if (current.draft.title != previousTitle) {
      onTitleChanged(current.draft.title)
    }
  }

  fun updateDraft(draft: ExpenseFormDraft) {
    val previousTitle = mutableState.value.draft.title
    mutableState.update {
      if (it.isSubmitting || it.created != null) it else it.copy(draft = draft, errorMessage = null)
    }
    val current = mutableState.value
    if (!current.isSubmitting && current.created == null && current.draft.title != previousTitle) {
      onTitleChanged(current.draft.title)
    }
  }

  fun updateCategories(value: List<ExpenseCategory>) {
    categories = value
    if (!categoryWasSelected && mutableState.value.categoryId == 0) {
      inferCategory(mutableState.value.draft.title)
    }
  }

  private fun onTitleChanged(title: String) {
    categoryInferenceJob?.cancel()
    categoryInferenceJob = null
    if (categoryWasInferred) {
      categoryWasInferred = false
      mutableState.update { it.copy(categoryId = 0) }
    }
    inferCategory(title)
  }

  private fun inferCategory(title: String) {
    if (categoryWasSelected) return
    if (title.isBlank()) {
      Log.d(TAG, "inference skip reason=blank_title")
      return
    }
    if (categories.isEmpty()) {
      Log.d(TAG, "inference skip reason=categories_not_loaded")
      return
    }
    val current = mutableState.value
    if (current.isSubmitting || current.created != null) {
      Log.d(TAG, "inference skip reason=form_locked")
      return
    }
    categoryInferenceJob?.cancel()
    val titleAtRequest = title
    val availableCategories = categories
    Log.d(
      TAG,
      "inference scheduled titleLength=${titleAtRequest.length} categories=${availableCategories.size}",
    )
    categoryInferenceJob = viewModelScope.launch {
      kotlinx.coroutines.delay(500)
      if (!canApplyCategorySuggestion(titleAtRequest)) {
        Log.d(TAG, "inference skipped reason=state_changed_after_debounce")
        return@launch
      }
      val suggestion = categoryInference.value.suggest(titleAtRequest, availableCategories)
      if (suggestion == null) {
        Log.i(TAG, "inference returned no suggestion titleLength=${titleAtRequest.length}")
        return@launch
      }
      var applied = false
      mutableState.update {
        if (
          it.draft.title == titleAtRequest &&
            !it.isSubmitting &&
            it.created == null &&
            !categoryWasSelected
        ) {
          applied = true
          it.copy(categoryId = suggestion).also { categoryWasInferred = true }
        } else it
      }
      Log.i(
        TAG,
        "inference result categoryId=$suggestion applied=$applied titleLength=${titleAtRequest.length}",
      )
    }
  }

  fun updateDate(date: LocalDate) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it
      else it.copy(expenseDate = date, errorMessage = null)
    }
  }

  fun updateCategory(value: Int) {
    categoryWasSelected = true
    categoryWasInferred = false
    mutableState.update {
      if (it.isSubmitting || it.created != null) it else it.copy(categoryId = value)
    }
  }

  fun updateNotes(value: String) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it else it.copy(notes = value, errorMessage = null)
    }
  }

  fun updateSaveAsDefault(value: Boolean) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it else it.copy(saveAsDefault = value)
    }
  }

  fun updateReimbursement(value: Boolean) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it
      else it.copy(isReimbursement = value, errorMessage = null)
    }
  }

  fun submit(documents: List<ExpenseDocument> = emptyList()) {
    val current = mutableState.value
    if (current.isSubmitting || current.created != null) return
    mutableState.update { it.copy(showValidation = true, errorMessage = null) }
    if (!current.draft.isValid) return
    val values = runCatching {
      current
        .toExpenseFormValues()
        .copy(
          documents = documents,
          saveDefaultSplittingOptions = current.saveAsDefault,
        )
    }
      .getOrNull()
    if (values == null) {
      mutableState.update {
        it.copy(errorMessage = "The expense could not be represented for the server.")
      }
      return
    }
    categoryInferenceJob?.cancel()
    categoryInferenceJob = null
    mutableState.update { it.copy(isSubmitting = true) }
    val submittedId = expenseIds.currentId
    viewModelScope.launch {
      try {
        val createdExpenseId =
          withContext(Dispatchers.IO) {
            api.create(instanceUrl, groupId, values, actorId, submittedId)
          }
        recordSuccess(createdExpenseId, values)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        // The request may have reached the server even when its response did not. Ask before
        // writing again: a second create under a fresh ID is a second expense.
        val recovery =
          withContext(Dispatchers.IO) {
            recoverAmbiguousCreate(submittedExpenseExists, submittedId)
          }
        when (recovery) {
          CreateRecovery.Committed -> recordSuccess(submittedId, values)
          CreateRecovery.Uncertain ->
            mutableState.update {
              it.copy(
                errorMessage =
                  "The expense may or may not have been saved. Reopen the group to check before trying again."
              )
            }
          CreateRecovery.RetryWithFreshId -> {
            expenseIds.advanceAfterFailure()
            mutableState.update {
              it.copy(
                expenseId = expenseIds.currentId,
                errorMessage = error.message ?: "Could not save the expense.",
              )
            }
          }
        }
      } finally {
        mutableState.update { it.copy(isSubmitting = false) }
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

  private fun canApplyCategorySuggestion(title: String): Boolean {
    val current = mutableState.value
    return current.draft.title == title &&
      !current.isSubmitting &&
      current.created == null &&
      !categoryWasSelected
  }

  private suspend fun recordSuccess(expenseId: String, values: ExpenseFormValues) {
    val current = mutableState.value
    persistPostSuccess {
      val paidCurrencyCode =
        current.draft.originalCurrencyCode.validExpenseCurrencyCode()
          ?: current.draft.groupCurrencyCode.validExpenseCurrencyCode()
      if (paidCurrencyCode != null) {
        try {
          onRememberPaidCurrency?.invoke(paidCurrencyCode)
        } catch (_: Exception) {
          // Currency history is best-effort; a saved expense remains a successful save.
        }
      }
      if (current.saveAsDefault) {
        val split =
          DefaultSplit.remembering(
            current.draft.splitMode,
            values.paidFor.map { ExpenseShareRow(it.participant, it.shares) },
            current.draft.participants.map(ParticipantShareDraft::id),
          )
        try {
          requireNotNull(onSaveDefaultSplit)(split)
        } catch (_: Exception) {
          mutableState.update { it.copy(defaultSplitSaveError = true) }
        }
      }
      mutableState.update { it.copy(created = CreatedExpenseResult(groupId, expenseId)) }
    }
  }

  fun consumeCreated() {
    mutableState.update { it.copy(created = null) }
  }
}

private fun String?.validExpenseCurrencyCode(): String? =
  this?.trim()?.uppercase(java.util.Locale.ROOT)?.takeIf { code ->
    code.length == 3 && runCatching { java.util.Currency.getInstance(code) }.isSuccess
  }

internal suspend fun persistPostSuccess(block: suspend () -> Unit) {
  withContext(NonCancellable) { block() }
}

internal fun ExpenseEntryUiState.toExpenseFormValues(): ExpenseFormValues {
  val draft = draft
  val amount = requireNotNull(draft.amountMinorUnits)
  val paidFor =
    draft.includedParticipants.map { participant ->
      val shares = requireNotNull(draft.shareValue(participant))
      ExpenseFormValues.PaidFor(participant.id, shares)
    }
  return ExpenseFormValues(
    title = draft.title.trim(),
    expenseDate =
      DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'")
        .withZone(ZoneOffset.UTC)
        .format(expenseDate.atStartOfDay().toInstant(ZoneOffset.UTC)),
    amount = amount,
    category = categoryId,
    paidBy = requireNotNull(draft.paidById),
    paidFor = paidFor,
    splitMode = draft.splitMode.toTransport(),
    saveDefaultSplittingOptions = false,
    isReimbursement = isReimbursement,
    documents = emptyList<ExpenseDocument>(),
    notes = notes.trim().ifEmpty { null },
    recurrenceRule = ExpenseRecurrenceRule.NONE,
    originalAmount = draft.originalAmountMinorUnits.takeIf { draft.conversionRequired },
    originalCurrency = draft.originalCurrencyCode?.takeIf { draft.conversionRequired },
    conversionRate = draft.conversionRate?.toPlainString()?.takeIf { draft.conversionRequired },
  )
}

private fun ExpenseFormDraft.applyDefaultSplit(
  saved: DefaultSplit?,
  participantIds: Collection<String>,
): ExpenseFormDraft {
  val valid = saved?.validatedFor(participantIds) ?: return this
  val remembered = valid.shares ?: return copy(splitMode = valid.splitMode)
  return copy(
    splitMode = valid.splitMode,
    participants =
      participants.map { participant ->
        val value = remembered[participant.id]
        participant.copy(
          isIncluded = value != null,
          valueText =
            value?.let { java.math.BigDecimal.valueOf(it, 2).toPlainString() }
              ?: participant.valueText,
        )
      },
  )
}

private fun SplitMode.toTransport(): ExpenseSplitMode =
  when (this) {
    SplitMode.EVENLY -> ExpenseSplitMode.EVENLY
    SplitMode.BY_SHARES -> ExpenseSplitMode.BY_SHARES
    SplitMode.BY_PERCENTAGE -> ExpenseSplitMode.BY_PERCENTAGE
    SplitMode.BY_AMOUNT -> ExpenseSplitMode.BY_AMOUNT
  }

internal sealed interface CreateRecovery {
  /** The server did write the expense; the response was what got lost. */
  data object Committed : CreateRecovery

  /** The server is certain not to have the expense, so retrying under a new ID is safe. */
  data object RetryWithFreshId : CreateRecovery

  /** The probe could not answer. Retrying blind is what would write the expense twice. */
  data object Uncertain : CreateRecovery
}

/**
 * Decides what a failed create means. Without a probe this keeps the original behaviour, because an
 * old instance may still have written the expense; with one, the answer decides.
 */
internal suspend fun recoverAmbiguousCreate(
  submittedExpenseExists: (suspend (String) -> Boolean)?,
  submittedId: String,
): CreateRecovery {
  val probe = submittedExpenseExists ?: return CreateRecovery.RetryWithFreshId
  return try {
    if (probe(submittedId)) CreateRecovery.Committed else CreateRecovery.RetryWithFreshId
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (_: Exception) {
    CreateRecovery.Uncertain
  }
}

/** Keeps a potentially committed ID out of every retry after an ambiguous failed request. */
internal class ExpenseAttemptIds(private val generateId: () -> String) {
  var currentId: String = generateId()
    private set

  fun advanceAfterFailure() {
    currentId = generateId()
  }
}

/** URL-safe 21-character nanoid-compatible IDs, generated independently for every attempt. */
internal object NanoExpenseId {
  private const val ALPHABET = "_-0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
  private val random = SecureRandom()

  fun generate(): String =
    buildString(21) {
      repeat(21) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }
}
