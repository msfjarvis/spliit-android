/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.documents

import java.io.IOException
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DocumentUploaderTest {
  private val signature =
    """{"key":"document-2026-08-29T10:00:00.000Z-abc.jpg","bucket":"spliit","region":"eu-west-3","url":"https://spliit.s3.eu-west-3.amazonaws.com/x?X-Amz-Signature=s"}"""

  @Test
  fun signsThenUploadsBytesToPresignedUrlAndReturnsPublicAddress() {
    val transport =
      FakeTransport(
        response(200, signature),
        response(200),
      )

    val result = uploader(transport).upload("jpeg".toByteArray(), filename = "receipt.jpg")

    assertEquals(
      "https://spliit.s3.eu-west-3.amazonaws.com/document-2026-08-29T10:00:00.000Z-abc.jpg",
      result,
    )
    val signing = transport.requests[0]
    assertEquals("https://spliit.example.test/tenant/spliit/api/s3-upload", signing.url.toString())
    assertEquals("POST", signing.method)
    assertEquals("application/json", signing.headers["Content-Type"])
    val signingBody = signing.body.toString(Charsets.UTF_8)
    assertTrue(signingBody.contains("\"filename\":\"receipt.jpg\""))
    assertTrue(signingBody.contains("\"filetype\":\"image/jpeg\""))
    assertTrue(signingBody.contains("\"_nextS3\":{\"strategy\":\"presigned\"}"))

    val put = transport.requests[1]
    assertEquals("PUT", put.method)
    assertEquals(
      "https://spliit.s3.eu-west-3.amazonaws.com/x?X-Amz-Signature=s",
      put.url.toString(),
    )
    assertEquals("image/jpeg", put.headers["Content-Type"])
    assertEquals("max-age=630720000", put.headers["Cache-Control"])
    assertArrayEquals("jpeg".toByteArray(), put.body)
  }

  @Test
  fun buildsUploadRouteUnderBasePath() {
    val uploader = uploader(FakeTransport())
    assertEquals(
      "https://spliit.example.test/tenant/spliit/api/s3-upload",
      uploader.uploadRouteUrl().toString(),
    )
  }

  @Test
  fun endpointProducesPathStyleUrlAndTrimsTrailingSlashes() {
    val transport =
      FakeTransport(
        response(
          200,
          """{"key":"document-1.jpg","bucket":"spliit","endpoint":"https://minio.example.test///","url":"https://minio.example.test/signed"}""",
        ),
        response(200),
      )

    assertEquals(
      "https://minio.example.test/spliit/document-1.jpg",
      uploader(transport).upload(byteArrayOf()),
    )
  }

  @Test
  fun reportsUnsupportedStorageForMissingRouteOrUnconfiguredBucket() {
    for (status in listOf(404, 405, 500)) {
      val error =
        assertThrows(DocumentUploadException.Unsupported::class.java) {
          uploader(FakeTransport(response(status))).upload(byteArrayOf())
        }
      assertEquals("This Spliit instance doesn’t store documents.", error.message)
    }
  }

  @Test
  fun distinguishesTransientAndBucketRejections() {
    val signingError =
      assertThrows(DocumentUploadException.Rejected::class.java) {
        uploader(FakeTransport(response(502))).upload(byteArrayOf())
      }
    assertEquals(502, signingError.status)

    val uploadError =
      assertThrows(DocumentUploadException.Rejected::class.java) {
        uploader(FakeTransport(response(200, signature), response(403))).upload(byteArrayOf())
      }
    assertEquals(403, uploadError.status)
  }

  @Test
  fun malformedSignatureDoesNotStartAnUpload() {
    val transport = FakeTransport(response(200, """{"unexpected":true}"""))
    assertThrows(DocumentUploadException.MalformedSignature::class.java) {
      uploader(transport).upload(byteArrayOf())
    }
    assertEquals(1, transport.requests.size)
  }

  @Test
  fun neverSendsAFileToAnInsecurePresignedAddress() {
    val transport =
      FakeTransport(
        response(200, """{"key":"x.jpg","bucket":"spliit","url":"http://bucket.test/x"}""")
      )
    assertThrows(DocumentUploadException.MalformedSignature::class.java) {
      uploader(transport).upload("private bytes".toByteArray())
    }
    assertEquals(1, transport.requests.size)
  }

  @Test
  fun rejectsAnInsecureInstanceAddress() {
    assertThrows(IllegalArgumentException::class.java) {
      DocumentUploader("http://spliit.example.test")
    }
  }

  @Test
  fun wrapsTransportIoErrorsAsNetworkFailures() {
    val uploader =
      DocumentUploader(
        "https://spliit.example.test",
        object : DocumentHttpTransport {
          override fun execute(request: DocumentHttpRequest): DocumentHttpResponse {
            throw IOException("offline")
          }
        },
      )

    val failure =
      assertThrows(DocumentUploadException.Network::class.java) {
        uploader.upload(byteArrayOf())
      }
    assertEquals("offline", failure.reason)
  }

  private fun uploader(transport: DocumentHttpTransport) =
    DocumentUploader("https://spliit.example.test/tenant/spliit", transport)

  private fun response(status: Int, body: String = "") =
    DocumentHttpResponse(status, body.toByteArray(Charsets.UTF_8))

  private class FakeTransport(vararg responses: DocumentHttpResponse) : DocumentHttpTransport {
    val requests = mutableListOf<DocumentHttpRequest>()
    private val answers = ArrayDeque(responses.toList())

    override fun execute(request: DocumentHttpRequest): DocumentHttpResponse {
      requests += request
      return answers.removeFirst()
    }
  }
}
