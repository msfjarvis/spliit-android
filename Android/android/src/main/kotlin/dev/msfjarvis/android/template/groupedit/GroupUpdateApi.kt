/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.groupedit

import dev.msfjarvis.android.template.create.GroupFormValues
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONException
import org.json.JSONObject

/** Performs a group update on the instance that owns the group. */
fun interface GroupUpdateApi {
  @Throws(GroupUpdateApiException::class)
  fun update(instanceUrl: String, groupId: String, values: GroupFormValues, actorId: String?)
}

sealed class GroupUpdateApiException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  class Network(cause: IOException) :
    GroupUpdateApiException(cause.message ?: "Network request failed", cause)

  class Server(val status: Int, val serverCode: String?) :
    GroupUpdateApiException("Group update failed with HTTP $status")

  class UnexpectedResponse(val status: Int) :
    GroupUpdateApiException("Unexpected HTTP $status response")

  class Decoding(cause: Exception) :
    GroupUpdateApiException("Could not decode the group update response", cause)
}

/** HTTPS-only tRPC mutation client for `groups.update`. */
class HttpsGroupUpdateApi : GroupUpdateApi {
  override fun update(
    instanceUrl: String,
    groupId: String,
    values: GroupFormValues,
    actorId: String?,
  ) {
    val request = GroupUpdateRequest.from(groupId, values, actorId)
    val base = normalizeInstanceUrl(instanceUrl)
    val connection =
      try {
        (URL("$base/api/trpc/${request.procedure}").openConnection() as HttpURLConnection).apply {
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
        throw GroupUpdateApiException.Network(error)
      }

    try {
      connection.outputStream.use { it.write(request.body.toByteArray(StandardCharsets.UTF_8)) }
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
      try {
        GroupUpdateRequest.validateResponse(response)
      } catch (error: Exception) {
        throw GroupUpdateApiException.Decoding(error)
      }
    } catch (error: GroupUpdateApiException) {
      throw error
    } catch (error: IOException) {
      throw GroupUpdateApiException.Network(error)
    } finally {
      connection.disconnect()
    }
  }

  private fun normalizeInstanceUrl(value: String): String {
    val candidate = value.trim().trimEnd('/')
    val parsed = runCatching { URL(candidate) }.getOrNull()
    require(
      parsed != null &&
        parsed.protocol == "https" &&
        parsed.host.isNotBlank() &&
        parsed.userInfo == null
    ) {
      "instanceUrl must be an absolute HTTPS URL"
    }
    return candidate
  }

  private fun serverFailure(status: Int, body: String): GroupUpdateApiException =
    try {
      val code =
        JSONObject(body)
          .getJSONObject("error")
          .getJSONObject("json")
          .getJSONObject("data")
          .optString("code")
          .takeIf(String::isNotBlank)
      if (code == null) GroupUpdateApiException.UnexpectedResponse(status)
      else GroupUpdateApiException.Server(status, code)
    } catch (_: JSONException) {
      GroupUpdateApiException.UnexpectedResponse(status)
    }

  private companion object {
    const val MAX_RESPONSE_LENGTH = 1_048_576
  }
}
