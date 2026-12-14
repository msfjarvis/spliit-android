/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.transport

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseTransportTest {
  @Test
  fun `decodes recorded expense details response with superjson dates`() {
    val body = checkNotNull(javaClass.getResource("/fixtures/expenses-get.json")).readText()
    val expense = SpliitExpenseEndpoints.decodeExpense(body)
    assertEquals("Tvv0Q2vW7jJCLhVOVg5Ov", expense.id)
    assertEquals("2026-08-28T00:00:00.000Z", expense.expenseDate)
    assertEquals(3, expense.paidFor.size)
    assertEquals(ExpenseSplitMode.EVENLY, expense.splitMode)
  }

  @Test
  fun `expense conversion rate decodes numbers and decimal strings`() {
    val fixture = checkNotNull(javaClass.getResource("/fixtures/expenses-get.json")).readText()
    val numeric = fixture.replace("\"conversionRate\":null", "\"conversionRate\":0.9241")
    val string = fixture.replace("\"conversionRate\":null", "\"conversionRate\":\"0.9241\"")
    assertEquals("0.9241", SpliitExpenseEndpoints.decodeExpense(numeric).conversionRate)
    assertEquals("0.9241", SpliitExpenseEndpoints.decodeExpense(string).conversionRate)
  }

  @Test
  fun `create response decodes the exact server expenseId shape`() {
    val response =
      SpliitExpenseEndpoints.decodeCreatedExpense(
        """{"result":{"data":{"json":{"expenseId":"server-minted-id"}}}}"""
      )

    assertEquals("server-minted-id", response.expenseId)
  }

  @Test
  fun `create uses superjson date annotation and omits nil acting participant and id`() {
    val input =
      Json.parseToJsonElement(SpliitExpenseEndpoints.createInput("g", values())).jsonObject
    val json = input.getValue("json").jsonObject
    assertFalse(json.containsKey("participantId"))
    assertFalse(json.containsKey("expenseId"))
    assertEquals(
      "2026-08-28T00:00:00.000Z",
      json.getValue("expenseFormValues").jsonObject.getValue("expenseDate").toString().trim('"'),
    )
    assertEquals(
      "Date",
      input
        .getValue("meta")
        .jsonObject
        .getValue("values")
        .jsonObject
        .getValue("expenseFormValues.expenseDate")
        .toString()
        .trim('[', ']', '"'),
    )
  }

  @Test
  fun `create attributes the mutation to the selected participant`() {
    val input =
      Json.parseToJsonElement(
          SpliitExpenseEndpoints.createInput(
            "g",
            values(),
            participantId = "actor-id",
            expenseId = "expense-id",
          )
        )
        .jsonObject
        .getValue("json")
        .jsonObject

    assertEquals("actor-id", input.getValue("participantId").toString().trim('"'))
    assertEquals("expense-id", input.getValue("expenseId").toString().trim('"'))
  }

  @Test
  fun `create sends documents and decimal conversion rate as an unquoted number`() {
    val values =
      values()
        .copy(
          documents =
            listOf(ExpenseDocument("doc1", "https://bucket.example/receipt.jpg", 640, 480)),
          originalAmount = 4000,
          originalCurrency = "USD",
          conversionRate = "0.9241",
        )
    val form =
      Json.parseToJsonElement(SpliitExpenseEndpoints.createInput("g", values))
        .jsonObject
        .getValue("json")
        .jsonObject
        .getValue("expenseFormValues")
        .jsonObject

    assertEquals(
      "[{\"id\":\"doc1\",\"url\":\"https://bucket.example/receipt.jpg\",\"width\":640,\"height\":480}]",
      form.getValue("documents").toString(),
    )
    assertEquals("4000", form.getValue("originalAmount").toString())
    assertEquals("\"USD\"", form.getValue("originalCurrency").toString())
    assertEquals("0.9241", form.getValue("conversionRate").toString())
  }

  @Test
  fun `update carries actor and currency clearing null with other conversion values omitted`() {
    val input =
      Json.parseToJsonElement(
          SpliitExpenseEndpoints.updateInput("g", "e", values(), participantId = "actor")
        )
        .jsonObject
        .getValue("json")
        .jsonObject
    assertEquals("actor", input.getValue("participantId").toString().trim('"'))
    val values = input.getValue("expenseFormValues").jsonObject
    assertTrue(values.getValue("originalCurrency").toString() == "null")
    assertFalse(values.containsKey("originalAmount"))
    assertFalse(values.containsKey("conversionRate"))
  }

  private fun values() =
    ExpenseFormValues(
      title = "Taxi",
      expenseDate = "2026-08-28T00:00:00.000Z",
      amount = 4250,
      category = 0,
      paidBy = "payer",
      paidFor = listOf(ExpenseFormValues.PaidFor("payer", 100)),
      splitMode = ExpenseSplitMode.EVENLY,
      saveDefaultSplittingOptions = false,
      isReimbursement = false,
      documents = emptyList(),
      recurrenceRule = ExpenseRecurrenceRule.NONE,
    )
}
