/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.edit

import app.spliit.domain.SplitMode
import dev.msfjarvis.android.template.detail.GroupParticipant
import dev.msfjarvis.android.template.expense.transport.ExpenseCategory
import dev.msfjarvis.android.template.expense.transport.ExpenseDetails
import dev.msfjarvis.android.template.expense.transport.ExpenseDocument
import dev.msfjarvis.android.template.expense.transport.ExpensePaidFor
import dev.msfjarvis.android.template.expense.transport.ExpenseParticipant
import dev.msfjarvis.android.template.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.android.template.expense.transport.ExpenseSplitMode
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseEditDraftTest {
  private val participants = listOf(GroupParticipant("p1", "Ada"), GroupParticipant("p2", "Lin"))

  @Test
  fun convertsExistingExpenseAndRetainsItsServerOwnedFields() {
    val edit = ExpenseEditDraft.from(expense(), participants, "JPY", Locale.US)
    val draft = edit.draft

    assertEquals("expense-server-id", edit.expenseId)
    assertEquals("2025-01-02T03:04:05.000Z", edit.expenseDate)
    assertEquals(27, edit.categoryId)
    assertEquals("Lunch notes", edit.notes)
    assertEquals("server-document-id", edit.documents.single().id)
    assertEquals(ExpenseRecurrenceRule.MONTHLY, edit.recurrenceRule)
    assertEquals("6540", draft.amountText)
    assertEquals(6_540L, draft.amountMinorUnits)
    assertEquals("40", draft.originalAmountText)
    assertEquals("163.5", draft.conversionRateText)
    assertEquals(SplitMode.BY_SHARES, draft.splitMode)
    assertEquals("payer-id", draft.paidById)
    assertEquals(listOf(true, false), draft.participants.map { it.isIncluded })
    assertEquals("1.25", draft.participants.first().valueText)

    val values = edit.formValues()
    assertEquals(6_540L, values.amount)
    assertEquals(4_000L, values.originalAmount)
    assertEquals("EUR", values.originalCurrency)
    assertEquals("163.5", values.conversionRate)
    assertEquals("Lunch notes", values.notes)
    assertEquals("server-document-id", values.documents.single().id)
    assertEquals("2025-01-02T03:04:05.000Z", values.expenseDate)
    assertEquals(27, values.category)
    assertEquals(ExpenseRecurrenceRule.MONTHLY, values.recurrenceRule)
  }

  @Test
  fun clearingNotesSendsAnExplicitEmptyString() {
    val edit = ExpenseEditDraft.from(expense(), participants, "JPY", Locale.US).copy(notes = "  ")
    assertEquals("", edit.formValues().toJsonObject().getValue("notes").jsonPrimitive.content)
  }

  @Test
  fun convertedEditKeepsEurAndJpyOnTheirOwnScalesWhenSavedUntouched() {
    val expense =
      expense()
        .copy(
          amount = 6_540,
          originalAmount = 4_000,
          originalCurrency = "EUR",
          conversionRate = "163.5",
        )
    val edit = ExpenseEditDraft.from(expense, participants, "JPY", Locale.US)

    assertEquals("6540", edit.draft.amountText)
    assertEquals("40", edit.draft.originalAmountText)
    assertEquals("163.5", edit.draft.conversionRateText)
    assertEquals(6_540L, edit.draft.amountMinorUnits)

    val values = edit.formValues()
    assertEquals(6_540L, values.amount)
    assertEquals(4_000L, values.originalAmount)
    assertEquals("EUR", values.originalCurrency)
    assertEquals("163.5", values.conversionRate)
  }

  @Test
  fun convertedEditKeepsJpyAndKwdOnTheirOwnScalesWhenSavedUntouched() {
    val expense =
      expense()
        .copy(
          amount = 2_500,
          originalAmount = 1_250,
          originalCurrency = "JPY",
          conversionRate = "0.002",
        )
    val edit = ExpenseEditDraft.from(expense, participants, "KWD", Locale.US)

    assertEquals("2.5", edit.draft.amountText)
    assertEquals("1250", edit.draft.originalAmountText)
    assertEquals("0.002", edit.draft.conversionRateText)
    assertEquals(2_500L, edit.draft.amountMinorUnits)

    val values = edit.formValues()
    assertEquals(2_500L, values.amount)
    assertEquals(1_250L, values.originalAmount)
    assertEquals("JPY", values.originalCurrency)
    assertEquals("0.002", values.conversionRate)
  }

  @Test
  fun nonCurrencyEditsPreserveConvertedValuesWhenGroupHasNoIsoCurrency() {
    val loaded =
      ExpenseEditDraft.from(
        expense().copy(amount = 3_697, originalAmount = 4_000, conversionRate = "0.9241"),
        participants,
        groupCurrencyCode = null,
        locale = Locale.US,
      )
    val edit =
      loaded.copy(
        draft = loaded.draft.copy(title = "Updated dinner"),
        categoryId = 31,
        notes = "Updated notes",
      )

    assertEquals("36.97", edit.draft.amountText)
    assertEquals("40", edit.draft.originalAmountText)
    assertEquals("0.9241", edit.draft.conversionRateText)

    val values = edit.formValues()
    assertEquals(3_697L, values.amount)
    assertEquals(4_000L, values.originalAmount)
    assertEquals("EUR", values.originalCurrency)
    assertEquals("0.9241", values.conversionRate)
    assertEquals("Updated dinner", values.title)
    assertEquals(31, values.category)
    assertEquals("Updated notes", values.notes)
  }

  @Test
  fun explicitlyClearingConversionCurrencyClearsMetadataForGroupWithoutIsoCurrency() {
    val loaded =
      ExpenseEditDraft.from(
        expense().copy(amount = 3_697, originalAmount = 4_000, conversionRate = "0.9241"),
        participants,
        groupCurrencyCode = null,
        locale = Locale.US,
      )
    val edit = loaded.copy(draft = loaded.draft.copy(originalCurrencyCode = null))

    val values = edit.formValues()
    assertEquals(3_697L, values.amount)
    val json = values.toJsonObject()
    assertEquals("null", json.getValue("originalCurrency").toString())
    assertFalse(json.containsKey("originalAmount"))
    assertFalse(json.containsKey("conversionRate"))
  }

  @Test
  fun convertedEditUsesFrenchDecimalSeparatorButSavesCanonicalRate() {
    val expense =
      expense()
        .copy(
          amount = 6_622,
          originalAmount = 4_050,
          originalCurrency = "EUR",
          conversionRate = "163.5",
        )
    val edit = ExpenseEditDraft.from(expense, participants, "JPY", Locale.FRANCE)

    assertEquals("40,5", edit.draft.originalAmountText)
    assertEquals("163,5", edit.draft.conversionRateText)
    assertEquals(6_622L, edit.draft.amountMinorUnits)

    val values = edit.formValues()
    assertEquals(6_622L, values.amount)
    assertEquals(4_050L, values.originalAmount)
    assertEquals("163.5", values.conversionRate)
  }

  @Test
  fun usesGroupCurrencyPrecisionForAmountsAndRawMinorUnitsForByAmountShares() {
    val expense =
      expense()
        .copy(
          amount = 1_234,
          originalCurrency = null,
          originalAmount = null,
          conversionRate = null,
          splitMode = ExpenseSplitMode.BY_AMOUNT,
          paidFor = listOf(ExpensePaidFor("p1", 600), ExpensePaidFor("p2", 634)),
        )
    val edit = ExpenseEditDraft.from(expense, participants, "JPY", Locale.US)

    assertEquals("1234", edit.draft.amountText)
    assertEquals("600", edit.draft.participants[0].valueText)
    assertEquals("634", edit.draft.participants[1].valueText)
    val values = edit.formValues()
    assertEquals(listOf(600L, 634L), values.paidFor.map { it.shares })
    val json = Json.parseToJsonElement(values.toJsonObject().toString()).jsonObject
    assertTrue(json.getValue("originalCurrency").toString() == "null")
    assertFalse(json.containsKey("originalAmount"))
    assertFalse(json.containsKey("conversionRate"))
  }

  @Test
  fun clearsOptionalNotesAndConversionButKeepsDocumentsAndExpenseId() {
    val edit =
      ExpenseEditDraft.from(
        expense()
          .copy(
            originalCurrency = null,
            originalAmount = 4_000,
            conversionRate = "163.5",
            notes = "  ",
          ),
        participants,
        "JPY",
        Locale.US,
      )
    val values = edit.formValues()

    assertEquals("", values.notes)
    assertEquals("null", values.toJsonObject().getValue("originalCurrency").toString())
    assertEquals("server-document-id", values.documents.single().id)
    assertEquals("expense-server-id", edit.expenseId)
  }

  private fun expense() =
    ExpenseDetails(
      id = "expense-server-id",
      groupId = "group-id",
      title = " Dinner ",
      amount = 6_540,
      categoryId = 27,
      category = ExpenseCategory(27, "food", "Lunch"),
      expenseDate = "2025-01-02T03:04:05.000Z",
      createdAt = "2025-01-02T03:04:05.000Z",
      paidById = "payer-id",
      paidBy = ExpenseParticipant("payer-id", "Ada"),
      paidFor = listOf(ExpensePaidFor("p1", 125)),
      isReimbursement = false,
      splitMode = ExpenseSplitMode.BY_SHARES,
      notes = "Lunch notes",
      documents =
        listOf(ExpenseDocument("server-document-id", "https://files.example/doc", 640, 480)),
      recurrenceRule = ExpenseRecurrenceRule.MONTHLY,
      originalAmount = 4_000,
      originalCurrency = "EUR",
      conversionRate = "163.5",
    )
}
