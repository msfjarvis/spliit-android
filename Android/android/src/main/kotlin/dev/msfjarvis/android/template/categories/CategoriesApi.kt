/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.categories

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.json.JSONException
import org.json.JSONObject

/** One category returned by the instance's `categories.list` procedure. */
@Serializable data class ExpenseCategory(val id: Int, val grouping: String, val name: String)

/** Reads the current category catalogue from a Spliit instance. */
fun interface CategoriesApi {
  @Throws(CategoriesApiException::class) fun list(instanceUrl: String): List<ExpenseCategory>
}

sealed class CategoriesApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    CategoriesApiException(cause.message ?: "Network request failed", cause)

  class Decoding(cause: Exception) :
    CategoriesApiException("Could not decode the categories response", cause)

  data class Server(val status: Int, val serverCode: String?) :
    CategoriesApiException("Category retrieval failed with HTTP $status")

  data class UnexpectedResponse(val status: Int) :
    CategoriesApiException("Unexpected HTTP $status response")
}

/** HTTPS-only client for the Spliit `categories.list` query. */
class HttpsCategoriesApi(private val json: Json = Json { ignoreUnknownKeys = true }) :
  CategoriesApi {
  override fun list(instanceUrl: String): List<ExpenseCategory> {
    val baseUrl = normalizeInstanceUrl(instanceUrl)
    val encodedInput = "%7B%22json%22%3A%7B%7D%7D"
    val connection =
      try {
        (URL("$baseUrl/api/trpc/categories.list?input=$encodedInput").openConnection()
            as HttpURLConnection)
          .apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
          }
      } catch (error: IOException) {
        throw CategoriesApiException.Network(error)
      }

    try {
      val status = connection.responseCode
      val body =
        (if (status in 200..299) connection.inputStream else connection.errorStream)
          ?.bufferedReader(StandardCharsets.UTF_8)
          ?.use { reader ->
            val result = StringBuilder()
            val buffer = CharArray(4096)
            while (true) {
              val count = reader.read(buffer)
              if (count < 0) break
              if (result.length + count > MAX_RESPONSE_LENGTH) {
                throw IOException("Response exceeds size limit")
              }
              result.append(buffer, 0, count)
            }
            result.toString()
          }
          .orEmpty()
      if (status !in 200..299) throw serverFailure(status, body)
      return decodeCategoriesResponse(body)
    } catch (error: CategoriesApiException) {
      throw error
    } catch (error: IOException) {
      throw CategoriesApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  internal fun decodeCategoriesResponse(body: String): List<ExpenseCategory> =
    try {
      json.decodeFromString<CategoriesEnvelope>(body).result.data.json.categories
    } catch (error: Exception) {
      throw CategoriesApiException.Decoding(error)
    }

  private fun normalizeInstanceUrl(value: String): String {
    val trimmed = value.trim().trimEnd('/')
    val parsed = runCatching { URL(trimmed) }.getOrNull()
    require(
      parsed != null &&
        parsed.protocol == "https" &&
        parsed.host.isNotBlank() &&
        parsed.userInfo == null
    ) {
      "instanceUrl must be an absolute HTTPS URL"
    }
    return trimmed
  }

  private fun serverFailure(status: Int, body: String): CategoriesApiException =
    try {
      val code =
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      if (code == null) CategoriesApiException.UnexpectedResponse(status)
      else CategoriesApiException.Server(status, code)
    } catch (_: JSONException) {
      CategoriesApiException.UnexpectedResponse(status)
    }

  private companion object {
    const val MAX_RESPONSE_LENGTH = 1_048_576
  }
}

@Serializable private data class CategoriesEnvelope(val result: CategoriesResult)

@Serializable private data class CategoriesResult(val data: CategoriesData)

@Serializable private data class CategoriesData(val json: CategoriesPayload)

@Serializable private data class CategoriesPayload(val categories: List<ExpenseCategory>)
