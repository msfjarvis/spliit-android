/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import java.util.UUID

/** One participant in a group creation draft. */
data class ParticipantDraft(
  val id: String = UUID.randomUUID().toString(),
  val serverId: String? = null,
  var name: String = "",
)

/** Mutable form state and validation corresponding to Spliit's group form schema. */
data class GroupFormDraft(
  var name: String = "",
  var currency: String = "$",
  var currencyCode: String? = null,
  var information: String = "",
  val participants: MutableList<ParticipantDraft> =
    mutableListOf(
      ParticipantDraft(name = "John"),
      ParticipantDraft(name = "Jane"),
      ParticipantDraft(name = "Jack"),
    ),
) {
  val usesCustomSymbol: Boolean
    get() = currencyCode.isNullOrBlank()

  val problems: List<Problem>
    get() {
      val result = mutableListOf<Problem>()
      val trimmedName = name.trim()
      if (trimmedName.length < 2) result += Problem.NameTooShort
      if (trimmedName.length > 50) result += Problem.NameTooLong

      val trimmedCurrency = currency.trim()
      if (trimmedCurrency.isEmpty()) result += Problem.CurrencyMissing
      if (trimmedCurrency.length > 5) result += Problem.CurrencyTooLong
      if (!usesCustomSymbol && currencyCode?.length != 3) result += Problem.CurrencyCodeInvalid

      if (participants.isEmpty()) result += Problem.NoParticipants
      val seen = mutableSetOf<String>()
      participants.forEach { participant ->
        val trimmed = participant.name.trim()
        if (trimmed.length < 2) result += Problem.ParticipantNameTooShort(participant.id)
        if (trimmed.length > 50) result += Problem.ParticipantNameTooLong(participant.id)
        if (trimmed.isNotEmpty()) {
          if (!seen.add(trimmed)) result += Problem.DuplicateParticipantName(participant.id)
        }
      }
      return result
    }

  val isValid: Boolean
    get() = problems.isEmpty()

  /** Form values are normalized for transport. Call only after [isValid] is true. */
  fun formValues(): GroupFormValues {
    val trimmedInformation = information.trim()
    return GroupFormValues(
      name = name.trim(),
      information = trimmedInformation.takeIf(String::isNotEmpty),
      currency = currency.trim(),
      // Empty is intentional: null would omit currencyCode and preserve an existing value.
      currencyCode = if (usesCustomSymbol) "" else currencyCode,
      participants =
        participants.map {
          GroupFormValues.ParticipantValue(id = it.serverId, name = it.name.trim())
        },
    )
  }

  sealed interface Problem {
    val message: String

    data object NameTooShort : Problem {
      override val message = "Enter at least two characters."
    }

    data object NameTooLong : Problem {
      override val message = "Enter at most 50 characters."
    }

    data object CurrencyMissing : Problem {
      override val message = "Enter at least one character."
    }

    data object CurrencyTooLong : Problem {
      override val message = "Enter at most five characters."
    }

    data object CurrencyCodeInvalid : Problem {
      override val message =
        "This group’s currency code isn’t valid. Pick a currency, or choose a custom symbol."
    }

    data object NoParticipants : Problem {
      override val message = "A group needs at least one participant."
    }

    data class ParticipantNameTooShort(val participantId: String) : Problem {
      override val message = "Enter at least two characters."
    }

    data class ParticipantNameTooLong(val participantId: String) : Problem {
      override val message = "Enter at most 50 characters."
    }

    data class DuplicateParticipantName(val participantId: String) : Problem {
      override val message = "Another participant already has this name."
    }
  }
}

/** Picks a currency's display symbol and ISO code together. */
fun GroupFormDraft.useCurrency(symbol: String, code: String) {
  currency = symbol
  currencyCode = code
}

/** Removes the ISO code while preserving the user's editable symbol. */
fun GroupFormDraft.useCustomSymbol() {
  currencyCode = null
}
