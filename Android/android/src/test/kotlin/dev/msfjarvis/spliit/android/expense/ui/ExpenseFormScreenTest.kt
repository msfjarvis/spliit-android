/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.ui

import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormProblem
import dev.msfjarvis.spliit.android.domain.expense.ParticipantShareDraft
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

class ExpenseFormScreenTest {
  @Test
  fun submitWaitsForReceiptScanAndDocumentUpload() {
    assertEquals(false, canSubmitExpense(uploadPending = false, receiptScanPending = true))
    assertEquals(false, canSubmitExpense(uploadPending = true, receiptScanPending = false))
    assertEquals(false, canSubmitExpense(uploadPending = true, receiptScanPending = true))
    assertEquals(true, canSubmitExpense(uploadPending = false, receiptScanPending = false))
  }

  @Test
  fun validationProblemsAreAssociatedWithTheirEditableAmountFields() {
    assertEquals(true, isAmountProblem(ExpenseFormProblem.AmountMissing))
    assertEquals(true, isAmountProblem(ExpenseFormProblem.AmountNotANumber))
    assertEquals(true, isAmountProblem(ExpenseFormProblem.AmountZero))
    assertEquals(true, isAmountProblem(ExpenseFormProblem.AmountTooLarge))
    assertEquals(false, isAmountProblem(ExpenseFormProblem.OriginalAmountMissing))

    assertEquals(true, isOriginalAmountProblem(ExpenseFormProblem.OriginalAmountMissing))
    assertEquals(true, isOriginalAmountProblem(ExpenseFormProblem.OriginalAmountNotANumber))
    assertEquals(true, isOriginalAmountProblem(ExpenseFormProblem.OriginalAmountZero))
    assertEquals(true, isOriginalAmountProblem(ExpenseFormProblem.OriginalAmountTooLarge))
    assertEquals(false, isOriginalAmountProblem(ExpenseFormProblem.AmountMissing))

    assertEquals(true, isConversionRateProblem(ExpenseFormProblem.ConversionRateMissing))
    assertEquals(true, isConversionRateProblem(ExpenseFormProblem.ConversionRateNotANumber))
    assertEquals(true, isConversionRateProblem(ExpenseFormProblem.ConversionRateNotPositive))
    assertEquals(false, isConversionRateProblem(ExpenseFormProblem.AmountMissing))
  }

  @Test
  fun convertedAmountProblemsWaitUntilBothSourceFieldsAreValid() {
    assertEquals(
      false,
      shouldShowAmountProblem(
        conversionRequired = true,
        originalAmountProblem = ExpenseFormProblem.OriginalAmountZero,
        conversionRateProblem = null,
      ),
    )
    assertEquals(
      false,
      shouldShowAmountProblem(
        conversionRequired = true,
        originalAmountProblem = null,
        conversionRateProblem = ExpenseFormProblem.ConversionRateNotPositive,
      ),
    )
    assertEquals(
      true,
      shouldShowAmountProblem(
        conversionRequired = true,
        originalAmountProblem = null,
        conversionRateProblem = null,
      ),
    )
    assertEquals(
      true,
      shouldShowAmountProblem(
        conversionRequired = false,
        originalAmountProblem = null,
        conversionRateProblem = null,
      ),
    )
  }

  @Test
  fun participantUpdateIsImmutableAndPreservesOtherRows() {
    val original = draft()
    val changed =
      original.updateParticipant(original.participants[0].copy(isIncluded = false, valueText = "3"))

    assertNotSame(original, changed)
    assertEquals(true, original.participants[0].isIncluded)
    assertEquals(false, changed.participants[0].isIncluded)
    assertEquals("3", changed.participants[0].valueText)
    assertEquals(original.participants[1], changed.participants[1])
  }

  @Test
  fun selectAllOperationChangesMembershipButKeepsShareEntries() {
    val original = draft()
    val deselected = original.setParticipantsIncluded(false)
    val selectedAgain = deselected.setParticipantsIncluded(true)

    assertEquals(listOf(false, false), deselected.participants.map { it.isIncluded })
    assertEquals(listOf("2", "5"), deselected.participants.map { it.valueText })
    assertEquals(listOf(true, true), selectedAgain.participants.map { it.isIncluded })
  }

  private fun draft() =
    ExpenseFormDraft(
      splitMode = SplitMode.BY_SHARES,
      participants =
        listOf(
          ParticipantShareDraft(id = "a", name = "Ada", isIncluded = true, valueText = "2"),
          ParticipantShareDraft(id = "b", name = "Bea", isIncluded = true, valueText = "5"),
        ),
    )
}
