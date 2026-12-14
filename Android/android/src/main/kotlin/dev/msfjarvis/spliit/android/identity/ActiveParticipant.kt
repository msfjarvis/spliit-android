/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.identity

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** A local answer to who is using this phone in a particular group. */
@Serializable
sealed interface ActiveParticipant {
  /** The explicit answer that no participant represents this device. */
  @Serializable @SerialName("nobody") data object Nobody : ActiveParticipant

  /** The participant ID is resolved against current group membership before use. */
  @Serializable
  @SerialName("participant")
  data class Participant(val id: String) : ActiveParticipant {
    init {
      require(id.isNotBlank()) { "A participant identity requires a non-blank ID." }
    }
  }
}

/** Null means no answer yet; [ActiveParticipant.Nobody] is an explicit, persisted answer. */
fun ActiveParticipant?.resolveAgainst(participantIds: Collection<String>): ActiveParticipant? =
  when (this) {
    is ActiveParticipant.Participant -> takeIf { it.id in participantIds }
    ActiveParticipant.Nobody,
    null -> this
  }

/** A stale in-memory participant must not hide a newer valid persisted answer. */
fun resolveIdentity(
  saved: ActiveParticipant?,
  persisted: ActiveParticipant?,
  participantIds: Collection<String>,
): ActiveParticipant? =
  saved.resolveAgainst(participantIds) ?: persisted.resolveAgainst(participantIds)

/** ID to use when attributing an action, or null for nobody and for an unanswered identity. */
val ActiveParticipant?.participantId: String?
  get() = (this as? ActiveParticipant.Participant)?.id

/** Encodes a selection as a tagged JSON value, keeping nobody distinct from a missing answer. */
fun ActiveParticipant.encodeSelection(json: Json = Json): String = json.encodeToString(this)

/** Malformed or unsupported stored values become unanswered rather than crashing the caller. */
fun decodeSelectionOrUnanswered(value: String?, json: Json = Json): ActiveParticipant? {
  if (value == null) return null
  return runCatching { json.decodeFromString<ActiveParticipant>(value) }.getOrNull()
}
