/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain

import java.math.BigInteger

/** The server's split modes. Stored shares are ignored only for [EVENLY]. */
enum class SplitMode {
  EVENLY,
  BY_SHARES,
  BY_PERCENTAGE,
  BY_AMOUNT,
}

/** One participant's stored row in an expense split. */
data class ExpenseShareRow(
  val participantId: String,
  val shares: Long,
)

/**
 * Allocates an expense total to participant IDs using the server's Hamilton apportionment. Results
 * are in whole minor units and sum to [amount] for ordinary non-overflowing weights.
 */
object ExpenseShares {
  private val zero = BigInteger.ZERO
  private val one = BigInteger.ONE
  private val longMin = BigInteger.valueOf(Long.MIN_VALUE)
  private val longMax = BigInteger.valueOf(Long.MAX_VALUE)
  private const val FNV_OFFSET_BASIS = 0x811c9dc5L
  private const val FNV_PRIME = 0x01000193L
  private const val UINT_MASK = 0xffff_ffffL

  /**
   * Returns each included participant's share. Input row order cannot affect the result; IDs are
   * compared as UTF-16 code units, matching JavaScript string ordering.
   *
   * A null or empty expense ID starts the tie rotation at the first sorted participant.
   */
  fun shares(
    expenseId: String?,
    amount: Long,
    splitMode: SplitMode,
    paidFor: List<ExpenseShareRow>,
  ): Map<String, Long> {
    val rows = paidFor.sortedBy(ExpenseShareRow::participantId)
    val weights =
      when (splitMode) {
        SplitMode.EVENLY -> List(rows.size) { 1L }
        SplitMode.BY_SHARES,
        SplitMode.BY_PERCENTAGE,
        SplitMode.BY_AMOUNT -> rows.map(ExpenseShareRow::shares)
      }

    val offset =
      if (expenseId.isNullOrEmpty() || rows.isEmpty()) {
        0
      } else {
        (fnv1a(expenseId) % rows.size.toLong()).toInt()
      }
    val allocated = apportion(amount, weights, offset)

    val result = LinkedHashMap<String, Long>()
    rows.indices.forEach { index ->
      result.putIfAbsent(rows[index].participantId, allocated[index])
    }
    return result
  }

  /** Splits [amount] over [weights] in order, resolving equal remainders from [offset]. */
  internal fun apportion(amount: Long, weights: List<Long>, offset: Int): List<Long> {
    val count = weights.size
    if (count == 0) return emptyList()

    val total = weights.fold(zero) { sum, weight -> sum + BigInteger.valueOf(weight) }
    if (total == zero) return List(count) { 0L }

    val exactAmount = BigInteger.valueOf(amount)
    val amounts = ArrayList<Long>(count)
    val remainders = ArrayList<Remainder>(count)
    var distributed = zero

    weights.forEachIndexed { index, weight ->
      val exact = exactAmount * BigInteger.valueOf(weight)
      val base = floorDivide(exact, total)
      val clampedBase = base.coerceToLong()
      amounts += clampedBase
      distributed += BigInteger.valueOf(clampedBase)
      remainders += Remainder(index, exact - base * total)
    }

    val remaining = exactAmount - distributed
    if (remaining <= zero) return amounts

    fun rotatedIndex(index: Int): Int = (index - offset + count) % count
    remainders.sortWith { left, right ->
      val byRemainder = right.value.compareTo(left.value)
      if (byRemainder != 0) byRemainder
      else rotatedIndex(left.index).compareTo(rotatedIndex(right.index))
    }

    val unitsToDistribute = remaining.min(BigInteger.valueOf(count.toLong())).toInt()
    repeat(unitsToDistribute) { slot ->
      val index = remainders[slot].index
      amounts[index] = amounts[index] + 1L
    }
    return amounts
  }

  /** 32-bit FNV-1a over UTF-16 code units, matching JavaScript's `charCodeAt` loop. */
  fun fnv1a(value: String): Long {
    var hash = FNV_OFFSET_BASIS
    value.forEach { character ->
      hash = ((hash xor character.code.toLong()) * FNV_PRIME) and UINT_MASK
    }
    return hash
  }

  private fun floorDivide(dividend: BigInteger, divisor: BigInteger): BigInteger {
    val (quotient, remainder) = dividend.divideAndRemainder(divisor)
    return if (remainder != zero && dividend.signum() != divisor.signum()) quotient - one
    else quotient
  }

  private fun BigInteger.coerceToLong(): Long =
    when {
      this < longMin -> Long.MIN_VALUE
      this > longMax -> Long.MAX_VALUE
      else -> toLong()
    }

  private data class Remainder(val index: Int, val value: BigInteger)
}
