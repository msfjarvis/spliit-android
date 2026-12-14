/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONException
import org.json.JSONObject

/** A group row returned by the Spliit `groups.list` procedure. */
data class GroupSummary(
  val id: String,
  val name: String,
  val currency: String,
  val createdAt: String,
  val participantCount: Int,
)

internal fun decodeGroupSummaries(body: String): List<GroupSummary> {
  val root = Json.parseToJsonElement(body).jsonObject
  val groups =
    root
      .getValue("result")
      .jsonObject
      .getValue("data")
      .jsonObject
      .getValue("json")
      .jsonObject
      .getValue("groups")
      .jsonArray
  return groups.map { element ->
    val group = element.jsonObject
    GroupSummary(
      id = group.getValue("id").jsonPrimitive.content,
      name = group.getValue("name").jsonPrimitive.content,
      currency = group.getValue("currency").jsonPrimitive.content,
      createdAt = group.getValue("createdAt").jsonPrimitive.content,
      participantCount =
        group.getValue("_count").jsonObject.getValue("participants").jsonPrimitive.int,
    )
  }
}

sealed class TRPCClientException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    TRPCClientException(cause.message ?: "Network request failed", cause)

  class Decoding(cause: Exception) :
    TRPCClientException("Could not decode the tRPC response", cause)

  data class Server(
    val code: Int?,
    val serverCode: String?,
    override val message: String,
    val httpStatus: Int,
    val path: String?,
  ) : TRPCClientException(message)

  data class UnexpectedResponse(val httpStatus: Int, val body: String) :
    TRPCClientException("Unexpected HTTP $httpStatus response: $body")
}

/**
 * Synchronous, unbatched tRPC read client. Call off the main thread. The base URL may include a
 * path prefix (for example, `https://host/spliit/`).
 */
class TRPCClient(baseUrl: String) {
  private val baseUrl: String = baseUrl.trimEnd('/')

  init {
    val parsed = runCatching { URL(this.baseUrl) }.getOrNull()
    require(parsed != null && (parsed.protocol == "https") && parsed.host.isNotBlank()) {
      "baseUrl must be an absolute HTTPS URL"
    }
  }

  /** Returns only groups found by the instance; unknown IDs are omitted by Spliit. */
  @Throws(TRPCClientException::class)
  fun groups(ids: List<String>): List<GroupSummary> {
    val input = SpliitEndpoints.groupsListInput(ids)
    val url = "$baseUrl/api/trpc/${SpliitEndpoints.GROUPS_LIST}?input=${percentEncode(input)}"
    val connection =
      try {
        (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 20_000
          readTimeout = 30_000
          setRequestProperty("Accept", "application/json")
          useCaches = false
        }
      } catch (e: IOException) {
        throw TRPCClientException.Network(e)
      }

    try {
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body =
        stream
          ?.bufferedReader(StandardCharsets.UTF_8)
          ?.use { reader ->
            val buffer = CharArray(4096)
            val result = StringBuilder()
            while (true) {
              val count = reader.read(buffer)
              if (count < 0) break
              if (result.length + count > 1_048_576)
                throw IOException("Response exceeds size limit")
              result.append(buffer, 0, count)
            }
            result.toString()
          }
          .orEmpty()
      if (status !in 200..299) throw serverFailure(status, body)
      return try {
        decodeGroupSummaries(body)
      } catch (e: Exception) {
        throw TRPCClientException.Decoding(e)
      }
    } catch (e: TRPCClientException) {
      throw e
    } catch (e: IOException) {
      throw TRPCClientException.Network(e)
    } finally {
      connection.disconnect()
    }
  }

  private fun serverFailure(status: Int, body: String): TRPCClientException {
    return try {
      val error = JSONObject(body).getJSONObject("error").getJSONObject("json")
      val data = error.optJSONObject("data")
      TRPCClientException.Server(
        code = error.optInt("code").takeIf { error.has("code") },
        serverCode = data?.optString("code")?.takeIf { !it.isNullOrEmpty() },
        message = error.optString("message", "tRPC request failed"),
        httpStatus = data?.optInt("httpStatus")?.takeIf { it != 0 } ?: status,
        path = data?.optString("path")?.takeIf { !it.isNullOrEmpty() },
      )
    } catch (_: JSONException) {
      TRPCClientException.UnexpectedResponse(status, body.take(512))
    }
  }

  private fun percentEncode(value: String): String {
    val hex = "0123456789ABCDEF"
    val bytes = value.toByteArray(StandardCharsets.UTF_8)
    return buildString(bytes.size) {
      for (byte in bytes) {
        val c = byte.toInt() and 0xff
        if (
          c in 'a'.code..'z'.code ||
            c in 'A'.code..'Z'.code ||
            c in '0'.code..'9'.code ||
            c == '-'.code ||
            c == '.'.code ||
            c == '_'.code ||
            c == '~'.code
        ) {
          append(c.toChar())
        } else {
          append('%').append(hex[c ushr 4]).append(hex[c and 15])
        }
      }
    }
  }
}
