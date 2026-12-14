/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.expense.date

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Expense dates are calendar days on the server's Postgres `date` column, not moments. The API
 * represents a day as midnight UTC; interpret its ISO date component directly instead of converting
 * that instant to the device zone, which shifts it to the previous day west of UTC.
 */
internal object ExpenseDate {
  fun fromWire(value: String): LocalDate = LocalDate.parse(value.take(10))

  /** Encodes the selected calendar day as the UTC midnight expected by the server. */
  fun toWire(date: LocalDate): String =
    DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'")
      .withZone(ZoneOffset.UTC)
      .format(date.atStartOfDay().toInstant(ZoneOffset.UTC))
}
