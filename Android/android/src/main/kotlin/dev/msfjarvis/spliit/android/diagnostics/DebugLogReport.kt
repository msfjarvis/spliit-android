/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal const val DIAGNOSTICS_TAG = "SpliitDiagnostics"

data class DebugEnvironmentField(val name: String, val value: String)

data class DebugEnvironmentSection(
  val heading: String,
  val fields: List<DebugEnvironmentField>,
)

/** Pure formatting and ZIP assembly used by the Android debug log exporter. */
object DebugLogReport {
  const val ENVIRONMENT_FILE = "environment.txt"
  const val LOGCAT_FILE = "logcat.txt"
  const val MAX_LOGCAT_CHARS = 2_000_000

  /** Formats environment metadata as plain text an LLM or developer can read directly. */
  fun environmentDocument(
    generatedAt: String,
    sections: List<DebugEnvironmentSection>,
  ): String =
    buildString {
      appendLine("Spliit Android debug log")
      appendLine("Generated: ${singleLine(generatedAt)}")
      appendLine()
      for (section in sections) {
        appendLine("[${singleLine(section.heading)}]")
        for (field in section.fields) {
          appendLine("${singleLine(field.name)} = ${singleLine(field.value)}")
        }
        appendLine()
      }
    }
      .trimEnd() + "\n"

  /** Wraps raw logcat output with optional capture notes while preserving the original text. */
  fun logcatDocument(raw: String, truncated: Boolean = false, note: String? = null): String =
    buildString {
      if (!note.isNullOrBlank()) appendLine("# ${singleLine(note)}")
      if (truncated) {
        appendLine("# Logcat output was truncated at $MAX_LOGCAT_CHARS characters.")
      }
      append(raw)
      if (raw.isNotEmpty() && !raw.endsWith("\n")) appendLine()
    }

  fun writeArchive(output: File, entries: Map<String, String>) {
    val parent = output.parentFile
    if (parent != null && !parent.exists() && !parent.mkdirs()) {
      throw IOException("Unable to create debug log directory: ${parent.path}")
    }
    try {
      ZipOutputStream(FileOutputStream(output).buffered()).use { zip ->
        for ((name, content) in entries) {
          zip.putNextEntry(ZipEntry(name))
          zip.write(content.toByteArray(Charsets.UTF_8))
          zip.closeEntry()
        }
      }
    } catch (error: Exception) {
      output.delete()
      throw error
    }
  }

  internal fun singleLine(value: String): String = value.replace(Regex("[\\r\\n\\t]+"), " ").trim()
}
