/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.transport

import java.math.BigDecimal
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

@Serializable
enum class ExpenseSplitMode {
  @SerialName("EVENLY") EVENLY,
  @SerialName("BY_SHARES") BY_SHARES,
  @SerialName("BY_PERCENTAGE") BY_PERCENTAGE,
  @SerialName("BY_AMOUNT") BY_AMOUNT,
}

@Serializable
enum class ExpenseRecurrenceRule {
  @SerialName("NONE") NONE,
  @SerialName("DAILY") DAILY,
  @SerialName("WEEKLY") WEEKLY,
  @SerialName("BIWEEKLY") BIWEEKLY,
  @SerialName("MONTHLY") MONTHLY,
  @SerialName("YEARLY") YEARLY,
}

@Serializable
data class ExpenseDocument(val id: String, val url: String, val width: Int, val height: Int)

@Serializable data class ExpenseCategory(val id: Int, val grouping: String, val name: String)

@Serializable data class ExpenseParticipant(val id: String, val name: String)

@Serializable data class ExpensePaidFor(val participantId: String, val shares: Int)

/** Decoded from the recorded `groups.expenses.get` response. Dates remain ISO-8601 strings. */
@Serializable
data class ExpenseDetails(
  val id: String,
  val groupId: String,
  val title: String,
  val amount: Int,
  val categoryId: Int,
  val category: ExpenseCategory? = null,
  val expenseDate: String,
  val createdAt: String,
  val paidById: String,
  val paidBy: ExpenseParticipant,
  val paidFor: List<ExpensePaidFor>,
  val isReimbursement: Boolean,
  val splitMode: ExpenseSplitMode,
  val notes: String? = null,
  val documents: List<ExpenseDocument> = emptyList(),
  val recurrenceRule: ExpenseRecurrenceRule? = null,
  val originalAmount: Int? = null,
  val originalCurrency: String? = null,
  val conversionRate: String? = null,
)

data class ParticipantShareDraft(
  val id: String,
  val name: String,
  val included: Boolean = false,
  val valueText: String = "1",
)

/** Form state and exact wire payload semantics for create/update expense mutations. */
data class ExpenseFormDraft(
  val title: String,
  val expenseDate: Instant,
  val amount: Int,
  val categoryId: Int = 0,
  val paidById: String,
  val splitMode: ExpenseSplitMode = ExpenseSplitMode.EVENLY,
  val participants: List<ParticipantShareDraft>,
  val saveDefaultSplittingOptions: Boolean = false,
  val isReimbursement: Boolean = false,
  val documents: List<ExpenseDocument> = emptyList(),
  val notes: String? = null,
  val recurrenceRule: ExpenseRecurrenceRule = ExpenseRecurrenceRule.NONE,
  val originalAmount: Int? = null,
  val originalCurrency: String? = null,
  val conversionRate: String? = null,
) {
  fun formValues(): ExpenseFormValues {
    require(title.isNotBlank() && amount >= 0 && paidById.isNotBlank())
    val included = participants.filter { it.included }
    require(included.isNotEmpty())
    val shares = included.map { participant ->
      val value =
        participant.valueText.toBigDecimalOrNull()
          ?: throw IllegalArgumentException("Invalid share for ${participant.id}")
      val scaled =
        when (splitMode) {
          ExpenseSplitMode.BY_AMOUNT -> value
          else -> value.movePointRight(2)
        }
      require(scaled.stripTrailingZeros().scale() <= 0) {
        "Share must be representable as an integer"
      }
      ExpenseFormValues.PaidFor(participant.id, scaled.toInt())
    }
    if (splitMode == ExpenseSplitMode.BY_AMOUNT) require(shares.sumOf { it.shares } == amount)
    return ExpenseFormValues(
      title = title.trim(),
      expenseDate = DateTimeFormatter.ISO_INSTANT.format(expenseDate),
      amount = amount,
      category = categoryId,
      paidBy = paidById,
      paidFor = shares,
      splitMode = splitMode,
      saveDefaultSplittingOptions = saveDefaultSplittingOptions,
      isReimbursement = isReimbursement,
      documents = documents,
      notes = notes?.trim()?.ifEmpty { null },
      recurrenceRule = recurrenceRule,
      originalAmount = originalAmount,
      originalCurrency = originalCurrency,
      conversionRate = conversionRate,
    )
  }
}

