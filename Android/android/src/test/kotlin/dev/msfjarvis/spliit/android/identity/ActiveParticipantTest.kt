/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.identity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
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
  fun staleSavedIdentityDoesNotHideAnUnansweredIdentityAfterParticipantLeaves() {
    assertNull(
      resolveIdentity(
        saved = ActiveParticipant.Participant("departed"),
        persisted = ActiveParticipant.Participant("departed"),
        participantIds = members,
      )
    )
  }

  @Test
  fun staleSavedIdentityFallsBackToCurrentPersistedIdentity() {
    assertEquals(
      ActiveParticipant.Participant("bruno"),
      resolveIdentity(
        saved = ActiveParticipant.Participant("departed"),
        persisted = ActiveParticipant.Participant("bruno"),
        participantIds = members,
      ),
    )
  }

  @Test
  fun departedParticipantCannotBeUsedToAttributeAnAction() {
    val selection = ActiveParticipant.Participant("departed")
    val currentIdentity =
      decodeSelectionOrUnanswered(selection.encodeSelection()).resolveAgainst(members)

    assertNull(currentIdentity.participantId)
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
  fun automaticPromptOnlyAppearsForUnansweredIdentityWithMembersAndBeforeDecline() {
    assertTrue(shouldPromptForIdentity(null, participantCount = 2, wasDeclined = false))
    assertFalse(shouldPromptForIdentity(ActiveParticipant.Nobody, 2, false))
    assertFalse(shouldPromptForIdentity(ActiveParticipant.Participant("ana"), 2, false))
    assertFalse(shouldPromptForIdentity(null, 0, false))
    assertFalse(shouldPromptForIdentity(null, 2, true))
  }

  @Test
  fun blankParticipantIdsAreRejected() {
    assertThrows(IllegalArgumentException::class.java) {
      ActiveParticipant.Participant("  ")
    }
  }
}
