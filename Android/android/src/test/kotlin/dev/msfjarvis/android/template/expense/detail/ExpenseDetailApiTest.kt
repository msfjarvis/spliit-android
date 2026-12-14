/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.detail

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseDetailApiTest {
  private val api = HttpsExpenseDetailApi("https://spliit.example.test")

  @Test
  fun decodesTheRecordedExpenseGetFixture() {
    val expense =
      api.decodeExpenseResponse(
        checkNotNull(javaClass.getResource("/fixtures/expenses-get.json")).readText()
      )

    assertEquals("Tvv0Q2vW7jJCLhVOVg5Ov", expense.id)
    assertEquals("sh__QL0eGqn-fw98LhAtW", expense.groupId)
    assertEquals("Airport taxi", expense.title)
    assertEquals(4250L, expense.amount)
    assertEquals("Ana", expense.paidBy.name)
    assertEquals("General", expense.category?.name)
    assertEquals(3, expense.paidFor.size)
    assertTrue(expense.documents.isEmpty())
  }

  @Test
  fun buildsDetailQueryWithBothIdentifiers() {
    val root = Json.parseToJsonElement(api.queryInput("group-id", "expense-id")).jsonObject
    val query = root.getValue("json").jsonObject

    assertEquals("group-id", query.getValue("groupId").jsonPrimitive.content)
    assertEquals("expense-id", query.getValue("expenseId").jsonPrimitive.content)
    assertEquals(2, query.size)
  }

  @Test
  fun buildsDeleteMutationWithActorIdForActivityAttribution() {
    val root =
      Json.parseToJsonElement(api.deleteInput("group-id", "expense-id", "participant-id"))
        .jsonObject
    val mutation = root.getValue("json").jsonObject

    assertEquals("group-id", mutation.getValue("groupId").jsonPrimitive.content)
    assertEquals("expense-id", mutation.getValue("expenseId").jsonPrimitive.content)
    assertEquals("participant-id", mutation.getValue("participantId").jsonPrimitive.content)
  }

  @Test
  fun omitsUnknownActorRatherThanSendingAnEmptyParticipantId() {
    val root = Json.parseToJsonElement(api.deleteInput("group-id", "expense-id", null)).jsonObject
    val mutation = root.getValue("json").jsonObject

    assertFalse(mutation.containsKey("participantId"))
    assertNull(mutation["participantId"])
  }
}
