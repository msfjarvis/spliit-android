/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.spliit.domain.SplitMode
import app.spliit.domain.expense.ExpenseFormDraft
import app.spliit.domain.expense.ParticipantShareDraft
import dev.msfjarvis.android.template.detail.GroupParticipant
import dev.msfjarvis.android.template.expense.transport.ExpenseDocument
import dev.msfjarvis.android.template.expense.transport.ExpenseFormValues
import dev.msfjarvis.android.template.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.android.template.expense.transport.ExpenseSplitMode
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Successful mutation result intended for the caller to consume as a navigation result. */
data class CreatedExpenseResult(val groupId: String, val expenseId: String)

data class ExpenseEntryUiState(
  val draft: ExpenseFormDraft,
  val expenseDate: LocalDate = LocalDate.now(),
  val isReimbursement: Boolean = false,
  val isSubmitting: Boolean = false,
  val showValidation: Boolean = false,
  val errorMessage: String? = null,
  val created: CreatedExpenseResult? = null,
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
) : ViewModel() {
  private val mutableState =
    MutableStateFlow(
      ExpenseEntryUiState(
        draft =
          ExpenseFormDraft(
            paidById =
              participants.firstOrNull { it.id == actorId }?.id ?: participants.firstOrNull()?.id,
            participants =
              participants.map { ParticipantShareDraft(it.id, it.name, isIncluded = true) },
            minorUnitDigits = ExpenseFormDraft.currencyDigits(groupCurrencyCode),
            groupCurrencyCode = groupCurrencyCode,
          )
      )
    )
  val state = mutableState.asStateFlow()
  private val expenseIds = ExpenseAttemptIds(idGenerator)

  fun applyReceipt(scan: app.spliit.domain.receipt.ReceiptScan) {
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
            ),
          expenseDate = scan.date ?: current.expenseDate,
        )
      }
    }
  }

  fun updateDraft(draft: ExpenseFormDraft) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it else it.copy(draft = draft, errorMessage = null)
    }
  }

  fun updateDate(date: LocalDate) {
    mutableState.update {
      if (it.isSubmitting || it.created != null) it
      else it.copy(expenseDate = date, errorMessage = null)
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
      current.toExpenseFormValues().copy(documents = documents)
    }
      .getOrNull()
    if (values == null) {
      mutableState.update {
        it.copy(errorMessage = "The expense could not be represented for the server.")
      }
      return
    }
    mutableState.update { it.copy(isSubmitting = true) }
    val submittedId = expenseIds.currentId
    viewModelScope.launch {
      try {
        val createdExpenseId =
          withContext(Dispatchers.IO) {
            api.create(instanceUrl, groupId, values, actorId, submittedId)
          }
        mutableState.update { it.copy(created = CreatedExpenseResult(groupId, createdExpenseId)) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        // The request may have reached the server even when its response did not. A retry must
        // never reuse the potentially committed primary key.
        expenseIds.advanceAfterFailure()
        mutableState.update {
          it.copy(errorMessage = error.message ?: "Could not save the expense.")
        }
      } finally {
        mutableState.update { it.copy(isSubmitting = false) }
      }
    }
  }

  fun consumeCreated() {
    mutableState.update { it.copy(created = null) }
  }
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
    category = 0,
    paidBy = requireNotNull(draft.paidById),
    paidFor = paidFor,
    splitMode = draft.splitMode.toTransport(),
    saveDefaultSplittingOptions = false,
    isReimbursement = isReimbursement,
    documents = emptyList<ExpenseDocument>(),
    recurrenceRule = ExpenseRecurrenceRule.NONE,
    originalAmount = draft.originalAmountMinorUnits,
    originalCurrency = draft.originalCurrencyCode?.takeIf { draft.conversionRequired },
    conversionRate = draft.conversionRate?.toPlainString()?.takeIf { draft.conversionRequired },
  )
}

private fun SplitMode.toTransport(): ExpenseSplitMode =
  when (this) {
    SplitMode.EVENLY -> ExpenseSplitMode.EVENLY
    SplitMode.BY_SHARES -> ExpenseSplitMode.BY_SHARES
    SplitMode.BY_PERCENTAGE -> ExpenseSplitMode.BY_PERCENTAGE
    SplitMode.BY_AMOUNT -> ExpenseSplitMode.BY_AMOUNT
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
