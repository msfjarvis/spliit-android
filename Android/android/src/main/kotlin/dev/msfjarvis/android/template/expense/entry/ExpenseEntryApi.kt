/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.entry

import dev.msfjarvis.android.template.expense.transport.ExpenseFormValues
import dev.msfjarvis.android.template.expense.transport.SpliitExpenseEndpoints
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONException
import org.json.JSONObject

/** Creates an expense and returns the ID reported by the server. */
fun interface ExpenseEntryApi {
  @Throws(ExpenseEntryApiException::class)
  fun create(
    instanceUrl: String,
    groupId: String,
    values: ExpenseFormValues,
    actorId: String?,
    expenseId: String,
  ): String
}

sealed class ExpenseEntryApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    ExpenseEntryApiException(cause.message ?: "Network request failed", cause)

  class Server(val status: Int, val serverCode: String?) :
    ExpenseEntryApiException("Expense creation failed with HTTP $status")

  class UnexpectedResponse(val status: Int) :
    ExpenseEntryApiException("Unexpected HTTP $status response")

  class Decoding(cause: Exception) :
    ExpenseEntryApiException("Could not decode the created expense ID", cause)
}

/** HTTPS-only tRPC mutation client for `groups.expenses.create`. */
class HttpsExpenseEntryApi : ExpenseEntryApi {
  override fun create(
    instanceUrl: String,
    groupId: String,
    values: ExpenseFormValues,
    actorId: String?,
    expenseId: String,
  ): String {
    val base = normalizeInstanceUrl(instanceUrl)
    val body = SpliitExpenseEndpoints.createInput(groupId, values, actorId, expenseId)
    val connection =
      try {
        (URL("$base/api/trpc/${SpliitExpenseEndpoints.CREATE_EXPENSE}").openConnection()
            as HttpURLConnection)
          .apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
          }
      } catch (error: IOException) {
        throw ExpenseEntryApiException.Network(error)
      }
    try {
      connection.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val response =
        stream
          ?.bufferedReader(StandardCharsets.UTF_8)
          ?.use { reader ->
            val result = StringBuilder()
            val buffer = CharArray(4096)
            while (true) {
              val count = reader.read(buffer)
              if (count < 0) break
              if (result.length + count > MAX_RESPONSE_LENGTH)
                throw IOException("Response exceeds size limit")
              result.append(buffer, 0, count)
            }
            result.toString()
          }
          .orEmpty()
      if (status !in 200..299) throw serverFailure(status, response)
      return try {
        SpliitExpenseEndpoints.decodeCreatedExpense(response).expenseId
      } catch (error: Exception) {
        throw ExpenseEntryApiException.Decoding(error)
      }
    } catch (error: ExpenseEntryApiException) {
      throw error
    } catch (error: IOException) {
      throw ExpenseEntryApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  private fun serverFailure(status: Int, body: String): ExpenseEntryApiException =
    try {
      val code =
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      if (code == null) ExpenseEntryApiException.UnexpectedResponse(status)
      else ExpenseEntryApiException.Server(status, code)
    } catch (_: JSONException) {
      ExpenseEntryApiException.UnexpectedResponse(status)
    }

  private fun normalizeInstanceUrl(value: String): String {
    val parsed = runCatching { URL(value.trim().trimEnd('/')) }.getOrNull()
    require(
      parsed != null &&
        parsed.protocol == "https" &&
        parsed.host.isNotBlank() &&
        parsed.userInfo == null
    ) {
      "instanceUrl must be an absolute HTTPS URL"
    }
    return value.trim().trimEnd('/')
  }

  private companion object {
    const val MAX_RESPONSE_LENGTH = 1_048_576
  }
}
