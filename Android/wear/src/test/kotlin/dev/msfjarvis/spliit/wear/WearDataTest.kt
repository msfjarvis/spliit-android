/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WearDataTest {
  @Test
  fun currencyCodeIgnoresJsonNullAndWhitespace() {
    assertNull(decodeCurrencyCode(Json.parseToJsonElement("null")))
    assertNull(decodeCurrencyCode(Json.parseToJsonElement("\"   \"")))
    assertEquals("EUR", decodeCurrencyCode(Json.parseToJsonElement("\" EUR \"")))
  }

  @Test
  fun customCurrencySymbolUsesTwoFractionDigitsWhenCodeIsMissing() {
    withLocale(Locale.US) {
      assertEquals("€1,234.50", formatMoney(123450, null, "€"))
    }
  }

  @Test
  fun isoCurrencyCodeControlsZeroAndThreeFractionDigits() {
    withLocale(Locale.US) {
      assertEquals("¥1,234", formatMoney(1234, "JPY", "custom"))
      assertEquals("KWD1.234", formatMoney(1234, "KWD", "custom"))
    }
  }

  @Test
  fun instanceBaseUrlKeepsItsDeploymentSubpath() {
    assertEquals(
      "https://example.test/spliit",
      normalizeInstanceBaseUrl(" https://example.test/spliit/ "),
    )
    org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
      normalizeInstanceBaseUrl("https://user@example.test/spliit")
    }
  }

  @Test
  fun missingParticipantBalanceMeansSettledButMalformedEntryFails() {
    val balances = Json.parseToJsonElement("""{"balances":{"other":{"total":12}}}""").jsonObject
    assertEquals(0L, decodeParticipantBalance(balances, "person"))

    val malformed = Json.parseToJsonElement("""{"person":{"total":"not-a-number"}}""").jsonObject
    org.junit.jupiter.api.Assertions.assertThrows(NumberFormatException::class.java) {
      decodeParticipantBalance(malformed, "person")
    }
  }

  @Test
  fun onlyTransientRefreshErrorsAreRetried() {
    assertTrue(isTransientRefreshError(java.io.IOException("connection reset")))
    assertFalse(isTransientRefreshError(IllegalStateException("malformed response")))
  }

  @Test
  fun oldRefreshCannotCommitAfterSelectionChangesEvenWhenIdsRepeat() {
    val inFlight =
      WearSnapshot(
        instance = "https://spliit.app",
        groupId = "group",
        participantId = "person",
        selectionVersion = 4,
      )

    assertFalse(selectionMatches(inFlight, "https://spliit.app", "group", "person", 5))
    assertTrue(selectionMatches(inFlight, "https://spliit.app", "group", "person", 4))
  }

  private fun <T> withLocale(locale: Locale, block: () -> T): T {
    val previous = Locale.getDefault()
    Locale.setDefault(locale)
    return try {
      block()
    } finally {
      Locale.setDefault(previous)
    }
  }
}
