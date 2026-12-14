/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain

import org.junit.jupiter.api.Test

class ExpenseSharesTest {
  @Test
  fun allocationCases() {
    splitsWholeTotalAcrossEveryMode()
    apportionsEvenSplitsAndIgnoresStoredShares()
    apportionsProportionallyAndNormalizesWeights()
    handlesNegativeTotalsAndZeroWeights()
    handlesEmptyAndDuplicateRows()
    sortsRowsIndependentlyOfInputOrder()
    rotatesTiesLikeTheWebApp()
    sortsParticipantIdsByUtf16CodeUnits()
    usesFNV1aOverUtf16CodeUnits()
    handlesEnormousWeightsWithoutOverflow()
  }

  private fun splitsWholeTotalAcrossEveryMode() {
    SplitMode.entries.forEach { mode ->
      val result = split(9_500, mode, "alice" to 1, "bob" to 1, "carol" to 1)
      check(result.values.sum() == 9_500L) { "$mode did not allocate the whole total: $result" }
    }
  }

  private fun apportionsEvenSplitsAndIgnoresStoredShares() {
    val even = split(9_500, SplitMode.EVENLY, "alice" to 1, "bob" to 1, "carol" to 1)
    check(even.values.sorted() == listOf(3_166L, 3_167L, 3_167L))

    check(
      split(100, SplitMode.EVENLY, "alice" to 7, "bob" to 1) == mapOf("alice" to 50L, "bob" to 50L)
    )
  }

  private fun apportionsProportionallyAndNormalizesWeights() {
    check(
      split(100, SplitMode.BY_SHARES, "alice" to 1, "bob" to 2) ==
        mapOf("alice" to 33L, "bob" to 67L)
    )
    check(
      split(1_000, SplitMode.BY_AMOUNT, "alice" to 333, "bob" to 333, "carol" to 334) ==
        mapOf("alice" to 333L, "bob" to 333L, "carol" to 334L)
    )
    check(
      split(100, SplitMode.BY_PERCENTAGE, "alice" to 6_000, "bob" to 2_000) ==
        mapOf("alice" to 75L, "bob" to 25L)
    )
    check(split(100, SplitMode.BY_AMOUNT, "alice" to 30, "bob" to 30).values.sum() == 100L)
  }

  private fun handlesNegativeTotalsAndZeroWeights() {
    val income = split(-9_500, SplitMode.EVENLY, "alice" to 1, "bob" to 1, "carol" to 1)
    check(income.values.sum() == -9_500L)
    check(income.values.sorted() == listOf(-3_167L, -3_167L, -3_166L))
    check(
      split(100, SplitMode.BY_SHARES, "alice" to 0, "bob" to 0) == mapOf("alice" to 0L, "bob" to 0L)
    )
  }

  private fun handlesEmptyAndDuplicateRows() {
    check(ExpenseShares.shares("expense", 100, SplitMode.EVENLY, emptyList()).isEmpty())
    check(split(100, SplitMode.EVENLY, "alice" to 0, "alice" to 1) == mapOf("alice" to 50L))
  }

  private fun sortsRowsIndependentlyOfInputOrder() {
    val rows = listOf("alice" to 1L, "bob" to 1L, "carol" to 1L)
    check(
      split(100, SplitMode.EVENLY, *rows.toTypedArray()) ==
        split(100, SplitMode.EVENLY, *rows.reversed().toTypedArray())
    )
  }

  private fun rotatesTiesLikeTheWebApp() {
    val participants = listOf("alice", "bob", "carol")
    val receivers =
      (0 until 50)
        .mapNotNull { index ->
          val shares =
            split(
              100,
              SplitMode.EVENLY,
              *participants.map { it to 1L }.toTypedArray(),
              id = "expense-$index",
            )
          shares.entries.firstOrNull { it.value == 34L }?.key
        }
        .toSet()
    check(receivers == participants.toSet())

    check(
      split(100, SplitMode.EVENLY, "bob" to 1, "alice" to 1, "carol" to 1, id = null).let {
        it["alice"] == 34L && it.values.sum() == 100L
      }
    )
    check(
      split(100, SplitMode.EVENLY, "alice" to 1, "bob" to 1, "carol" to 1, id = "") ==
        mapOf("alice" to 34L, "bob" to 33L, "carol" to 33L)
    )

    val expected =
      mapOf(
        "e1" to listOf(33L, 33L, 34L),
        "e2" to listOf(33L, 34L, 33L),
        "e3" to listOf(34L, 33L, 33L),
      )
    expected.forEach { (id, amounts) ->
      check(
        split(100, SplitMode.EVENLY, "alice" to 1, "bob" to 1, "carol" to 1, id = id)
          .values
          .toList() == amounts
      )
    }
  }

  private fun sortsParticipantIdsByUtf16CodeUnits() {
    val supplementary = "\uD800\uDC00" // U+10000: its first UTF-16 unit sorts before U+E000.
    val bmp = "\uE000"
    val result =
      ExpenseShares.shares(
        expenseId = null,
        amount = 1,
        splitMode = SplitMode.EVENLY,
        paidFor = listOf(ExpenseShareRow(bmp, 1), ExpenseShareRow(supplementary, 1)),
      )
    check(result[supplementary] == 1L && result[bmp] == 0L)
  }

  private fun usesFNV1aOverUtf16CodeUnits() {
    check(ExpenseShares.fnv1a("") == 0x811c9dc5L)
    check(ExpenseShares.fnv1a("a") == 0xe40c292cL)
    check(ExpenseShares.fnv1a("foobar") == 0xbf9cf968L)
    check(ExpenseShares.fnv1a("clx0v3kqf0001l3086v6y8t4c") == 0x5216378fL)
  }

  private fun handlesEnormousWeightsWithoutOverflow() {
    val huge = 5_000_000_000_000_000_000L
    check(
      split(100, SplitMode.BY_SHARES, "alice" to huge, "bob" to huge) ==
        mapOf("alice" to 50L, "bob" to 50L)
    )
  }

  private fun split(
    amount: Long,
    mode: SplitMode,
    vararg rows: Pair<String, Long>,
    id: String? = "e1",
  ): Map<String, Long> =
    ExpenseShares.shares(
      expenseId = id,
      amount = amount,
      splitMode = mode,
      paidFor = rows.map { (participantId, shares) -> ExpenseShareRow(participantId, shares) },
    )
}
