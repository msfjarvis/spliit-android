/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.domain.expense

import dev.msfjarvis.spliit.android.domain.ExpenseShareRow
import dev.msfjarvis.spliit.android.domain.ExpenseShares
import dev.msfjarvis.spliit.android.domain.SplitMode
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Currency
import java.util.Locale

/** One participant's editable row in the expense split. */
data class ParticipantShareDraft(
  val id: String,
  val name: String,
  val isIncluded: Boolean = false,
  val valueText: String = "1",
)

/** A validation failure for an expense draft. Share failures identify the affected participant. */
sealed interface ExpenseFormProblem {
  data object TitleTooShort : ExpenseFormProblem

  data object AmountMissing : ExpenseFormProblem

  data object AmountNotANumber : ExpenseFormProblem

  data object AmountZero : ExpenseFormProblem

  data object AmountTooLarge : ExpenseFormProblem

  data object OriginalAmountMissing : ExpenseFormProblem

  data object OriginalAmountNotANumber : ExpenseFormProblem

  data object OriginalAmountZero : ExpenseFormProblem

  data object OriginalAmountTooLarge : ExpenseFormProblem

  data object ConversionRateMissing : ExpenseFormProblem

  data object ConversionRateNotANumber : ExpenseFormProblem

  data object ConversionRateNotPositive : ExpenseFormProblem

  data object PayerMissing : ExpenseFormProblem

  data object NoParticipantsSelected : ExpenseFormProblem

  data class ShareNotANumber(val participantId: String) : ExpenseFormProblem

  data class ShareNotPositive(val participantId: String) : ExpenseFormProblem

  data class AmountsDoNotSumToTotal(val difference: Long) : ExpenseFormProblem

  data class PercentagesDoNotSumTo100(val difference: Long) : ExpenseFormProblem
}

