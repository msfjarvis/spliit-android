/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain.defaultsplit

import dev.msfjarvis.spliit.android.domain.ExpenseShareRow
import dev.msfjarvis.spliit.android.domain.SplitMode
import org.junit.jupiter.api.Test

class DefaultSplitTest {
  private val participants = listOf("ana", "bruno", "chloe")

  @Test
  fun remembersModeAndSharesForARegularSplit() {
    val split =
      DefaultSplit.remembering(
        splitMode = SplitMode.BY_PERCENTAGE,
        paidFor = rows("ana" to 7000, "bruno" to 2000, "chloe" to 1000),
        participantIds = participants,
      )

    check(split.splitMode == SplitMode.BY_PERCENTAGE)
    check(split.shares == mapOf("ana" to 7000L, "bruno" to 2000L, "chloe" to 1000L))
  }

  @Test
  fun remembersOnlyIncludedMembersForPartialSplit() {
    val split =
      DefaultSplit.remembering(
        SplitMode.EVENLY,
        rows("ana" to 100, "bruno" to 100),
        participants,
      )

    check(split.shares == mapOf("ana" to 100L, "bruno" to 100L))
  }

  @Test
  fun byAmountRemembersModeOnly() {
    val split =
      DefaultSplit.remembering(
        SplitMode.BY_AMOUNT,
        rows("ana" to 5000, "bruno" to 3000, "chloe" to 2000),
        participants,
      )

    check(split.splitMode == SplitMode.BY_AMOUNT)
    check(split.shares == null)
    check(split.appliesTo(emptyList()))
  }

  @Test
  fun wholeGroupEvenSplitIsMembershipRatherThanFixedIds() {
    val split =
      DefaultSplit.remembering(
        SplitMode.EVENLY,
        rows("ana" to 100, "bruno" to 100, "chloe" to 100),
        participants,
      )

    check(split.shares == null)
    check(split.appliesTo(participants + "dimitri"))
  }

  @Test
  fun wholeGroupNonEvenSplitKeepsItsParticipants() {
    val split =
      DefaultSplit.remembering(
        SplitMode.BY_SHARES,
        rows("ana" to 5000, "bruno" to 3000, "chloe" to 2000),
        participants,
      )

    check(split.shares == mapOf("ana" to 5000L, "bruno" to 3000L, "chloe" to 2000L))
    check(split.appliesTo(participants + "dimitri"))
  }

  @Test
  fun departedParticipantDropsEntireSplit() {
    val stale = DefaultSplit(SplitMode.BY_PERCENTAGE, mapOf("ana" to 7000, "dimitri" to 3000))

    check(!stale.appliesTo(participants))
    check(stale.validatedFor(participants) == null)
  }

  @Test
  fun newParticipantDoesNotInvalidateNamedSplit() {
    val split = DefaultSplit(SplitMode.EVENLY, mapOf("ana" to 100, "bruno" to 100))

    check(split.appliesTo(participants + "dimitri"))
    check(split.validatedFor(participants + "dimitri") === split)
  }

  private fun rows(vararg values: Pair<String, Int>) = values.map { (id, shares) ->
    ExpenseShareRow(id, shares.toLong())
  }
}
