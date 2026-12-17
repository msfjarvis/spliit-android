/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import java.io.File
import java.io.StringReader
import java.nio.file.Files
import java.util.zip.ZipFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DebugLogReportTest {
  @Test
  fun `formats environment sections with sanitized values`() {
    val document =
      DebugLogReport.environmentDocument(
        generatedAt = "2026-12-17T10:00:00Z",
        sections =
          listOf(
            DebugEnvironmentSection(
              heading = "App",
              fields =
                listOf(
                  DebugEnvironmentField("versionName", "1.2.3"),
                  DebugEnvironmentField("device", "Pixel\n8\tPro"),
                ),
            )
          ),
      )

    assertEquals(
      "Spliit Android debug log\n" +
        "Generated: 2026-12-17T10:00:00Z\n" +
        "\n" +
        "[App]\n" +
        "versionName = 1.2.3\n" +
        "device = Pixel 8 Pro\n",
      document,
    )
  }

  @Test
  fun `logcat command targets only the app process`() {
    val command = LogcatCapture.logcatCommand(4242)

    assertEquals("/system/bin/logcat", command.first())
    assertTrue("-d" in command)
    assertTrue("threadtime" in command)
    assertTrue("--pid=4242" in command)
  }

  @Test
  fun `readLimited keeps the requested prefix and drains the remainder`() {
    val result = readLimited(StringReader("0123456789"), maxChars = 4)

    assertEquals("0123", result.text)
    assertTrue(result.truncated)
  }

  @Test
  fun `readLimited reports complete input`() {
    val result = readLimited(StringReader("short"), maxChars = 10)

    assertEquals("short", result.text)
    assertFalse(result.truncated)
  }

  @Test
  fun `writes readable zip archive with environment and logcat`() {
    val directory = Files.createTempDirectory("debug-log-test").toFile()
    val archive = File(directory, "debug.zip")
    try {
      DebugLogReport.writeArchive(
        archive,
        linkedMapOf(
          DebugLogReport.ENVIRONMENT_FILE to "environment\n",
          DebugLogReport.LOGCAT_FILE to "line one\nline two\n",
        ),
      )

      ZipFile(archive).use { zip ->
        assertEquals(
          listOf(DebugLogReport.ENVIRONMENT_FILE, DebugLogReport.LOGCAT_FILE),
          zip.entries().asSequence().map { it.name }.toList(),
        )
        assertEquals(
          "environment\n",
          zip
            .getInputStream(zip.getEntry(DebugLogReport.ENVIRONMENT_FILE))
            .bufferedReader()
            .readText(),
        )
        assertEquals(
          "line one\nline two\n",
          zip.getInputStream(zip.getEntry(DebugLogReport.LOGCAT_FILE)).bufferedReader().readText(),
        )
      }
    } finally {
      archive.delete()
      directory.deleteRecursively()
    }
  }
}
