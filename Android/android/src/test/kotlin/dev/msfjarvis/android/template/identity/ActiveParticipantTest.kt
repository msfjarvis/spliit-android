/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.identity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ActiveParticipantTest {
  private val members = listOf("ana", "bruno")

  @Test
  fun knownParticipantResolvesAndUnknownParticipantBecomesUnanswered() {
    assertEquals(
      ActiveParticipant.Participant("ana"),
      ActiveParticipant.Participant("ana").resolveAgainst(members),
    )
    assertNull(ActiveParticipant.Participant("departed").resolveAgainst(members))
  }

  @Test
  fun nobodyAndUnansweredRemainDistinctWhenResolved() {
    assertEquals(ActiveParticipant.Nobody, ActiveParticipant.Nobody.resolveAgainst(emptyList()))
    assertNull(null.resolveAgainst(members))
    assertNull(ActiveParticipant.Nobody.participantId)
    assertNull(null.participantId)
  }

  @Test
  fun taggedSerializationRoundTripsBothAnswersWithoutAmbiguousSentinels() {
    val participant = ActiveParticipant.Participant("id-with-\"quote\"")
    val participantJson = participant.encodeSelection()
    val nobodyJson = ActiveParticipant.Nobody.encodeSelection()

    assertEquals(participant, decodeSelectionOrUnanswered(participantJson))
    assertEquals(ActiveParticipant.Nobody, decodeSelectionOrUnanswered(nobodyJson))
    assertEquals(null, decodeSelectionOrUnanswered(null))
  }

  @Test
  fun invalidSerializedValuesDegradeToUnanswered() {
    assertNull(decodeSelectionOrUnanswered("not-json"))
    assertNull(decodeSelectionOrUnanswered("{\"type\":\"future-choice\"}"))
  }

  @Test
  fun blankParticipantIdsAreRejected() {
    assertThrows(IllegalArgumentException::class.java) {
      ActiveParticipant.Participant("  ")
    }
  }
}
