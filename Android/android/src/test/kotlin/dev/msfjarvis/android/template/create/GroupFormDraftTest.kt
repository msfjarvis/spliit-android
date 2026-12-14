/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupFormDraftTest {
  @Test
  fun newGroupUsesDeviceCurrency() {
    val french = newGroupDraft(java.util.Locale.FRANCE)
    assertEquals("EUR", french.currencyCode)
    assertEquals("€", french.currency)
    assertEquals("JPY", newGroupDraft(java.util.Locale.JAPAN).currencyCode)
  }

  @Test
  fun validDraftProducesTrimmedValuesAndEmptyCodeForCustomCurrency() {
    val draft =
      GroupFormDraft(
        name = "  Flat 3B  ",
        currency = " $ ",
        information = "  Housemates  ",
        participants =
          mutableListOf(
            ParticipantDraft(id = "one", name = "  Dana "),
            ParticipantDraft(id = "two", name = "Eli"),
          ),
      )

    assertTrue(draft.isValid)
    assertEquals(
      GroupFormValues(
        name = "Flat 3B",
        information = "Housemates",
        currency = "$",
        currencyCode = "",
        participants =
          listOf(
            GroupFormValues.ParticipantValue(name = "Dana"),
            GroupFormValues.ParticipantValue(name = "Eli"),
          ),
      ),
      draft.formValues(),
    )
  }

  @Test
  fun reportsFieldAndLaterDuplicateParticipantProblems() {
    val duplicateId = "later"
    val draft =
      GroupFormDraft(
        name = "x",
        currency = "123456",
        currencyCode = "EURO",
        participants =
          mutableListOf(
            ParticipantDraft(id = "first", name = "Dana"),
            ParticipantDraft(id = duplicateId, name = " Dana "),
          ),
      )

    assertFalse(draft.isValid)
    assertEquals(
      listOf(
        GroupFormDraft.Problem.NameTooShort,
        GroupFormDraft.Problem.CurrencyTooLong,
        GroupFormDraft.Problem.CurrencyCodeInvalid,
        GroupFormDraft.Problem.DuplicateParticipantName(duplicateId),
      ),
      draft.problems,
    )
  }

  @Test
  fun missingCurrencyIsReportedAfterTrimming() {
    val draft = GroupFormDraft(name = "Valid group", currency = "  ")

    assertEquals(listOf(GroupFormDraft.Problem.CurrencyMissing), draft.problems)
  }

  @Test
  fun customSymbolTreatsWhitespaceOnlyCurrencyCodeAsAbsent() {
    val draft = GroupFormDraft(currencyCode = "  ")

    assertTrue(draft.usesCustomSymbol)
    draft.useCurrency(symbol = "€", code = "EUR")
    assertFalse(draft.usesCustomSymbol)
    draft.useCustomSymbol()
    assertTrue(draft.usesCustomSymbol)
  }
}
