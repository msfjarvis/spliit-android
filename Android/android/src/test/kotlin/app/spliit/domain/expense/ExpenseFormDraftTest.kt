/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package app.spliit.domain.expense

import app.spliit.domain.SplitMode
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseFormDraftTest {
  @Test
  fun amountUsesGroupCurrencyPrecision() {
    assertEquals(1_234L, draft(amountText = "1234", minorUnitDigits = 0).amountMinorUnits)
    assertEquals(123_400L, draft(amountText = "1234", minorUnitDigits = 2).amountMinorUnits)
    assertEquals(1_234_000L, draft(amountText = "1234", minorUnitDigits = 3).amountMinorUnits)
  }

  @Test
  fun localeDecimalInputConvertsToMinorUnitsWithHalfUpRounding() {
    val french = draft(amountText = "12,345", minorUnitDigits = 2, locale = Locale.FRANCE)
    assertEquals(1_235L, french.amountMinorUnits)
    assertEquals(1_234L, draft(amountText = "12.34", minorUnitDigits = 2).amountMinorUnits)
    assertNull(draft(amountText = "12,34", locale = Locale.US).amountMinorUnits)
  }

  @Test
  fun sharesRemainHundredthsExceptByAmount() {
    val participant = ParticipantShareDraft("p1", "Ada", true, "1.25")
    assertEquals(
      125L,
      draft(splitMode = SplitMode.BY_SHARES, minorUnitDigits = 0).shareValue(participant),
    )
    assertEquals(
      125L,
      draft(splitMode = SplitMode.BY_PERCENTAGE, minorUnitDigits = 3).shareValue(participant),
    )
    assertEquals(
      1_250L,
      draft(splitMode = SplitMode.BY_AMOUNT, minorUnitDigits = 3).shareValue(participant),
    )
    assertEquals(100L, draft(splitMode = SplitMode.EVENLY).shareValue(participant))
  }

  @Test
  fun validatesTitlePayerAndSelectionAndTrimsNoInput() {
    val invalid =
      draft(
        title = "  ",
        amountText = "10",
        paidById = null,
        participants = emptyList(),
      )
    assertEquals(
      listOf(
        ExpenseFormProblem.TitleTooShort,
        ExpenseFormProblem.PayerMissing,
        ExpenseFormProblem.NoParticipantsSelected,
      ),
      invalid.problems,
    )
    assertFalse(invalid.isValid)
  }

  @Test
  fun rejectsMissingInvalidZeroAndOverLimitAmounts() {
    assertTrue(ExpenseFormProblem.AmountMissing in draft(amountText = "").problems)
    assertTrue(ExpenseFormProblem.AmountNotANumber in draft(amountText = "oops").problems)
    assertTrue(ExpenseFormProblem.AmountZero in draft(amountText = "0").problems)
    assertTrue(ExpenseFormProblem.AmountTooLarge in draft(amountText = "10000000.01").problems)
    assertFalse(ExpenseFormProblem.AmountTooLarge in draft(amountText = "10000000.00").problems)
  }

  @Test
  fun shareErrorsAndSumRulesAreParticipantSpecific() {
    val rows =
      listOf(
        ParticipantShareDraft("bad", "Bad", true, "wat"),
        ParticipantShareDraft("good", "Good", true, "25"),
      )
    val byShares = draft(amountText = "10", splitMode = SplitMode.BY_SHARES, participants = rows)
    assertEquals(
      listOf(ExpenseFormProblem.ShareNotANumber("bad")),
      byShares.problemsForParticipant("bad"),
    )
    assertTrue(byShares.problemsForParticipant("good").isEmpty())

    val percentage =
      draft(
        amountText = "10",
        splitMode = SplitMode.BY_PERCENTAGE,
        participants = listOf(ParticipantShareDraft("p", "P", true, "60")),
      )
    assertTrue(
      ExpenseFormProblem.PercentagesDoNotSumTo100(difference = 4_000) in percentage.problems
    )

    val byAmount =
      draft(
        amountText = "10.00",
        splitMode = SplitMode.BY_AMOUNT,
        participants = listOf(ParticipantShareDraft("p", "P", true, "4")),
      )
    assertTrue(ExpenseFormProblem.AmountsDoNotSumToTotal(difference = 600) in byAmount.problems)
  }

  @Test
  fun conversionUsesOriginalAndGroupCurrencyScalesSeparately() {
    val converted =
      draft(
        amountText = "ignored",
        minorUnitDigits = 0,
        groupCurrencyCode = "JPY",
        originalCurrencyCode = "EUR",
        originalAmountText = "40.00",
        conversionRateText = "163.5",
      )
    assertTrue(converted.conversionRequired)
    assertEquals(2, converted.originalMinorUnitDigits)
    assertEquals(4_000L, converted.originalAmountMinorUnits)
    assertEquals(6_540L, converted.amountMinorUnits)

    val missingRate = converted.copy(conversionRateText = "")
    assertNull(missingRate.amountMinorUnits)
    assertTrue(ExpenseFormProblem.ConversionRateMissing in missingRate.problems)
  }

  @Test
  fun currencyCodeIsTrimmedBeforeCheckingConversion() {
    assertTrue(draft(groupCurrencyCode = "USD ", originalCurrencyCode = "EUR").conversionRequired)
    assertEquals(0, ExpenseFormDraft.currencyDigits("JPY"))
    assertEquals(3, ExpenseFormDraft.currencyDigits("KWD"))
    assertEquals(2, ExpenseFormDraft.currencyDigits(null))
  }

  private fun draft(
    title: String = "Dinner",
    amountText: String = "10.00",
    paidById: String? = "payer",
    splitMode: SplitMode = SplitMode.EVENLY,
    participants: List<ParticipantShareDraft> = listOf(ParticipantShareDraft("p1", "Ada", true)),
    minorUnitDigits: Int = 2,
    locale: Locale = Locale.US,
    groupCurrencyCode: String? = null,
    originalCurrencyCode: String? = null,
    originalAmountText: String = "",
    conversionRateText: String = "",
  ) =
    ExpenseFormDraft(
      title = title,
      amountText = amountText,
      paidById = paidById,
      splitMode = splitMode,
      participants = participants,
      minorUnitDigits = minorUnitDigits,
      locale = locale,
      groupCurrencyCode = groupCurrencyCode,
      originalCurrencyCode = originalCurrencyCode,
      originalAmountText = originalAmountText,
      conversionRateText = conversionRateText,
    )
}
