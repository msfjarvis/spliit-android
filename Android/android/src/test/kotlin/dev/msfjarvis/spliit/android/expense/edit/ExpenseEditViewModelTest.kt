/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.edit

import dev.msfjarvis.spliit.android.categories.ExpenseCategory
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryInference
import dev.msfjarvis.spliit.android.detail.GroupDetail
import dev.msfjarvis.spliit.android.detail.GroupParticipant
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptScan
import dev.msfjarvis.spliit.android.expense.transport.ExpenseCategory as TransportCategory
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDetails
import dev.msfjarvis.spliit.android.expense.transport.ExpensePaidFor
import dev.msfjarvis.spliit.android.expense.transport.ExpenseParticipant
import dev.msfjarvis.spliit.android.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.spliit.android.expense.transport.ExpenseSplitMode
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ExpenseEditViewModelTest {
  @Test
  fun `receipt fills title amount date and category without inference`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      var inferenceCalls = 0
      val viewModel = viewModel { _, _ ->
        inferenceCalls++
        13
      }
      viewModel.updateCategories(sampleCategories)

      viewModel.applyReceipt(
        ReceiptScan(
          title = "Cafe lunch",
          total = BigDecimal("12.50"),
          date = LocalDate.of(2025, 3, 14),
          categoryId = 12,
        )
      )
      advanceUntilIdle()

      val state = viewModel.state.value
      assertEquals("Cafe lunch", state.edit.draft.title)
      assertEquals("12.5", state.edit.draft.amountText)
      assertEquals(LocalDate.of(2025, 3, 14), state.date)
      assertEquals(12, state.edit.categoryId)
      assertEquals(0, inferenceCalls)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `receipt without a parsed category infers one from the scanned title`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val requested = mutableListOf<String>()
      val viewModel = viewModel { title, _ ->
        requested += title
        13
      }
      viewModel.updateCategories(sampleCategories)

      viewModel.applyReceipt(ReceiptScan(title = "Supermarket"))
      advanceUntilIdle()

      assertEquals(listOf("Supermarket"), requested)
      assertEquals(13, viewModel.state.value.edit.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `receipt inference waits for categories to load`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val requested = mutableListOf<String>()
      val viewModel = viewModel { title, _ ->
        requested += title
        13
      }

      viewModel.applyReceipt(ReceiptScan(title = "Supermarket"))
      advanceUntilIdle()
      assertTrue(requested.isEmpty())
      assertEquals(27, viewModel.state.value.edit.categoryId)

      viewModel.updateCategories(sampleCategories)
      advanceUntilIdle()

      assertEquals(listOf("Supermarket"), requested)
      assertEquals(13, viewModel.state.value.edit.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  private fun viewModel(suggest: suspend (String, List<ExpenseCategory>) -> Int?) =
    ExpenseEditViewModel(
      instance = "https://example.com",
      group = group,
      expense = expense,
      actorId = null,
      categoryInferenceFactory = { ExpenseCategoryInference(suggest) },
    )

  private companion object {
    val sampleCategories =
      listOf(ExpenseCategory(1, "Food", "Restaurant"), ExpenseCategory(2, "Travel", "Taxi"))

    val group =
      GroupDetail(
        id = "group-id",
        name = "Group",
        currency = "$",
        currencyCode = "USD",
        createdAt = "2025-01-01T00:00:00.000Z",
        participants = listOf(GroupParticipant("p1", "Ada"), GroupParticipant("p2", "Lin")),
      )

    val expense =
      ExpenseDetails(
        id = "expense-id",
        groupId = "group-id",
        title = "Dinner",
        amount = 1_000,
        categoryId = 27,
        category = TransportCategory(27, "food", "Dinner"),
        expenseDate = "2025-01-01T00:00:00.000Z",
        createdAt = "2025-01-01T00:00:00.000Z",
        paidById = "p1",
        paidBy = ExpenseParticipant("p1", "Ada"),
        paidFor = listOf(ExpensePaidFor("p1", 100)),
        isReimbursement = false,
        splitMode = ExpenseSplitMode.EVENLY,
        recurrenceRule = ExpenseRecurrenceRule.NONE,
      )
  }
}
