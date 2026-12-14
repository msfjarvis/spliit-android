/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain.receipt

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.jupiter.api.Test

class ReceiptScanTest {
  private val categories =
    listOf(
      ReceiptCategory(1, "Uncategorized", "General"),
      ReceiptCategory(12, "Food and Drink", "Dining Out"),
      ReceiptCategory(13, "Food and Drink", "Groceries"),
      ReceiptCategory(40, "Transportation", "Taxi"),
    )

  @Test
  fun readsMerchantTotalDateAndMerchantCategory() {
    val scan =
      ReceiptText.read(
        """
        CAFÉ DU COIN
                 12 rue de la Paix
                 75002 Paris
                 14/03/2025 13:42
                 Café 3,50
                 SOUS-TOTAL 14,50
                 TVA 10% 1,45
                 TOTAL 15,95
                 CARTE 20,00
        """
          .trimIndent(),
        categories,
        LocalDate.of(2025, 3, 20),
      )
    check(scan.title == "Café Du Coin")
    check(scan.total == decimal("15.95"))
    check(scan.date == LocalDate.of(2025, 3, 14))
    check(scan.categoryId == 12)
  }

  @Test
  fun readsNothingAndCompletesFieldsIndependently() {
    check(ReceiptText.read("¬¬¬ ### ¬¬¬").isEmpty)
    val completed =
      ReceiptScan(title = "Shop", total = decimal("4.00"))
        .completedBy(
          ReceiptScan(title = "Fallback", date = LocalDate.of(2025, 1, 2), categoryId = 13)
        )
    check(completed == ReceiptScan("Shop", decimal("4.00"), LocalDate.of(2025, 1, 2), 13))
  }

  @Test
  fun parsesInternationalNumberConventions() {
    val examples =
      listOf(
        "15,95" to ("15.95" to true),
        "15.95" to ("15.95" to true),
        "1 234,56" to ("1234.56" to true),
        "1\u00a0234,56" to ("1234.56" to true),
        "1\u202f234,56" to ("1234.56" to true),
        "1,234.56" to ("1234.56" to true),
        "1.234,56" to ("1234.56" to true),
        "1'234.50" to ("1234.50" to true),
        "12" to ("12" to false),
        "1,234" to ("1234" to false),
        "1.000.000" to ("1000000" to false),
        "3,5" to ("3.5" to false),
      )
    examples.forEach { (printed, expected) ->
      val result = ReceiptText.amount(printed)
      check(result?.value == decimal(expected.first) && result.hasCents == expected.second) {
        printed
      }
    }
  }

  @Test
  fun extractsNumbersAndExcludesPercentages() {
    check(
      ReceiptText.amounts("TOTAL 3 items 15,95").map { it.value } ==
        listOf(decimal("3"), decimal("15.95"))
    )
    check(ReceiptText.amounts("12 rue de la Paix").map { it.value } == listOf(decimal("12")))
    check(ReceiptText.amounts("TVA 20% 1,45").map { it.value } == listOf(decimal("1.45")))
    check(ReceiptText.amounts("Service 12,5 %").isEmpty())
  }

  @Test
  fun prefersLargestNamedTotalAndFallsBackToLargestPrice() {
    check(
      ReceiptText.total(listOf("TOTAL TAX 1.45", "TOTAL incl tax 15.95", "CASH 20.00")) ==
        decimal("15.95")
    )
    check(
      ReceiptText.total(listOf("12 rue", "75002 Paris", "Café 3,50", "Repas 24,00")) ==
        decimal("24.00")
    )
    check(ReceiptText.total(listOf("TOTAL TVA 20% 1,45", "TOTAL 8,70")) == decimal("8.70"))
  }

  @Test
  fun keywordMatchingUsesWholeWordsAndAccentInsensitiveText() {
    check(ReceiptText.total(listOf("TOTAL EXCHANGE 15,95")) == decimal("15.95"))
    check(ReceiptText.merchant(listOf("Border Cafe")) == "Border Cafe")
    check(ReceiptText.total(listOf("À PAYER 15,95")) == decimal("15.95"))
  }

  @Test
  fun readsEnglishReceiptAndMerchantHeadings() {
    val scan =
      ReceiptText.read(
        "THE CORNER PUB\n42 Long Street\nSubtotal $18.00\nSales Tax $1.62\nAmount Due $19.62"
      )
    check(scan.title == "The Corner Pub" && scan.total == decimal("19.62"))
    check(ReceiptText.merchant(listOf("*** CUSTOMER COPY ***", "Chez Nous")) == "Chez Nous")
    check(ReceiptText.merchant(listOf("TAX INVOICE", "MARKET HALL")) == "Market Hall")
    check(ReceiptText.merchant(listOf("www.shop.example", "Shop")) == "Shop")
    check(ReceiptText.merchant(listOf("1234567890", "Shop")) == "Shop")
    check(ReceiptText.merchant(listOf("eBay")) == "eBay")
    check(ReceiptText.merchant(listOf("CAFE ROSE")) == "Cafe Rose")
  }

  @Test
  fun rejectsImplausibleDates() {
    val today = LocalDate.of(2025, 3, 20)
    check(ReceiptText.date("© 1999 Some Company", today) == null)
    check(ReceiptText.date("Valid until 12/2038", today) == null)
    check(ReceiptText.date("purchase 2025-03-14", today) == LocalDate.of(2025, 3, 14))
  }

  @Test
  fun reconstructsRowsFromOcrGeometry() {
    val blocks =
      listOf(
        ReceiptText.Block("CAFE DU COIN", .0492, .9229, .0417),
        ReceiptText.Block("Cafe", .0489, .5033, .0417),
        ReceiptText.Block("3,50", .5948, .4974, .0604),
        ReceiptText.Block("TOTAL", .0492, .0856, .0417),
        ReceiptText.Block("15,95", .5592, .0784, .0604),
      )
    check(ReceiptText.rows(blocks) == "CAFE DU COIN\nCafe   3,50\nTOTAL   15,95")
    check(ReceiptText.read(ReceiptText.rows(blocks)).total == decimal("15.95"))
  }

  @Test
  fun categoryMatchingAndGuessingOnlyReturnSuppliedCategories() {
    check(ReceiptCategories.match("Dining Out", categories) == 12)
    check(ReceiptCategories.match("Food and Drink/Dining Out", categories) == 12)
    check(ReceiptCategories.match("dining out", categories) == 12)
    check(ReceiptCategories.match("Spaceship Fuel", categories) == null)
    check(ReceiptCategories.match("", categories) == null)
    check(ReceiptCategories.match(null, categories) == null)
    check(ReceiptText.read("SUPERMARCHÉ EXPRESS\nTOTAL 40,00", categories).categoryId == 13)
    check(ReceiptText.read("TAXI PARISIEN\nTOTAL 22,00", categories).categoryId == 40)
    check(
      ReceiptText.read("MARKET HALL\nCoffee 3.00\nPizza 8.00\nTOTAL 11.00", categories)
        .categoryId == null
    )
    check(ReceiptText.read("CAFÉ DU COIN\nTOTAL 4,00", categories.take(1)).categoryId == null)
  }

  private fun decimal(value: String) = BigDecimal(value)
}
