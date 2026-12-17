/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PhoneGroupSyncTest {
  @Test
  fun decodesGroupsAndNullableParticipant() {
    val groups =
      decodePhoneGroups(
        """[{"instanceUrl":"https://spliit.app/","groupId":"abc","name":"Trip","participantId":null},{"instanceUrl":"https://self.host","groupId":"def","name":"Home","participantId":"p1"}]"""
      )
    assertEquals(2, groups.size)
    assertEquals("https://spliit.app", groups[0].instanceUrl)
    assertNull(groups[0].participantId)
    assertEquals("p1", groups[1].participantId)
  }

  @Test
  fun rejectsUnsafeOrMalformedEntriesWithoutRejectingValidOnes() {
    val groups =
      decodePhoneGroups(
        """[{"instanceUrl":"file:///tmp","groupId":"a","name":"Bad"},{"instanceUrl":"https://ok.test","groupId":"b","name":"Good"}]"""
      )
    assertEquals(listOf("b"), groups.map(PhoneGroup::groupId))
    assertEquals(emptyList<PhoneGroup>(), decodePhoneGroups("not json"))
  }

  @Test
  fun copiedEventRetainsPathAndSourceAfterCallbackBoundary() {
    val event =
      PhoneGroupsEvent.copy(
        GROUPS_PATH,
        "phone-node",
        com.google.android.gms.wearable.DataEvent.TYPE_CHANGED,
        "[]",
        42L,
        "request-42",
        "epoch-42",
      )
    assertEquals(GROUPS_PATH, event.path)
    assertEquals("phone-node", event.source)
    assertEquals("[]", event.json)
    assertEquals(42L, event.revision)
    assertEquals("request-42", event.requestId)
    assertEquals("epoch-42", event.epoch)
  }

  @Test
  fun revisionsMustAdvanceAndMissingRevisionsAreRejected() {
    assertEquals(true, isNewerRevision(null, 1L))
    assertEquals(true, isNewerRevision(1L, 2L))
    assertEquals(false, isNewerRevision(2L, 2L))
    assertEquals(false, isNewerRevision(2L, 1L))
    assertEquals(false, isNewerRevision(null, null))
  }

  @Test
  fun refreshRequiresMatchingRequestAndSelectedSourceAndNewRevision() {
    assertTrue(snapshotMatchesRequest("phone-a", "request-1", "phone-a", "request-1", 4L, 5L))
    assertFalse(snapshotMatchesRequest("phone-a", "request-1", "phone-b", "request-1", 4L, 5L))
    assertFalse(snapshotMatchesRequest("phone-a", "request-1", "phone-a", "request-old", 4L, 5L))
    assertFalse(snapshotMatchesRequest("phone-a", "request-1", "phone-a", "request-1", 5L, 5L))
    assertTrue(
      snapshotMatchesRequest("phone-a", "request-1", "phone-a", "request-1", 99L, 1L, "old", "new")
    )
    assertFalse(
      snapshotMatchesRequest("phone-a", "request-1", "phone-a", "request-1", 2L, 1L, "same", "same")
    )
  }

  @Test
  fun disconnectedPhoneMayBeReboundButConnectedPhoneIsProtected() {
    assertTrue(sourceNeedsRebind("old-phone", setOf("new-phone")))
    assertFalse(sourceNeedsRebind("old-phone", setOf("old-phone", "new-phone")))
    assertFalse(sourceNeedsRebind(null, setOf("new-phone")))
  }

  @Test
  fun phoneParticipantIsUsedOnlyWhenStillInGroup() {
    val synced = PhoneGroup("https://spliit.app", "g", "Group", "p2")
    val people = listOf(WearParticipant("p1", "One"), WearParticipant("p2", "Two"))
    assertEquals(people[1], preferredParticipant(synced, people))
    assertNull(preferredParticipant(synced.copy(participantId = "removed"), people))
    assertNull(preferredParticipant(synced.copy(participantId = null), people))
  }
}
