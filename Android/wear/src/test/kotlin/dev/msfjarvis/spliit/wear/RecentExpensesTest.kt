/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class RecentExpensesTest {
  @Test
  fun sortsByExpenseDateThenCreationDateAndLimitsResults() {
    val expenses =
      listOf(
        expense("older-entry", "2025-01-01", "2025-01-05T10:00:00Z"),
        expense("newer-created", "2025-01-03", "2025-01-03T12:00:00Z"),
        expense("same-day-old", "2025-01-03", "2025-01-03T09:00:00Z"),
        expense("same-day-new", "2025-01-03", "2025-01-03T11:00:00Z"),
        expense("newest-date", "2025-01-04", "2025-01-04T08:00:00Z"),
      )

    assertEquals(
      listOf("newest-date", "newer-created", "same-day-new", "same-day-old"),
      recentExpenses(expenses).map { it.id },
    )
  }

  @Test
  fun decodesTheServerExpensesListShape() {
    val response =
      Json.parseToJsonElement(
          """[{"id":"expense-1","title":"Dinner","amount":4250,"expenseDate":"2025-01-04T00:00:00.000Z","createdAt":"2025-01-04T12:00:00.000Z","isReimbursement":false,"paidBy":{"id":"p1","name":"Alex"}}]"""
        )
        .jsonArray

    val expense = decodeRecentExpenses(response).single()
    assertEquals("Dinner", expense.title)
    assertEquals(4250L, expense.amount)
    assertEquals("Alex", expense.payer)
    assertFalse(expense.isReimbursement)
  }

  @Test
  fun emptyListStaysEmpty() {
    assertEquals(emptyList<RecentExpense>(), recentExpenses(emptyList()))
  }

  private fun expense(id: String, expenseDate: String, createdAt: String) =
    RecentExpense(
      id = id,
      title = id,
      amount = 100,
      expenseDate = expenseDate,
      createdAt = createdAt,
      payer = "A participant",
      isReimbursement = false,
    )
}
