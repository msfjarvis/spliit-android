/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.wear

import dev.msfjarvis.spliit.android.storage.RememberedGroup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GroupSyncTest {
  @Test
  fun `projection excludes archived and maps unanswered or nobody to null`() {
    val payload =
      groupsPayload(
        listOf(
          RememberedGroup("https://one.example/", "g1", "One"),
          RememberedGroup(
            "https://two.example",
            "g2",
            "Two",
            activeParticipant = "{\"type\":\"nobody\"}",
          ),
          RememberedGroup("https://three.example", "g3", "Three", isArchived = true),
          RememberedGroup(
            "https://four.example",
            "g4",
            "Four",
            activeParticipant = "{\"type\":\"participant\",\"id\":\"p4\"}",
          ),
        )
      )

    val groups = Json.parseToJsonElement(payload).jsonArray
    assertEquals(3, groups.size)
    assertEquals(
      "https://one.example/",
      groups[0].jsonObject.getValue("instanceUrl").jsonPrimitive.content,
    )
    assertEquals("null", groups[0].jsonObject.getValue("participantId").toString())
    assertEquals("g2", groups[1].jsonObject.getValue("groupId").jsonPrimitive.content)
    assertEquals("null", groups[1].jsonObject.getValue("participantId").toString())
    assertEquals("p4", groups[2].jsonObject.getValue("participantId").jsonPrimitive.content)
  }

  @Test
  fun `publisher receives current canonical snapshot including empty groups`() = runTest {
    var current = listOf(RememberedGroup("https://a.example", "g", "A"))
    val published = mutableListOf<Triple<String, String, Long>>()
    var revision = 0L
    val lane =
      GroupSyncLane(
        { current },
        GroupDataPublisher { payload, requestId, next, _ ->
          published += Triple(payload, requestId, next)
        },
        { ++revision },
        { "epoch-1" },
      )
    val changes = MutableStateFlow(current)
    val job = launch { publishGroupUpdates(changes, lane) }
    runCurrent()
    current = emptyList()
    changes.value = current
    runCurrent()

    assertEquals(2, published.size)
    assertEquals(1, Json.parseToJsonElement(published.first().first).jsonArray.size)
    assertTrue(Json.parseToJsonElement(published.last().first).jsonArray.isEmpty())
    assertTrue(published[1].third > published[0].third)
    job.cancel()
  }

  @Test
  fun `requested response id is preserved and unsolicited publications are empty`() = runTest {
    val published = mutableListOf<Pair<String, Long>>()
    val lane =
      GroupSyncLane(
        { emptyList() },
        GroupDataPublisher { _, requestId, revision, _ -> published += requestId to revision },
        { published.size.toLong() + 1L },
        { "epoch-1" },
      )

    lane.publishCurrent("watch-request-123")
    lane.publishCurrent()

    assertEquals(listOf("watch-request-123" to 1L, "" to 2L), published)
  }

  @Test
  fun `payload size validation uses UTF-8 bytes and surfaces oversized snapshots`() {
    validateGroupsPayloadSize("a".repeat(MAX_GROUPS_PAYLOAD_BYTES))
    assertTrue(
      runCatching { validateGroupsPayloadSize("é".repeat(MAX_GROUPS_PAYLOAD_BYTES / 2 + 1)) }
        .isFailure
    )
  }

  @Test
  fun `writes are serialized and a queued request reads the latest snapshot`() = runTest {
    var current = listOf(RememberedGroup("https://a.example", "old", "Old"))
    val firstStarted = CompletableDeferred<Unit>()
    val allowFirstToFinish = CompletableDeferred<Unit>()
    val published = mutableListOf<String>()
    var attempts = 0
    val lane =
      GroupSyncLane(
        { current },
        GroupDataPublisher { payload, _, _, _ ->
          attempts++
          if (attempts == 1) {
            firstStarted.complete(Unit)
            allowFirstToFinish.await()
          }
          published += payload
        },
        { attempts.toLong() },
        { "epoch-1" },
      )

    val first = launch { lane.publishCurrent() }
    firstStarted.await()
    current = listOf(RememberedGroup("https://a.example", "new", "New"))
    val second = launch { lane.publishCurrent() }
    yield()
    assertEquals(1, attempts)

    allowFirstToFinish.complete(Unit)
    first.join()
    second.join()
    assertEquals(2, published.size)
    assertTrue(published.first().contains("old"))
    assertTrue(published.last().contains("new"))
  }

  @Test
  fun `waiting for the publication lane remains cancellable`() = runTest {
    val firstStarted = CompletableDeferred<Unit>()
    val allowFirstToFinish = CompletableDeferred<Unit>()
    var writes = 0
    val lane =
      GroupSyncLane(
        { emptyList() },
        GroupDataPublisher { _, _, _, _ ->
          writes++
          if (writes == 1) {
            firstStarted.complete(Unit)
            allowFirstToFinish.await()
          }
        },
        { writes.toLong() },
        { "epoch-1" },
      )
    val first = launch { lane.publishCurrent() }
    firstStarted.await()
    val cancelledWaiter = launch { lane.publishCurrent() }
    yield()
    cancelledWaiter.cancel()
    cancelledWaiter.join()
    val request = launch { lane.publishCurrent() }
    yield()
    assertEquals(1, writes)

    allowFirstToFinish.complete(Unit)
    first.join()
    request.join()
    assertEquals(2, writes)
  }

  @Test
  fun `cancelling an observer cannot release the task publication lane early`() = runTest {
    val firstStarted = CompletableDeferred<Unit>()
    val allowFirstToFinish = CompletableDeferred<Unit>()
    var writes = 0
    val lane =
      GroupSyncLane(
        { emptyList() },
        GroupDataPublisher { _, _, _, _ ->
          writes++
          if (writes == 1) {
            firstStarted.complete(Unit)
            allowFirstToFinish.await()
          }
        },
        { writes.toLong() },
        { "epoch-1" },
      )
    val observer = launch { lane.publishCurrent() }
    firstStarted.await()
    observer.cancel()
    val request = launch { lane.publishCurrent() }
    yield()
    assertEquals(1, writes)

    allowFirstToFinish.complete(Unit)
    request.join()
    assertEquals(2, writes)
  }
}
