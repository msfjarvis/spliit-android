/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.date

import java.time.LocalDate
import java.util.TimeZone
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExpenseDateTest {
  @Test
  fun `wire midnight stays the same calendar day in UTC and Los Angeles`() {
    val originalZone = TimeZone.getDefault()
    try {
      for (zone in listOf("UTC", "America/Los_Angeles")) {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))

        assertEquals(LocalDate.of(2026, 8, 28), ExpenseDate.fromWire("2026-08-28T00:00:00.000Z"))
        assertEquals(
          "2026-08-28T00:00:00.000Z",
          ExpenseDate.toWire(LocalDate.of(2026, 8, 28)),
        )
      }
    } finally {
      TimeZone.setDefault(originalZone)
    }
  }
}
