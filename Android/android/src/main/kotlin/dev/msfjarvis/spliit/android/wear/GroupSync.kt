/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.wear

import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.PutDataMapRequest
import dev.msfjarvis.spliit.android.identity.decodeSelectionOrUnanswered
import dev.msfjarvis.spliit.android.identity.participantId
import dev.msfjarvis.spliit.android.storage.RememberedGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val GROUPS_PATH = "/spliit/groups-v1"
internal const val REQUEST_GROUPS_PATH = "/spliit/request-groups-v1"
internal const val GROUPS_KEY = "groups"

/** Projects phone-only remembered state into the stable watch contract. */
internal fun groupsPayload(groups: List<RememberedGroup>): String =
  Json.encodeToString(
    buildJsonArray {
      groups
        .filterNot { it.isArchived }
        .forEach { group ->
          add(
            buildJsonObject {
              put("instanceUrl", group.instanceUrl)
              put("groupId", group.groupId)
              put("name", group.name)
              put(
                "participantId",
                decodeSelectionOrUnanswered(group.activeParticipant).participantId?.let {
                  kotlinx.serialization.json.JsonPrimitive(it)
                } ?: JsonNull,
              )
            }
          )
        }
    }
  )

/** A seam that makes publication and its cancellation behavior independently testable. */
internal fun interface GroupDataPublisher {
  suspend fun publish(json: String, requestId: String, revision: Long, epoch: String)
}

internal class GroupSyncLane(
  private val readGroups: suspend () -> List<RememberedGroup>,
  private val publisher: GroupDataPublisher,
  private val nextRevision: suspend () -> Long,
  private val publisherEpoch: suspend () -> String,
) {
  private val mutex = Mutex()

  suspend fun publishCurrent(requestId: String = "") {
    mutex.withLock {
      val payload = groupsPayload(readGroups())
      val revision = nextRevision()
      val epoch = publisherEpoch()
      // Play Services Tasks are not reliably cancelled with their awaiting coroutine. Protect only
      // the in-flight write; waiting for the lane and preparing a snapshot remain cancellable.
      withContext(NonCancellable) { publisher.publish(payload, requestId, revision, epoch) }
    }
  }
}

internal suspend fun publishGroupUpdates(
  groups: Flow<List<RememberedGroup>>,
  lane: GroupSyncLane,
  onFailure: (Exception) -> Unit = {},
) {
  groups
    .retryWhen { cause, attempt ->
      if (cause is CancellationException) throw cause
      if (cause is Exception) onFailure(cause)
      delay((1_000L shl attempt.coerceAtMost(5).toInt()).coerceAtMost(30_000L))
      true
    }
    .collect {
      try {
        lane.publishCurrent()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        onFailure(error)
      }
    }
}

internal class WearGroupDataPublisher(private val client: DataClient) : GroupDataPublisher {
  override suspend fun publish(json: String, requestId: String, revision: Long, epoch: String) {
    validateGroupsPayloadSize(json)
    val request =
      PutDataMapRequest.create(GROUPS_PATH).apply {
        dataMap.putString(GROUPS_KEY, json)
        dataMap.putString(REQUEST_ID_KEY, requestId)
        dataMap.putLong(REVISION_KEY, revision)
        dataMap.putString(EPOCH_KEY, epoch)
      }
    client.putDataItem(request.asPutDataRequest().setUrgent()).await()
  }
}

internal const val REQUEST_ID_KEY = "requestId"
internal const val REVISION_KEY = "revision"
internal const val EPOCH_KEY = "epoch"
internal const val MAX_GROUPS_PAYLOAD_BYTES = 90 * 1024

internal fun validateGroupsPayloadSize(json: String) {
  val byteCount = json.toByteArray(Charsets.UTF_8).size
  require(byteCount <= MAX_GROUPS_PAYLOAD_BYTES) {
    "Wear groups payload is $byteCount bytes; maximum is $MAX_GROUPS_PAYLOAD_BYTES bytes."
  }
}
