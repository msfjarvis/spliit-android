/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.diagnostics

import android.os.Process
import android.util.Log
import java.io.Reader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

internal data class LimitedText(val text: String, val truncated: Boolean)

internal fun readLimited(reader: Reader, maxChars: Int): LimitedText {
  val builder = StringBuilder()
  val buffer = CharArray(8192)
  var truncated = false
  while (true) {
    val count = reader.read(buffer)
    if (count < 0) break
    val remaining = maxChars - builder.length
    if (remaining <= 0) {
      truncated = true
      continue
    }
    if (count > remaining) {
      builder.append(buffer, 0, remaining)
      truncated = true
    } else {
      builder.append(buffer, 0, count)
    }
  }
  return LimitedText(builder.toString(), truncated)
}

internal object LogcatCapture {
  private const val TIMEOUT_MILLIS = 5_000L

  suspend fun capture(): String =
    withContext(Dispatchers.IO) {
      val process =
        try {
          ProcessBuilder(logcatCommand(Process.myPid())).redirectErrorStream(true).start()
        } catch (error: Exception) {
          Log.w(DIAGNOSTICS_TAG, "Unable to start logcat", error)
          return@withContext DebugLogReport.logcatDocument(
            "",
            note = "Unable to start logcat: ${error.message}",
          )
        }

      try {
        val reading = async {
          runCatching {
            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
              readLimited(reader, DebugLogReport.MAX_LOGCAT_CHARS)
            }
          }
            .getOrNull()
        }
        val finished = process.waitFor(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        if (!finished) {
          process.destroy()
          reading.cancel()
          return@withContext DebugLogReport.logcatDocument(
            "",
            note = "Timed out after ${TIMEOUT_MILLIS}ms while collecting logcat",
          )
        }
        val exitCode = process.exitValue()
        val output = reading.await()
        if (output == null) {
          DebugLogReport.logcatDocument("", note = "Unable to read logcat output")
        } else {
          val header = "Captured app logcat for pid=${Process.myPid()} (main,crash buffers)"
          val note = if (exitCode == 0) header else "$header; logcat exited with code $exitCode"
          DebugLogReport.logcatDocument(output.text, output.truncated, note)
        }
      } finally {
        process.destroy()
      }
    }

  /** Captures only this app process, which is all an unprivileged app is allowed to read. */
  fun logcatCommand(pid: Int): List<String> =
    listOf("/system/bin/logcat", "-d", "-v", "threadtime", "-b", "main,crash", "--pid=$pid")
}
