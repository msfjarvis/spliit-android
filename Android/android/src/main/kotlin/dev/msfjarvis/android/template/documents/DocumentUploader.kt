/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.documents

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Uploads a document to the bucket configured by a Spliit instance. */
class DocumentUploader
internal constructor(
  baseUrl: String,
  private val transport: DocumentHttpTransport,
) {
  constructor(baseUrl: String) : this(baseUrl, UrlConnectionDocumentTransport)

  private val baseUrl: URI = validateHttpsUrl(baseUrl, "baseUrl")

  /**
   * Requests a presigned PUT, uploads the bytes directly to storage, and returns their public URL.
   */
  @Throws(DocumentUploadException::class)
  fun upload(
    data: ByteArray,
    filename: String = "receipt.jpg",
    contentType: String = "image/jpeg",
  ): String {
    val signature = sign(filename, contentType)
    val uploadUrl =
      try {
        validateHttpsUrl(signature.url, "presigned URL")
      } catch (_: IllegalArgumentException) {
        throw DocumentUploadException.MalformedSignature
      }
    val response =
      send(
        DocumentHttpRequest(
          url = uploadUrl.toURL(),
          method = "PUT",
          headers =
            mapOf(
              "Content-Type" to contentType,
              "Cache-Control" to "max-age=630720000",
            ),
          body = data,
        )
      )
    if (response.status !in 200..299) {
      throw DocumentUploadException.Rejected(response.status)
    }
    return signature.publicUrl
  }

  internal fun uploadRouteUrl(): URL {
    val path = baseUrl.path.orEmpty().let { if (it.endsWith('/')) it else "$it/" }
    return URI(
        baseUrl.scheme,
        baseUrl.rawUserInfo,
        baseUrl.host,
        baseUrl.port,
        "${path}api/s3-upload",
        null,
        null,
      )
      .toURL()
  }

  private fun sign(filename: String, contentType: String): Signature {
    val body = buildJsonObject {
      put("filename", filename)
      put("filetype", contentType)
      put("_nextS3", buildJsonObject { put("strategy", "presigned") })
    }
      .toString()
      .toByteArray(StandardCharsets.UTF_8)
    val response =
      send(
        DocumentHttpRequest(
          url = uploadRouteUrl(),
          method = "POST",
          headers = mapOf("Content-Type" to "application/json", "Accept" to "application/json"),
          body = body,
        )
      )
    when (response.status) {
      in 200..299 -> Unit
      404,
      405,
      500 -> throw DocumentUploadException.Unsupported
      else -> throw DocumentUploadException.Rejected(response.status)
    }
    return try {
      val json = Json.parseToJsonElement(response.body.toString(StandardCharsets.UTF_8)).jsonObject
      Signature(
        key = json.getValue("key").jsonPrimitive.content,
        bucket = json.getValue("bucket").jsonPrimitive.content,
        region = json["region"]?.jsonPrimitive?.contentOrNull,
        endpoint = json["endpoint"]?.jsonPrimitive?.contentOrNull,
        url = json.getValue("url").jsonPrimitive.content,
      )
    } catch (_: Exception) {
      throw DocumentUploadException.MalformedSignature
    }
  }

  private fun send(request: DocumentHttpRequest): DocumentHttpResponse =
    try {
      transport.execute(request)
    } catch (error: IOException) {
      throw DocumentUploadException.Network(error.message ?: "Network request failed", error)
    }

  private data class Signature(
    val key: String,
    val bucket: String,
    val region: String?,
    val endpoint: String?,
    val url: String,
  ) {
    val publicUrl: String
      get() =
        if (!endpoint.isNullOrEmpty() && endpoint != "undefined") {
          "${endpoint.trimEnd('/')}/$bucket/$key"
        } else {
          "https://$bucket.s3.${region.orEmpty()}.amazonaws.com/$key"
        }
  }
}

/** A failure while signing or sending a document upload. */
sealed class DocumentUploadException(message: String, cause: Throwable? = null) :
  Exception(message, cause) {
  /** The server has no usable document storage configured. */
  data object Unsupported : DocumentUploadException("This Spliit instance doesn’t store documents.")

  data class Network(val reason: String, val causeError: IOException) :
    DocumentUploadException("Couldn’t reach the server. $reason", causeError)

  data class Rejected(val status: Int) :
    DocumentUploadException("The upload was refused with status $status.")

  data object MalformedSignature :
    DocumentUploadException(
      "The server’s answer couldn’t be read. It may be running a different version."
    )
}

internal data class DocumentHttpRequest(
  val url: URL,
  val method: String,
  val headers: Map<String, String>,
  val body: ByteArray,
)

internal data class DocumentHttpResponse(val status: Int, val body: ByteArray)

internal fun interface DocumentHttpTransport {
  @Throws(IOException::class) fun execute(request: DocumentHttpRequest): DocumentHttpResponse
}

private object UrlConnectionDocumentTransport : DocumentHttpTransport {
  override fun execute(request: DocumentHttpRequest): DocumentHttpResponse {
    val connection = request.url.openConnection() as HttpURLConnection
    try {
      connection.apply {
        requestMethod = request.method
        connectTimeout = 60_000
        readTimeout = 180_000
        instanceFollowRedirects = false
        useCaches = false
        request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
        if (request.method == "POST" || request.method == "PUT") {
          doOutput = true
          outputStream.use { it.write(request.body) }
        }
      }
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body =
        stream?.use { input ->
          val output = java.io.ByteArrayOutputStream()
          val buffer = ByteArray(4096)
          while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_RESPONSE_BYTES)
              throw IOException("Response exceeds size limit")
            output.write(buffer, 0, count)
          }
          output.toByteArray()
        } ?: ByteArray(0)
      return DocumentHttpResponse(status, body)
    } finally {
      connection.disconnect()
    }
  }

  private const val MAX_RESPONSE_BYTES = 1_048_576
}

private fun validateHttpsUrl(value: String, name: String): URI {
  val uri =
    try {
      URI(value)
    } catch (error: Exception) {
      throw IllegalArgumentException("$name must be an absolute HTTPS URL", error)
    }
  require(
    uri.scheme.equals("https", ignoreCase = true) &&
      !uri.host.isNullOrBlank() &&
      uri.userInfo == null
  ) {
    "$name must be an absolute HTTPS URL"
  }
  return uri
}