/** Pure, editable expense-form state and the server-aligned validation applied to it. */
data class ExpenseFormDraft(
  val title: String = "",
  val amountText: String = "",
  val paidById: String? = null,
  val splitMode: SplitMode = SplitMode.EVENLY,
  val participants: List<ParticipantShareDraft> = emptyList(),
  val preservedSplitValues: Map<SplitMode, Map<String, String>> = emptyMap(),
  val minorUnitDigits: Int = 2,
  val locale: Locale = Locale.getDefault(),
  val groupCurrencyCode: String? = null,
  val originalCurrencyCode: String? = null,
  val originalAmountText: String = "",
  val conversionRateText: String = "",
) {
  init {
    require(minorUnitDigits >= 0) { "Currency precision cannot be negative" }
  }

  val conversionRequired: Boolean
    get() =
      normalizedCode(groupCurrencyCode)?.let { group ->
        normalizedCode(originalCurrencyCode)?.let { original -> group != original }
      } ?: false

  val originalMinorUnitDigits: Int
    get() = currencyDigits(originalCurrencyCode)

  val includedParticipants: List<ParticipantShareDraft>
    get() = participants.filter(ParticipantShareDraft::isIncluded)

  val amountMinorUnits: Long?
    get() =
      if (conversionRequired) convertedAmountMinorUnits else minorUnits(amountText, minorUnitDigits)

  val originalAmountMinorUnits: Long?
    get() = minorUnits(originalAmountText, originalMinorUnitDigits)

  val conversionRate: BigDecimal?
    get() = parseNumber(conversionRateText, locale)

  val convertedAmountMinorUnits: Long?
    get() {
      if (!conversionRequired) return null
      val paid = originalAmountMinorUnits ?: return null
      val rate = conversionRate ?: return null
      return runCatching {
        BigDecimal.valueOf(paid)
          .movePointLeft(originalMinorUnitDigits)
          .multiply(rate)
          .movePointRight(minorUnitDigits)
          .setScale(0, RoundingMode.HALF_UP)
          .longValueExact()
      }
        .getOrNull()
    }

  /**
   * Protocol shares use hundredths for shares/percentages, but currency minor units for amounts.
   */
  fun shareValue(participant: ParticipantShareDraft): Long? =
    when (splitMode) {
      SplitMode.EVENLY -> 100L
      SplitMode.BY_SHARES,
      SplitMode.BY_PERCENTAGE -> minorUnits(participant.valueText, 2)
      SplitMode.BY_AMOUNT -> minorUnits(participant.valueText, minorUnitDigits)
    }

  /** Switches split mode, retaining custom values when returning from an even split. */
  fun withSplitMode(mode: SplitMode, expenseId: String? = null): ExpenseFormDraft {
    if (mode == splitMode) return this
    val included = includedParticipants
    val savedValues =
      if (splitMode == SplitMode.EVENLY || included.isEmpty()) preservedSplitValues
      else preservedSplitValues + (splitMode to included.associate { it.id to it.valueText })
    if (mode == SplitMode.EVENLY || included.isEmpty()) {
      return copy(splitMode = mode, preservedSplitValues = savedValues)
    }

    val remembered = savedValues[mode]
    val allocations =
      if (remembered != null && included.all { it.id in remembered }) {
        included.associate { it.id to remembered.getValue(it.id) }
      } else {
        when (mode) {
          SplitMode.EVENLY -> return copy(splitMode = mode, preservedSplitValues = savedValues)
          SplitMode.BY_SHARES -> included.associate { it.id to "1" }
          SplitMode.BY_PERCENTAGE ->
            divide(10_000L, included.size).mapValues { (_, value) ->
              BigDecimal.valueOf(value).movePointLeft(2).stripTrailingZeros().toPlainString()
            }
          SplitMode.BY_AMOUNT ->
            amountMinorUnits?.let { total ->
              ExpenseShares.shares(
                  expenseId = expenseId,
                  amount = total,
                  splitMode = SplitMode.EVENLY,
                  paidFor = included.map { ExpenseShareRow(it.id, shares = 1L) },
                )
                .mapValues { (_, value) ->
                  BigDecimal.valueOf(value)
                    .movePointLeft(minorUnitDigits)
                    .stripTrailingZeros()
                    .toPlainString()
                }
            } ?: emptyMap()
        }
      }
    return copy(
      splitMode = mode,
      preservedSplitValues = savedValues,
      participants =
        participants.map { participant ->
          if (participant.isIncluded)
            participant.copy(valueText = allocations[participant.id].orEmpty())
          else participant
        },
    )
  }

  private fun divide(total: Long, count: Int): Map<String, Long> {
    val quotient = total / count
    val remainder = total % count
    return includedParticipants
      .mapIndexed { index, participant ->
        participant.id to (quotient + if (index < remainder) 1 else 0)
      }
      .toMap()
  }

  /** Positive means remaining to allocate; null means the total is not yet parseable. */
  val unallocated: Long?
    get() {
      val allocated = includedParticipants.sumOf { shareValue(it) ?: 0L }
      return when (splitMode) {
        SplitMode.BY_AMOUNT -> amountMinorUnits?.minus(allocated)
        SplitMode.BY_PERCENTAGE -> 10_000L - allocated
        SplitMode.EVENLY,
        SplitMode.BY_SHARES -> null
      }
    }

  val problems: List<ExpenseFormProblem>
    get() = buildList {
      if (title.trim().length < 2) add(ExpenseFormProblem.TitleTooShort)
      if (conversionRequired) {
        if (originalAmountText.isBlank()) add(ExpenseFormProblem.OriginalAmountMissing)
        else
          originalAmountMinorUnits?.let {
            if (it == 0L) add(ExpenseFormProblem.OriginalAmountZero)
            if (it > MAX_AMOUNT_MINOR_UNITS) add(ExpenseFormProblem.OriginalAmountTooLarge)
          } ?: add(ExpenseFormProblem.OriginalAmountNotANumber)

        if (conversionRateText.isBlank()) add(ExpenseFormProblem.ConversionRateMissing)
        else
          conversionRate?.let {
            if (it <= BigDecimal.ZERO) add(ExpenseFormProblem.ConversionRateNotPositive)
          } ?: add(ExpenseFormProblem.ConversionRateNotANumber)

        amountMinorUnits?.let {
          if (it == 0L) add(ExpenseFormProblem.AmountZero)
          if (it > MAX_AMOUNT_MINOR_UNITS) add(ExpenseFormProblem.AmountTooLarge)
        }
      } else if (amountText.isBlank()) {
        add(ExpenseFormProblem.AmountMissing)
      } else {
        amountMinorUnits?.let {
          if (it == 0L) add(ExpenseFormProblem.AmountZero)
          if (it > MAX_AMOUNT_MINOR_UNITS) add(ExpenseFormProblem.AmountTooLarge)
        } ?: add(ExpenseFormProblem.AmountNotANumber)
      }

      if (paidById == null) add(ExpenseFormProblem.PayerMissing)
      val included = includedParticipants
      if (included.isEmpty()) add(ExpenseFormProblem.NoParticipantsSelected)

      var sharesUsable = true
      if (splitMode != SplitMode.EVENLY) {
        included.forEach { participant ->
          val value = shareValue(participant)
          if (value == null) {
            add(ExpenseFormProblem.ShareNotANumber(participant.id))
            sharesUsable = false
          } else if (value <= 0L) {
            add(ExpenseFormProblem.ShareNotPositive(participant.id))
            sharesUsable = false
          }
        }
      }

      if (sharesUsable && included.isNotEmpty()) {
        val difference = unallocated
        if (difference != null && difference != 0L) {
          when (splitMode) {
            SplitMode.BY_AMOUNT ->
              if (amountMinorUnits != null) {
                add(ExpenseFormProblem.AmountsDoNotSumToTotal(difference))
              }
            SplitMode.BY_PERCENTAGE -> add(ExpenseFormProblem.PercentagesDoNotSumTo100(difference))
            SplitMode.EVENLY,
            SplitMode.BY_SHARES -> Unit
          }
        }
      }
    }

  val isValid: Boolean
    get() = problems.isEmpty()

  fun problemsForParticipant(id: String): List<ExpenseFormProblem> = problems.filter {
    when (it) {
      is ExpenseFormProblem.ShareNotANumber -> it.participantId == id
      is ExpenseFormProblem.ShareNotPositive -> it.participantId == id
      else -> false
    }
  }

  private fun minorUnits(text: String, digits: Int): Long? =
    parseNumber(text, locale)?.let { value ->
      runCatching {
        value.movePointRight(digits).setScale(0, RoundingMode.HALF_UP).longValueExact()
      }
        .getOrNull()
    }

  companion object {
    private const val MAX_AMOUNT_MINOR_UNITS = 1_000_000_000L

    /** ISO code precision; missing/unknown codes retain the app's historical hundredths scale. */
    fun currencyDigits(code: String?): Int {
      val normalized = normalizedCode(code) ?: return 2
      return runCatching { Currency.getInstance(normalized).defaultFractionDigits }
        .getOrNull()
        ?.takeIf { it >= 0 } ?: 2
    }

    fun normalizedCode(code: String?): String? =
      code?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.length == 3 && it.all(Char::isLetter) }

    /** Locale-aware plain decimal parsing. Accepts either the locale separator or a dot. */
    fun parseNumber(text: String, locale: Locale = Locale.getDefault()): BigDecimal? {
      val trimmed = text.trim()
      if (trimmed.isEmpty() || trimmed.length > 512) return null
      val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
      val canonical = if (separator != '.') trimmed.replace(separator, '.') else trimmed
      if (
        canonical.count { it == '.' } > 1 ||
          !canonical.matches(Regex("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)"))
      )
        return null
      return runCatching { BigDecimal(canonical) }.getOrNull()
    }
  }
}
