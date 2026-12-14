/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.edit

import dev.msfjarvis.spliit.android.detail.GroupParticipant
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.domain.expense.ParticipantShareDraft
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDetails
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDocument
import dev.msfjarvis.spliit.android.expense.transport.ExpenseFormValues
import dev.msfjarvis.spliit.android.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.spliit.android.expense.transport.ExpenseSplitMode
import java.math.BigDecimal
import java.util.Locale

/**
 * A converted expense's server-owned amounts, kept so that editing an unrelated field cannot
 * recompute or drop them. Only taken from the record when the group itself has no ISO code.
 * Bookkeeping for [ExpenseEditDraft]; nothing else is meant to construct one.
 */
data class PreservedConversion(
  val amount: Long,
  val originalAmount: Long?,
  val originalCurrency: String,
  val conversionRate: String?,
  val amountText: String,
  val originalAmountText: String,
  val originalCurrencyCode: String?,
  val conversionRateText: String,
) {
  fun matches(draft: ExpenseFormDraft): Boolean =
    draft.amountText == amountText &&
      draft.originalAmountText == originalAmountText &&
      draft.originalCurrencyCode == originalCurrencyCode &&
      draft.conversionRateText == conversionRateText
}

/** All server-owned expense fields needed to edit and round-trip the existing record. */
data class ExpenseEditDraft(
  val expenseId: String,
  val draft: ExpenseFormDraft,
  val expenseDate: String,
  val categoryId: Int,
  val isReimbursement: Boolean,
  val notes: String?,
  val documents: List<ExpenseDocument>,
  val recurrenceRule: ExpenseRecurrenceRule,
  private val preservedConversion: PreservedConversion? = null,
) {
  /** Build a complete update payload, retaining fields not represented by [ExpenseFormDraft]. */
  fun formValues(): ExpenseFormValues {
    require(draft.isValid) { "Expense draft is invalid: ${draft.problems}" }
    val amount = requireNotNull(draft.amountMinorUnits)
    val paidBy = requireNotNull(draft.paidById)
    val paidFor =
      draft.includedParticipants.map { participant ->
        ExpenseFormValues.PaidFor(participant.id, requireNotNull(draft.shareValue(participant)))
      }
    val trimmedNotes = notes?.trim()
    val untouchedConversion = preservedConversion?.takeIf {
      it.matches(draft) && draft.groupCurrencyCode == null
    }
    return ExpenseFormValues(
      title = draft.title.trim(),
      expenseDate = expenseDate,
      amount = untouchedConversion?.amount ?: amount,
      category = categoryId,
      paidBy = paidBy,
      paidFor = paidFor,
      splitMode = draft.splitMode.toTransport(),
      saveDefaultSplittingOptions = false,
      isReimbursement = isReimbursement,
      documents = documents,
      notes = trimmedNotes,
      recurrenceRule = recurrenceRule,
      // `originalCurrency: null` is explicitly encoded to clear a prior conversion. The amount
      // and rate are omitted when absent, matching the server schema's accepted clearing rules.
      originalAmount =
        untouchedConversion?.originalAmount
          ?: draft.originalAmountMinorUnits.takeIf { draft.conversionRequired },
      originalCurrency =
        untouchedConversion?.originalCurrency
          ?: draft.originalCurrencyCode
            ?.let { ExpenseFormDraft.normalizedCode(it) }
            .takeIf { draft.conversionRequired },
      conversionRate =
        untouchedConversion?.conversionRate
          ?: draft.conversionRate?.toPlainString().takeIf { draft.conversionRequired },
    )
  }

  companion object {
    /** Reconstitute editable form values without discarding server-owned fields or document IDs. */
    fun from(
      expense: ExpenseDetails,
      participants: List<GroupParticipant>,
      groupCurrencyCode: String?,
      locale: Locale = Locale.getDefault(),
    ): ExpenseEditDraft {
      val digits = ExpenseFormDraft.currencyDigits(groupCurrencyCode)
      val originalCode = expense.originalCurrency ?: groupCurrencyCode
      val converted = expense.originalCurrency != null
      val sharesByParticipant = expense.paidFor.associate { it.participantId to it.shares }
      val participantsDraft = participants.map { participant ->
        val storedShare = sharesByParticipant[participant.id]
        ParticipantShareDraft(
          id = participant.id,
          name = participant.name,
          isIncluded = storedShare != null,
          valueText =
            storedShare?.let {
              val shareDigits = if (expense.splitMode == ExpenseSplitMode.BY_AMOUNT) digits else 2
              decimalText(it, shareDigits, locale)
            } ?: "1",
        )
      }
      val draft =
        ExpenseFormDraft(
          title = expense.title,
          amountText = decimalText(expense.amount, digits, locale),
          paidById = expense.paidById,
          splitMode = expense.splitMode.toDomain(),
          participants = participantsDraft,
          minorUnitDigits = digits,
          locale = locale,
          groupCurrencyCode = groupCurrencyCode,
          originalCurrencyCode = originalCode,
          originalAmountText =
            if (converted) {
              expense.originalAmount
                ?.let {
                  decimalText(it, ExpenseFormDraft.currencyDigits(originalCode), locale)
                }
                .orEmpty()
            } else "",
          conversionRateText =
            if (converted) {
              expense.conversionRate
                ?.let { rate ->
                  runCatching { localizedDecimalText(BigDecimal(rate), locale) }.getOrDefault(rate)
                }
                .orEmpty()
            } else "",
        )
      return ExpenseEditDraft(
        expenseId = expense.id,
        draft = draft,
        expenseDate = expense.expenseDate,
        categoryId = expense.categoryId,
        isReimbursement = expense.isReimbursement,
        notes = expense.notes,
        documents = expense.documents.toList(),
        recurrenceRule = expense.recurrenceRule ?: ExpenseRecurrenceRule.NONE,
        preservedConversion =
          if (expense.originalCurrency != null && groupCurrencyCode == null) {
            PreservedConversion(
              amount = expense.amount,
              originalAmount = expense.originalAmount,
              originalCurrency = expense.originalCurrency,
              conversionRate = expense.conversionRate,
              amountText = draft.amountText,
              originalAmountText = draft.originalAmountText,
              originalCurrencyCode = draft.originalCurrencyCode,
              conversionRateText = draft.conversionRateText,
            )
          } else null,
      )
    }

    private fun decimalText(minorUnits: Long, digits: Int, locale: Locale): String =
      localizedDecimalText(BigDecimal.valueOf(minorUnits).movePointLeft(digits), locale)

    private fun localizedDecimalText(value: BigDecimal, locale: Locale): String {
      val plain = value.stripTrailingZeros().toPlainString()
      val separator = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
      return if (separator == '.') plain else plain.replace('.', separator)
    }
  }
}

private fun ExpenseSplitMode.toDomain(): SplitMode =
  when (this) {
    ExpenseSplitMode.EVENLY -> SplitMode.EVENLY
    ExpenseSplitMode.BY_SHARES -> SplitMode.BY_SHARES
    ExpenseSplitMode.BY_PERCENTAGE -> SplitMode.BY_PERCENTAGE
    ExpenseSplitMode.BY_AMOUNT -> SplitMode.BY_AMOUNT
  }

private fun SplitMode.toTransport(): ExpenseSplitMode =
  when (this) {
    SplitMode.EVENLY -> ExpenseSplitMode.EVENLY
    SplitMode.BY_SHARES -> ExpenseSplitMode.BY_SHARES
    SplitMode.BY_PERCENTAGE -> ExpenseSplitMode.BY_PERCENTAGE
    SplitMode.BY_AMOUNT -> ExpenseSplitMode.BY_AMOUNT
  }
