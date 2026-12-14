/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.create

import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CurrencyCodeAutocompleteTest {
  @Test
  fun `offers platform currencies with their localized symbols`() {
    val usd = currencyOptions(Locale.US).first { it.code == "USD" }
    assertEquals("$", usd.symbol)
    assertTrue(usd.name.isNotBlank())
  }

  @Test
  fun `filters by ISO code currency name or symbol`() {
    val options =
      listOf(
        CurrencyOption("USD", "$", "US Dollar"),
        CurrencyOption("EUR", "€", "Euro"),
      )
    assertEquals(listOf(options[0]), filterCurrencyOptions(options, "usd"))
    assertEquals(listOf(options[1]), filterCurrencyOptions(options, "euro"))
    assertEquals(listOf(options[0]), filterCurrencyOptions(options, "uS dOlLaR"))
    assertEquals(listOf(options[1]), filterCurrencyOptions(options, "€"))
    assertEquals(options, filterCurrencyOptions(options, "  "))
  }
}
