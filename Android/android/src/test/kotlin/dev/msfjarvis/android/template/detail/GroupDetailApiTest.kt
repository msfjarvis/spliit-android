/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.detail

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupDetailApiTest {
  private val api = GroupDetailApi("https://spliit.example.test")

  @Test
  fun decodesRecordedServerFixtures() {
    val group =
      api.decodeGroupDetailsResponse(
        checkNotNull(javaClass.getResource("/fixtures/groups-get-details.json")).readText()
      )
    val expenses =
      api.decodeExpensesListResponse(
        checkNotNull(javaClass.getResource("/fixtures/expenses-list.json")).readText()
      )
    assertTrue(group.group.name.isNotEmpty())
    assertTrue(expenses.expenses.isNotEmpty())
  }

  @Test
  fun decodesGroupDetailsProcedureResponse() {
    val response =
      api.decodeGroupDetailsResponse(
        """{"result":{"data":{"json":{"group":{"id":"group-id","name":"Weekend in Lisbon","information":"Shared costs","currency":"€","currencyCode":"EUR","createdAt":"2026-08-29T13:12:42.614Z","participants":[{"id":"ana","name":"Ana","groupId":"group-id"},{"id":"bruno","name":"Bruno","groupId":"group-id"}]},"participantsWithExpenses":["ana"]},"meta":{"values":{"group.createdAt":["Date"]},"v":1}}}}"""
      )

    assertEquals("Weekend in Lisbon", response.group.name)
    assertEquals("EUR", response.group.currencyCode)
    assertEquals(listOf("Ana", "Bruno"), response.group.participants.map { it.name })
    assertEquals(listOf("ana"), response.participantsWithExpenses)
  }

  @Test
  fun decodesExpenseRowsAndListPagination() {
    val response =
      api.decodeExpensesListResponse(
        """{"result":{"data":{"json":{"expenses":[{"amount":4250,"category":{"id":0,"grouping":"Uncategorized","name":"General"},"createdAt":"2026-08-29T13:12:42.629Z","expenseDate":"2026-08-28T00:00:00.000Z","id":"expense-1","isReimbursement":false,"paidBy":{"id":"ana","name":"Ana"},"paidFor":[{"participant":{"id":"ana","name":"Ana"},"shares":100}],"splitMode":"EVENLY","recurrenceRule":"NONE","title":"Airport taxi","_count":{"documents":2}},{"amount":1200,"category":null,"createdAt":"2026-08-29T13:12:42.629Z","expenseDate":"2026-08-27T00:00:00.000Z","id":"expense-2","isReimbursement":true,"paidBy":{"id":"bruno","name":"Bruno"},"paidFor":[],"splitMode":"BY_AMOUNT","title":"Settle up"}],"hasMore":true,"nextCursor":20},"meta":{"values":{"expenses.0.createdAt":["Date"],"expenses.0.expenseDate":["Date"]},"v":1}}}}"""
      )

    assertEquals(2, response.expenses.size)
    val taxi = response.expenses.first()
    assertEquals("Airport taxi", taxi.title)
    assertEquals(4250L, taxi.amount)
    assertEquals("Ana", taxi.paidBy.name)
    assertEquals("General", taxi.category?.name)
    assertEquals(2, taxi.documentCount)
    assertTrue(response.hasMore)
    assertEquals(20, response.nextCursor)
    assertTrue(response.expenses.last().isReimbursement)
    assertEquals(null, response.expenses.last().category)
    assertFalse(response.expenses.last().paidFor.isNotEmpty())
  }

  @Test
  fun decodesMissingDocumentCountAsZero() {
    val response =
      api.decodeExpensesListResponse(
        """{"result":{"data":{"json":{"expenses":[{"amount":100,"createdAt":"2026-08-29T13:12:42.629Z","expenseDate":"2026-08-28T00:00:00.000Z","id":"expense-1","isReimbursement":false,"paidBy":{"id":"ana","name":"Ana"},"paidFor":[],"splitMode":"EVENLY","title":"Coffee"}],"hasMore":false,"nextCursor":20}}}}"""
      )

    assertEquals(0, response.expenses.single().documentCount)
  }
}
