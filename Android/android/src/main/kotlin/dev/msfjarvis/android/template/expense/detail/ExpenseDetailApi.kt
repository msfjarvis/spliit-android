/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.detail

import dev.msfjarvis.android.template.expense.transport.ExpenseDetails
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONException
import org.json.JSONObject

/** Query and delete operations for one expense on its owning Spliit instance. */
interface ExpenseDetailApi {
  @Throws(ExpenseDetailApiException::class)
  fun get(groupId: String, expenseId: String): ExpenseDetails

  @Throws(ExpenseDetailApiException::class)
  fun delete(groupId: String, expenseId: String, actorId: String?)
}

sealed class ExpenseDetailApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    ExpenseDetailApiException(cause.message ?: "Network request failed", cause)

  class Server(val status: Int, val serverCode: String?) :
    ExpenseDetailApiException("Expense request failed with HTTP $status")

  class UnexpectedResponse(val status: Int) :
    ExpenseDetailApiException("Unexpected HTTP $status response")

  class Decoding(cause: Exception) :
    ExpenseDetailApiException("Could not decode the expense response", cause)
}

/** HTTPS-only client for `groups.expenses.get` and `groups.expenses.delete`. */
class HttpsExpenseDetailApi(
  instanceUrl: String,
  private val json: Json = Json { ignoreUnknownKeys = true },
) : ExpenseDetailApi {
  private val baseUrl = instanceUrl.trimEnd('/')

  init {
    val parsed = runCatching { URL(baseUrl) }.getOrNull()
    require(
      parsed != null &&
        parsed.protocol == "https" &&
        parsed.host.isNotBlank() &&
        parsed.userInfo == null
    ) {
      "instanceUrl must be an absolute HTTPS URL"
    }
  }

  override fun get(groupId: String, expenseId: String): ExpenseDetails {
    require(groupId.isNotBlank() && expenseId.isNotBlank())
    val input = queryInput(groupId, expenseId)
    val encoded = URLEncoder.encode(input, StandardCharsets.UTF_8.name())
    val body = request("GET", "$baseUrl/api/trpc/$GET?input=$encoded")
    return try {
      decodeExpenseResponse(body)
    } catch (error: Exception) {
      throw ExpenseDetailApiException.Decoding(error)
    }
  }

  override fun delete(groupId: String, expenseId: String, actorId: String?) {
    require(groupId.isNotBlank() && expenseId.isNotBlank())
    val body =
      request(
        method = "POST",
        url = "$baseUrl/api/trpc/$DELETE",
        requestBody = deleteInput(groupId, expenseId, actorId),
      )
    if (body.isBlank()) {
      throw ExpenseDetailApiException.Decoding(IllegalStateException("Empty response"))
    }
  }

  private fun request(
    method: String,
    url: String,
    requestBody: String? = null,
  ): String {
    val connection =
      try {
        (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = method
          connectTimeout = 20_000
          readTimeout = 30_000
          doOutput = requestBody != null
          useCaches = false
          instanceFollowRedirects = false
          setRequestProperty("Accept", "application/json")
          if (requestBody != null) {
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
          }
        }
      } catch (error: IOException) {
        throw ExpenseDetailApiException.Network(error)
      }
    try {
      requestBody?.let { body ->
        connection.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
      }
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val response =
        stream
          ?.bufferedReader(StandardCharsets.UTF_8)
          ?.use { reader ->
            val output = StringBuilder()
            val buffer = CharArray(4096)
            while (true) {
              val count = reader.read(buffer)
              if (count < 0) break
              if (output.length + count > MAX_RESPONSE_LENGTH) {
                throw IOException("Response exceeds size limit")
              }
              output.append(buffer, 0, count)
            }
            output.toString()
          }
          .orEmpty()
      if (status !in 200..299) throw serverFailure(status, response)
      return response
    } catch (error: ExpenseDetailApiException) {
      throw error
    } catch (error: IOException) {
      throw ExpenseDetailApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  private fun serverFailure(status: Int, body: String): ExpenseDetailApiException =
    try {
      val code =
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      if (code == null) ExpenseDetailApiException.UnexpectedResponse(status)
      else ExpenseDetailApiException.Server(status, code)
    } catch (_: JSONException) {
      ExpenseDetailApiException.UnexpectedResponse(status)
    }

  internal fun queryInput(groupId: String, expenseId: String): String = buildJsonObject {
    put("json", inputFields(groupId, expenseId))
  }
    .toString()

  internal fun deleteInput(groupId: String, expenseId: String, actorId: String?): String =
    buildJsonObject {
      put("json", inputFields(groupId, expenseId, actorId))
    }
    .toString()

  private fun inputFields(groupId: String, expenseId: String, actorId: String? = null): JsonObject =
    buildJsonObject {
      put("groupId", groupId)
      put("expenseId", expenseId)
      actorId?.let { put("participantId", it) }
    }

  internal fun decodeExpenseResponse(body: String): ExpenseDetails =
    json.decodeFromString<ExpenseResponse>(body).result.data.json.expense

  @kotlinx.serialization.Serializable private data class ExpenseResponse(val result: Result)

  @kotlinx.serialization.Serializable private data class Result(val data: Data)

  @kotlinx.serialization.Serializable private data class Data(val json: ExpensePayload)

  @kotlinx.serialization.Serializable private data class ExpensePayload(val expense: ExpenseDetails)

  private companion object {
    const val GET = "groups.expenses.get"
    const val DELETE = "groups.expenses.delete"
    const val MAX_RESPONSE_LENGTH = 1_048_576
  }
}
