/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.detail

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class GroupDetail(
  val id: String,
  val name: String,
  val information: String? = null,
  val currency: String,
  val currencyCode: String? = null,
  val createdAt: String,
  val participants: List<GroupParticipant>,
)

@Serializable data class GroupParticipant(val id: String, val name: String)

@Serializable data class ExpenseCategory(val id: Int, val grouping: String, val name: String)

@Serializable
data class ExpenseListItem(
  val id: String,
  val title: String,
  /** Amount in the group's integer minor units. */
  val amount: Long,
  val createdAt: String,
  val expenseDate: String,
  val isReimbursement: Boolean,
  val splitMode: String,
  val recurrenceRule: String? = null,
  val category: ExpenseCategory? = null,
  val paidBy: GroupParticipant,
  val paidFor: List<ExpenseShare>,
  @SerialName("_count") val counts: ExpenseDocumentCount = ExpenseDocumentCount(),
) {
  val documentCount: Int
    get() = counts.documents
}

@Serializable data class ExpenseShare(val participant: GroupParticipant, val shares: Long)

@Serializable data class ExpenseDocumentCount(val documents: Int = 0)

@Serializable
data class GroupDetailsResult(
  val group: GroupDetail,
  val participantsWithExpenses: List<String>,
)

@Serializable
data class ExpensesListResult(
  val expenses: List<ExpenseListItem>,
  val hasMore: Boolean,
  val nextCursor: Int,
)

/** Reads the group-detail and expense-list tRPC procedures used by the details screen. */
class GroupDetailApi(
  baseUrl: String,
  private val json: Json = Json { ignoreUnknownKeys = true },
) {
  private val baseUrl = baseUrl.trimEnd('/')

  init {
    val parsed = runCatching { URL(this.baseUrl) }.getOrNull()
    require(parsed != null && parsed.protocol == "https" && parsed.host.isNotBlank()) {
      "baseUrl must be an absolute HTTPS URL"
    }
  }

  @Throws(IOException::class, SerializationException::class)
  fun groupDetails(groupId: String): GroupDetailsResult =
    request("groups.getDetails", input("groupId" to groupId))

  @Throws(IOException::class, SerializationException::class)
  fun expenses(
    groupId: String,
    cursor: Int = 0,
    limit: Int = 20,
    filter: String? = null,
  ): ExpensesListResult {
    require(cursor >= 0) { "cursor must be non-negative" }
    require(limit > 0) { "limit must be positive" }
    val fields = buildJsonObject {
      put("groupId", groupId)
      put("cursor", cursor)
      put("limit", limit)
      if (filter != null) put("filter", filter)
    }
    return request("groups.expenses.list", fields)
  }

  private inline fun <reified T> request(procedure: String, fields: JsonObject): T {
    val payload = buildJsonObject { put("json", fields) }.toString()
    val encoded = URLEncoder.encode(payload, StandardCharsets.UTF_8.name())
    val connection =
      try {
        (URL("$baseUrl/api/trpc/$procedure?input=$encoded").openConnection() as HttpURLConnection)
          .apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            useCaches = false
          }
      } catch (error: IOException) {
        throw error
      }

    try {
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
      if (status !in 200..299) throw IOException("tRPC $procedure failed with HTTP $status")
      return decodeResponse(body)
    } finally {
      connection.disconnect()
    }
  }

  internal fun decodeGroupDetailsResponse(body: String): GroupDetailsResult = decodeResponse(body)

  internal fun decodeExpensesListResponse(body: String): ExpensesListResult = decodeResponse(body)

  private inline fun <reified T> decodeResponse(body: String): T =
    json.decodeFromString<TRPCEnvelope<T>>(body).result.data.json

  private fun input(vararg values: Pair<String, String>) = buildJsonObject {
    values.forEach { (key, value) -> put(key, value) }
  }
}

@Serializable private data class TRPCEnvelope<T>(val result: TRPCResult<T>)

@Serializable private data class TRPCResult<T>(val data: TRPCData<T>)

@Serializable private data class TRPCData<T>(val json: T)
