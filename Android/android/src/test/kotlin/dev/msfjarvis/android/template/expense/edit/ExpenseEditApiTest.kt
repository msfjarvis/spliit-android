/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.edit

import dev.msfjarvis.android.template.expense.transport.ExpenseFormValues
import dev.msfjarvis.android.template.expense.transport.ExpenseRecurrenceRule
import dev.msfjarvis.android.template.expense.transport.ExpenseSplitMode
import dev.msfjarvis.android.template.expense.transport.SpliitExpenseEndpoints
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseEditApiTest {
  @Test
  fun updateMutationIncludesExpenseActorAndUnmodifiedDocumentId() {
    val values =
      ExpenseFormValues(
        title = "Updated title",
        expenseDate = "2025-01-02T03:04:05.000Z",
        amount = 1_200,
        category = 0,
        paidBy = "payer",
        paidFor = listOf(ExpenseFormValues.PaidFor("participant", 100)),
        splitMode = ExpenseSplitMode.EVENLY,
        saveDefaultSplittingOptions = false,
        isReimbursement = false,
        documents =
          listOf(
            dev.msfjarvis.android.template.expense.transport.ExpenseDocument(
              "existing-document-id",
              "https://files.example/doc",
              640,
              480,
            )
          ),
        notes = "kept note",
        recurrenceRule = ExpenseRecurrenceRule.NONE,
      )
    val root =
      Json.parseToJsonElement(
          SpliitExpenseEndpoints.updateInput("group-id", "existing-expense-id", values, "actor-id")
        )
        .jsonObject
    val input = root.getValue("json").jsonObject

    assertEquals("group-id", input.getValue("groupId").jsonPrimitive.content)
    assertEquals("existing-expense-id", input.getValue("expenseId").jsonPrimitive.content)
    assertEquals("actor-id", input.getValue("participantId").jsonPrimitive.content)
    val formValues = input.getValue("expenseFormValues").jsonObject
    assertEquals(
      "existing-document-id",
      formValues
        .getValue("documents")
        .jsonArray
        .single()
        .jsonObject
        .getValue("id")
        .jsonPrimitive
        .content,
    )
    assertEquals("kept note", formValues.getValue("notes").jsonPrimitive.content)
    assertTrue(root.containsKey("meta"))
  }

  @Test
  fun updateResponseRetainsTheServerReturnedExpenseId() {
    val response = """{"result":{"data":{"json":{"expenseId":"server-canonical-id"}}}}"""

    assertEquals(
      "server-canonical-id",
      SpliitExpenseEndpoints.decodeCreatedExpense(response).expenseId,
    )
  }

  @Test
  fun endpointTargetsUpdateProcedureRatherThanCreate() {
    assertEquals("groups.expenses.update", SpliitExpenseEndpoints.UPDATE_EXPENSE)
    assertFalse(SpliitExpenseEndpoints.UPDATE_EXPENSE == SpliitExpenseEndpoints.CREATE_EXPENSE)
  }
}
