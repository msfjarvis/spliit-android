/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain.defaultsplit

import dev.msfjarvis.spliit.android.domain.ExpenseShareRow
import dev.msfjarvis.spliit.android.domain.SplitMode

/**
 * A group's client-side remembered expense split. Shares are stored on the protocol's ×100 scale
 * for share counts and percentages; by-amount defaults deliberately retain only their mode.
 */
data class DefaultSplit(
  val splitMode: SplitMode,
  val shares: Map<String, Long>? = null,
) {
  /**
   * Whether this split still describes the current group. A departed participant invalidates the
   * entire split; newcomers are allowed and remain outside a named split.
   */
  fun appliesTo(participantIds: Collection<String>): Boolean {
    val rememberedShares = shares ?: return true
    val present = participantIds.toHashSet()
    return rememberedShares.keys.all(present::contains)
  }

  /** Returns this split when it remains valid for the group, otherwise null. */
  fun validatedFor(participantIds: Collection<String>): DefaultSplit? = takeIf {
    appliesTo(participantIds)
  }

  companion object {
    /**
     * Remembers the validated rows from a saved expense. A whole-group even split means membership,
     * not fixed participant IDs, so it is represented with no shares.
     */
    fun remembering(
      splitMode: SplitMode,
      paidFor: List<ExpenseShareRow>,
      participantIds: Collection<String>,
    ): DefaultSplit {
      val members = participantIds.toSet()
      val included = paidFor.map(ExpenseShareRow::participantId).toSet()
      val wholeGroupEvenSplit = splitMode == SplitMode.EVENLY && included == members
      val rememberedShares =
        if (splitMode == SplitMode.BY_AMOUNT || wholeGroupEvenSplit) {
          null
        } else {
          paidFor.associate { it.participantId to it.shares }
        }
      return DefaultSplit(splitMode, rememberedShares)
    }
  }
}
