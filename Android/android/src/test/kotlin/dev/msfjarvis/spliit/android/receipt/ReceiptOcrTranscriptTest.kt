/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.receipt

import dev.msfjarvis.spliit.android.domain.receipt.ReceiptText
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReceiptOcrTranscriptTest {
  @Test
  fun `rebuilds receipt rows from image geometry before parsing`() {
    val transcript =
      ReceiptOcrTranscript.fromLines(
        listOf(
          ReceiptOcrLine(text = "TOTAL", left = 8.0, top = 100.0, bottom = 120.0),
          ReceiptOcrLine(text = "15,95", left = 140.0, top = 101.0, bottom = 121.0),
          ReceiptOcrLine(text = "MARKET", left = 8.0, top = 20.0, bottom = 40.0),
          ReceiptOcrLine(text = "03/04/2025", left = 8.0, top = 150.0, bottom = 170.0),
        )
      )

    assertEquals("MARKET\nTOTAL   15,95\n03/04/2025", transcript)
    val scan = ReceiptText.read(transcript, today = LocalDate.of(2025, 4, 4))
    assertEquals("Market", scan.title)
    assertEquals("15.95", scan.total?.toPlainString())
    assertEquals(LocalDate.of(2025, 4, 3), scan.date)
  }
}
