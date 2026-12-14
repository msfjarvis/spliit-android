/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.balances

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable data class ParticipantBalance(val paid: Long, val paidFor: Long, val total: Long)

@Serializable data class SuggestedPayment(val from: String, val to: String, val amount: Long)

@Serializable
data class BalancesResponse(
  val balances: Map<String, ParticipantBalance>,
  val reimbursements: List<SuggestedPayment>,
)

/**
 * All amounts are integer minor units except [totalParticipantShare], kept Double for old servers.
 */
@Serializable
data class GroupStats(
  val totalGroupSpendings: Long,
  val totalParticipantSpendings: Long? = null,
  val totalParticipantShare: Double? = null,
) {
  /** Convert the legacy fractional-minor-unit value only at the display boundary. */
  fun participantShareMinorUnits(): Long? =
    totalParticipantShare
      ?.takeIf { it.isFinite() && it > Long.MIN_VALUE.toDouble() && it < Long.MAX_VALUE.toDouble() }
      ?.let { kotlin.math.round(it).toLong() }
}

class GroupFinanceServerException(
  val serverCode: String?,
  override val message: String,
  val httpStatus: Int,
  val procedure: String?,
) : Exception(message) {
  val isUnknownProcedure: Boolean
    get() = serverCode == "NOT_FOUND" && message.contains("No procedure found", ignoreCase = true)
}

class GroupFinanceNetworkException(cause: IOException) :
  Exception(cause.message ?: "Network request failed", cause)

class GroupFinanceDecodingException(cause: Exception) :
  Exception("Could not decode the tRPC response", cause)

/** HTTPS-only, unbatched reads for group balances and totals. Invoke from an IO dispatcher. */
internal fun <T> decodePayload(json: Json, body: String, serializer: KSerializer<T>): T =
  try {
    val response =
      json
        .parseToJsonElement(body)
        .jsonObject
        .getValue("result")
        .jsonObject
        .getValue("data")
        .jsonObject
        .getValue("json")
    json.decodeFromJsonElement(serializer, response)
  } catch (error: Exception) {
    if (error is GroupFinanceDecodingException) throw error
    throw GroupFinanceDecodingException(error)
  }

class GroupFinanceRepository(baseUrl: String) {
  private val baseUrl = baseUrl.trimEnd('/')
  private val json = Json { ignoreUnknownKeys = true }

  init {
    val parsed = runCatching { URL(this.baseUrl) }.getOrNull()
    require(parsed != null && parsed.protocol == "https" && parsed.host.isNotBlank()) {
      "baseUrl must be an absolute HTTPS URL"
    }
  }

  @Throws(Exception::class)
  fun balances(groupId: String): BalancesResponse =
    call("groups.balances.list", groupInput(groupId), BalancesResponse.serializer())

  /** Ask the current name first and fall back only when the instance lacks that procedure. */
  @Throws(Exception::class)
  fun stats(groupId: String, participantId: String? = null): GroupStats {
    val input = statsInput(groupId, participantId)
    return try {
      call("groups.stats.overview", input, GroupStats.serializer())
    } catch (error: GroupFinanceServerException) {
      if (!error.isUnknownProcedure) throw error
      call("groups.stats.get", input, GroupStats.serializer())
    }
  }

  internal fun groupInput(groupId: String) = buildJsonObject {
    put("groupId", JsonPrimitive(groupId))
  }

  internal fun statsInput(groupId: String, participantId: String?) = buildJsonObject {
    put("groupId", JsonPrimitive(groupId))
    participantId?.let { put("participantId", JsonPrimitive(it)) }
  }

  private fun <T> call(procedure: String, input: JsonObject, serializer: KSerializer<T>): T {
    val encodedInput = buildJsonObject { put("json", input) }.toString()
    val url = "$baseUrl/api/trpc/$procedure?input=${percentEncode(encodedInput)}"
    val connection =
      try {
        (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 20_000
          readTimeout = 30_000
          setRequestProperty("Accept", "application/json")
          useCaches = false
        }
      } catch (error: IOException) {
        throw GroupFinanceNetworkException(error)
      }

    try {
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
      if (status !in 200..299) throw parseServerError(status, body, procedure)
      return decodePayload(json, body, serializer)
    } catch (error: GroupFinanceServerException) {
      throw error
    } catch (error: GroupFinanceDecodingException) {
      throw error
    } catch (error: IOException) {
      throw GroupFinanceNetworkException(error)
    } finally {
      connection.disconnect()
    }
  }

  private fun parseServerError(status: Int, body: String, procedure: String): Exception =
    try {
      val error =
        json
          .parseToJsonElement(body)
          .jsonObject
          .getValue("error")
          .jsonObject
          .getValue("json")
          .jsonObject
      val data = error["data"]?.jsonObject
      GroupFinanceServerException(
        serverCode = data?.get("code")?.jsonPrimitive?.content,
        message = error["message"]?.jsonPrimitive?.content ?: "tRPC request failed",
        httpStatus = data?.get("httpStatus")?.jsonPrimitive?.content?.toIntOrNull() ?: status,
        procedure = procedure,
      )
    } catch (_: Exception) {
      GroupFinanceDecodingException(SerializationException("Unexpected HTTP $status response"))
    }

  private fun percentEncode(value: String): String {
    val hex = "0123456789ABCDEF"
    val bytes = value.toByteArray(StandardCharsets.UTF_8)
    return buildString(bytes.size) {
      for (byte in bytes) {
        val char = byte.toInt() and 0xff
        if (
          char in 'a'.code..'z'.code ||
            char in 'A'.code..'Z'.code ||
            char in '0'.code..'9'.code ||
            char == '-'.code ||
            char == '.'.code ||
            char == '_'.code ||
            char == '~'.code
        )
          append(char.toChar())
        else append('%').append(hex[char ushr 4]).append(hex[char and 15])
      }
    }
  }
}
