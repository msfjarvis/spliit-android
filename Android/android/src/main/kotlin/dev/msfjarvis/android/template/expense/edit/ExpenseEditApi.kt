/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.edit

import dev.msfjarvis.android.template.expense.transport.ExpenseFormValues
import dev.msfjarvis.android.template.expense.transport.SpliitExpenseEndpoints
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONException
import org.json.JSONObject

/** Updates an existing expense on its owning Spliit instance. */
fun interface ExpenseEditApi {
  @Throws(ExpenseEditApiException::class)
  fun update(
    instanceUrl: String,
    groupId: String,
    expenseId: String,
    values: ExpenseFormValues,
    actorId: String?,
  ): String
}

sealed class ExpenseEditApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    ExpenseEditApiException(cause.message ?: "Network request failed", cause)

  class Server(val status: Int, val serverCode: String?) :
    ExpenseEditApiException("Expense update failed with HTTP $status")

  class UnexpectedResponse(val status: Int) :
    ExpenseEditApiException("Unexpected HTTP $status response")

  class Decoding(cause: Exception) :
    ExpenseEditApiException("Could not decode the updated expense ID", cause)
}

/** HTTPS-only tRPC mutation client for `groups.expenses.update`. */
class HttpsExpenseEditApi : ExpenseEditApi {
  override fun update(
    instanceUrl: String,
    groupId: String,
    expenseId: String,
    values: ExpenseFormValues,
    actorId: String?,
  ): String {
    require(
      groupId.isNotBlank() && expenseId.isNotBlank() && (actorId == null || actorId.isNotBlank())
    )
    val base = normalizeInstanceUrl(instanceUrl)
    val body = SpliitExpenseEndpoints.updateInput(groupId, expenseId, values, actorId)
    val connection =
      try {
        (URL("$base/api/trpc/${SpliitExpenseEndpoints.UPDATE_EXPENSE}").openConnection()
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
        throw ExpenseEditApiException.Network(error)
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
        throw ExpenseEditApiException.Decoding(error)
      }
    } catch (error: ExpenseEditApiException) {
      throw error
    } catch (error: IOException) {
      throw ExpenseEditApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  internal fun normalizeInstanceUrl(value: String): String {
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

  private fun serverFailure(status: Int, body: String): ExpenseEditApiException =
    try {
      val code =
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      if (code == null) ExpenseEditApiException.UnexpectedResponse(status)
      else ExpenseEditApiException.Server(status, code)
    } catch (_: JSONException) {
      ExpenseEditApiException.UnexpectedResponse(status)
    }

  private companion object {
    const val MAX_RESPONSE_LENGTH = 1_048_576
  }
}