@Serializable
data class ExpenseFormValues(
  val title: String,
  val expenseDate: String,
  val amount: Int,
  val category: Int,
  val paidBy: String,
  val paidFor: List<PaidFor>,
  val splitMode: ExpenseSplitMode,
  val saveDefaultSplittingOptions: Boolean,
  val isReimbursement: Boolean,
  val documents: List<ExpenseDocument>,
  val notes: String? = null,
  val recurrenceRule: ExpenseRecurrenceRule,
  /** Null encodes explicitly; the amount and rate are omitted when absent. */
  val originalAmount: Int? = null,
  val originalCurrency: String? = null,
  val conversionRate: String? = null,
) {
  @Serializable data class PaidFor(val participant: String, val shares: Int)

  fun toJsonObject() = buildJsonObject {
    put("title", JsonPrimitive(title))
    put("expenseDate", JsonPrimitive(expenseDate))
    put("amount", JsonPrimitive(amount))
    put("category", JsonPrimitive(category))
    put("paidBy", JsonPrimitive(paidBy))
    put(
      "paidFor",
      buildJsonArray {
        paidFor.forEach {
          add(
            buildJsonObject {
              put("participant", JsonPrimitive(it.participant))
              put("shares", JsonPrimitive(it.shares))
            }
          )
        }
      },
    )
    put("splitMode", JsonPrimitive(splitMode.name))
    put("saveDefaultSplittingOptions", JsonPrimitive(saveDefaultSplittingOptions))
    put("isReimbursement", JsonPrimitive(isReimbursement))
    put("documents", Json.encodeToJsonElement(ListSerializerExpenseDocument, documents))
    notes?.let { put("notes", JsonPrimitive(it)) }
    put("recurrenceRule", JsonPrimitive(recurrenceRule.name))
    put("originalCurrency", originalCurrency?.let(::JsonPrimitive) ?: JsonNull)
    originalAmount?.let { put("originalAmount", JsonPrimitive(it)) }
    conversionRate?.let {
      // iOS encodes Decimal as a JSON number; keep its decimal spelling without a Double
      // round-trip.
      put("conversionRate", Json.parseToJsonElement(BigDecimal(it).toPlainString()))
    }
  }
}

private val ListSerializerExpenseDocument =
  kotlinx.serialization.builtins.ListSerializer(ExpenseDocument.serializer())

object SpliitExpenseEndpoints {
  const val CREATE_EXPENSE = "groups.expenses.create"
  const val UPDATE_EXPENSE = "groups.expenses.update"

  fun createInput(
    groupId: String,
    values: ExpenseFormValues,
    participantId: String? = null,
    expenseId: String? = null,
  ): String = mutationInput {
    put("groupId", JsonPrimitive(groupId))
    put("expenseFormValues", values.toJsonObject())
    participantId?.let { put("participantId", JsonPrimitive(it)) }
    expenseId?.let { put("expenseId", JsonPrimitive(it)) }
  }

  fun updateInput(
    groupId: String,
    expenseId: String,
    values: ExpenseFormValues,
    participantId: String? = null,
  ): String = mutationInput {
    put("groupId", JsonPrimitive(groupId))
    put("expenseId", JsonPrimitive(expenseId))
    put("expenseFormValues", values.toJsonObject())
    participantId?.let { put("participantId", JsonPrimitive(it)) }
  }

  private fun mutationInput(
    input: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit
  ): String {
    val payload = buildJsonObject { input() }
    return buildJsonObject {
      put("json", payload)
      put(
        "meta",
        buildJsonObject {
          put(
            "values",
            buildJsonObject {
              put("expenseFormValues.expenseDate", buildJsonArray { add(JsonPrimitive("Date")) })
            },
          )
          put("v", JsonPrimitive(1))
        },
      )
    }
      .toString()
  }

  private val decoder = Json { ignoreUnknownKeys = true }

  fun decodeExpense(body: String): ExpenseDetails =
    decoder.decodeFromString(
      ExpenseDetails.serializer(),
      Json.parseToJsonElement(body)
        .jsonObject
        .getValue("result")
        .jsonObject
        .getValue("data")
        .jsonObject
        .getValue("json")
        .jsonObject
        .getValue("expense")
        .toString(),
    )

  @Serializable data class CreatedExpenseResponse(val expenseId: String)

  fun decodeCreatedExpense(body: String): CreatedExpenseResponse =
    decoder.decodeFromString(
      CreatedExpenseResponse.serializer(),
      Json.parseToJsonElement(body).let { root ->
        root.jsonObject
          .getValue("result")
          .jsonObject
          .getValue("data")
          .jsonObject
          .getValue("json")
          .toString()
      },
    )
}
