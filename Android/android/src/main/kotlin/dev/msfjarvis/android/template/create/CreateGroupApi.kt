/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONException
import org.json.JSONObject

/** Result returned by a successful group-creation mutation. */
data class CreatedGroup(val id: String, val name: String, val instanceUrl: String)

/** Performs a group creation against the supplied HTTPS Spliit instance. */
fun interface CreateGroupApi {
  @Throws(CreateGroupApiException::class)
  fun create(instanceUrl: String, request: CreateGroupRequest): String
}

sealed class CreateGroupApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    CreateGroupApiException(cause.message ?: "Network request failed", cause)

  class Decoding(cause: Exception) :
    CreateGroupApiException("Could not decode the create response", cause)

  data class Server(val status: Int, val serverCode: String?) :
    CreateGroupApiException("Group creation failed with HTTP $status")

  data class UnexpectedResponse(val status: Int) :
    CreateGroupApiException("Unexpected HTTP $status response")
}

/** HTTPS-only, unbatched tRPC mutation client for `groups.create`. */
class HttpsCreateGroupApi : CreateGroupApi {
  override fun create(instanceUrl: String, request: CreateGroupRequest): String {
    val baseUrl = normalizeInstanceUrl(instanceUrl)
    val connection =
      try {
        (URL("$baseUrl/api/trpc/${request.procedure}").openConnection() as HttpURLConnection)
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
        throw CreateGroupApiException.Network(error)
      }

    try {
      connection.outputStream.use { output ->
        output.write(request.body.toByteArray(StandardCharsets.UTF_8))
      }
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
              if (result.length + count > MAX_RESPONSE_LENGTH) {
                throw IOException("Response exceeds size limit")
              }
              result.append(buffer, 0, count)
            }
            result.toString()
          }
          .orEmpty()

      if (status !in 200..299) throw serverFailure(status, body)
      val id =
        try {
          CreateGroupRequest.decodeGroupId(body).takeIf(String::isNotBlank)
            ?: throw IllegalArgumentException("Empty group ID")
        } catch (error: Exception) {
          throw CreateGroupApiException.Decoding(error)
        }
      return id
    } catch (error: CreateGroupApiException) {
      throw error
    } catch (error: IOException) {
      throw CreateGroupApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  private fun serverFailure(status: Int, body: String): CreateGroupApiException {
    val serverCode =
      try {
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      } catch (_: JSONException) {
        null
      }
    return if (serverCode != null) {
      CreateGroupApiException.Server(status, serverCode)
    } else {
      CreateGroupApiException.UnexpectedResponse(status)
    }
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
