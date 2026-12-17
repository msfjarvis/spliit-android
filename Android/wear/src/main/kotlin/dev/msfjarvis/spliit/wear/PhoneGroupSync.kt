/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal const val GROUPS_PATH = "/spliit/groups-v1"
internal const val REQUEST_GROUPS_PATH = "/spliit/request-groups-v1"
private val SYNCED_GROUPS = stringPreferencesKey("phone_groups")
private val SOURCE_NODE = stringPreferencesKey("phone_groups_source")
private val LAST_REQUEST_ID = stringPreferencesKey("phone_groups_request_id")
private val PENDING_REQUEST_ID = stringPreferencesKey("phone_groups_pending_request_id")
private val SOURCE_EPOCH = stringPreferencesKey("phone_groups_epoch")
internal const val SNAPSHOT_TIMEOUT_MS = 10_000L

internal data class PhoneGroup(
  val instanceUrl: String,
  val groupId: String,
  val name: String,
  val participantId: String?,
)

internal enum class SnapshotRequestResult {
  UPDATED,
  NOT_CONNECTED,
  TIMED_OUT,
}

/** Copy event values while the Wearable callback still owns its DataEventBuffer. */
internal data class PhoneGroupsEvent(
  val path: String,
  val source: String,
  val type: Int,
  val json: String?,
  val revision: Long?,
  val requestId: String?,
  val epoch: String?,
) {
  companion object {
    fun copy(
      path: String,
      source: String,
      type: Int,
      json: String?,
      revision: Long?,
      requestId: String?,
      epoch: String? = null,
    ) = PhoneGroupsEvent(path, source, type, json, revision, requestId, epoch)
  }
}

internal fun preferredParticipant(
  group: PhoneGroup,
  participants: List<WearParticipant>,
): WearParticipant? = group.participantId?.let { id -> participants.firstOrNull { it.id == id } }

internal fun decodePhoneGroups(json: String): List<PhoneGroup> =
  try {
    Json.parseToJsonElement(json).let { root ->
      require(root is JsonArray) { "Group snapshot must be a JSON array." }
      root.mapNotNull { value ->
        try {
          val item = value.jsonObject
          val instance = item.getValue("instanceUrl").jsonPrimitive.content
          val id = item.getValue("groupId").jsonPrimitive.content
          val name = item.getValue("name").jsonPrimitive.content
          val participant =
            item["participantId"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
          require(instance.startsWith("https://") && instance.length <= 2048) {
            "Invalid instance URL."
          }
          require(id.isNotBlank() && id.length <= 256 && name.isNotBlank() && name.length <= 256) {
            "Invalid group entry."
          }
          PhoneGroup(instance.trimEnd('/'), id, name, participant)
        } catch (_: Exception) {
          null
        }
      }
    }
  } catch (_: Exception) {
    emptyList()
  }

/** A revision is scoped to its sending phone, and is kept across app restarts. */
internal fun sourceRevisionKey(source: String, epoch: String?) =
  longPreferencesKey("phone_groups_revision_${source}_${epoch.orEmpty()}")

internal fun isNewerRevision(previous: Long?, incoming: Long?): Boolean =
  incoming != null && incoming >= 0 && (previous == null || incoming > previous)

internal fun snapshotMatchesRequest(
  requestedSource: String,
  requestId: String,
  storedSource: String?,
  storedRequestId: String?,
  previousRevision: Long?,
  currentRevision: Long?,
  previousEpoch: String? = null,
  currentEpoch: String? = null,
): Boolean =
  storedSource == requestedSource &&
    storedRequestId == requestId &&
    if (previousEpoch != currentEpoch) currentRevision != null && currentRevision >= 0
    else isNewerRevision(previousRevision, currentRevision)

internal fun sourceNeedsRebind(source: String?, connectedSources: Set<String>): Boolean =
  source != null && source !in connectedSources

internal class PhoneGroupSync(private val context: Context) {
  private val client: DataClient = Wearable.getDataClient(context)
  private val requestMutex = kotlinx.coroutines.sync.Mutex()

  val groups =
    context.wearDataStore.data.map { preferences ->
      preferences[SYNCED_GROUPS]?.let(::decodePhoneGroups).orEmpty()
    }

  suspend fun cached(): List<PhoneGroup> =
    context.wearDataStore.data.first()[SYNCED_GROUPS]?.let(::decodePhoneGroups).orEmpty()

  suspend fun source(): String? = context.wearDataStore.data.first()[SOURCE_NODE]

  suspend fun clear(source: String) {
    context.wearDataStore.edit { preferences ->
      if (preferences[SOURCE_NODE] == source) {
        preferences.remove(SYNCED_GROUPS)
        preferences.remove(SOURCE_NODE)
        preferences.remove(SOURCE_EPOCH)
        preferences.remove(LAST_REQUEST_ID)
      }
    }
  }

  private suspend fun accept(
    json: String,
    source: String,
    revision: Long?,
    requestId: String?,
    epoch: String?,
  ): Boolean {
    val parsed = Json.parseToJsonElement(json)
    require(parsed is JsonArray) { "Group snapshot must be a JSON array." }
    val decoded = decodePhoneGroups(json)
    require(parsed.isEmpty() || decoded.isNotEmpty()) { "Group snapshot contains no valid groups." }
    var accepted = false
    context.wearDataStore.edit { preferences ->
      val previousSource = preferences[SOURCE_NODE]
      val previousEpoch = preferences[SOURCE_EPOCH]
      val previousRevision = preferences[sourceRevisionKey(source, epoch)]
      val isRequestedRebind =
        !requestId.isNullOrBlank() && preferences[PENDING_REQUEST_ID] == requestId
      val samePublisher = previousSource == source && previousEpoch.orEmpty() == epoch.orEmpty()
      // Epoch-scoped revisions survive phone app data resets; a request response is the only
      // authority allowed to switch publishers or epochs. This also fences late startup reads.
      if (
        (previousSource == null || samePublisher || isRequestedRebind) &&
          isNewerRevision(previousRevision, revision)
      ) {
        preferences[SYNCED_GROUPS] = json
        preferences[SOURCE_NODE] = source
        preferences[SOURCE_EPOCH] = epoch.orEmpty()
        preferences[sourceRevisionKey(source, epoch)] =
          requireNotNull(revision) { "Missing snapshot revision." }
        if (!requestId.isNullOrBlank()) preferences[LAST_REQUEST_ID] = requestId
        accepted = true
      }
    }
    return accepted
  }

  suspend fun loadInitial() {
    val connected = Wearable.getNodeClient(context).connectedNodes.await().map { it.id }.toSet()
    val activeSource = source()
    val items = client.dataItems.await()
    try {
      items
        .filter { it.uri.path == GROUPS_PATH }
        .sortedBy { if (it.uri.host == activeSource) 0 else 1 }
        .forEach { item ->
          val source = item.uri.host ?: return@forEach
          if (source !in connected) return@forEach
          val map = DataMapItem.fromDataItem(item).dataMap
          val json = map.getString("groups") ?: return@forEach
          try {
            accept(
              json,
              source,
              map.getLong("revision", -1).takeIf { it >= 0 },
              map.getString("requestId"),
              map.getString("epoch"),
            )
          } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
          } catch (_: Exception) {
            // Ignore malformed or unrelated DataItems and keep looking for the snapshot.
          }
        }
    } finally {
      items.release()
    }
  }

  suspend fun requestSnapshot(): SnapshotRequestResult = requestMutex.withLock {
    val nodes =
      try {
        Wearable.getNodeClient(context).connectedNodes.await()
      } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        return SnapshotRequestResult.NOT_CONNECTED
      }
    if (nodes.isEmpty()) return SnapshotRequestResult.NOT_CONNECTED
    val selected = source()?.let { id -> nodes.firstOrNull { it.id == id } } ?: nodes.first()
    val requestId = UUID.randomUUID().toString()
    val beforeState = context.wearDataStore.data.first()
    val beforeEpoch = beforeState[SOURCE_EPOCH].takeIf { beforeState[SOURCE_NODE] == selected.id }
    val before = beforeState[sourceRevisionKey(selected.id, beforeEpoch)]
    context.wearDataStore.edit { it[PENDING_REQUEST_ID] = requestId }
    try {
      Wearable.getMessageClient(context)
        .sendMessage(selected.id, REQUEST_GROUPS_PATH, requestId.toByteArray(Charsets.UTF_8))
        .await()
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      context.wearDataStore.edit { preferences ->
        if (preferences[PENDING_REQUEST_ID] == requestId) preferences.remove(PENDING_REQUEST_ID)
      }
      return SnapshotRequestResult.NOT_CONNECTED
    }
    val updated =
      withTimeoutOrNull(SNAPSHOT_TIMEOUT_MS) {
        context.wearDataStore.data.first { preferences ->
          snapshotMatchesRequest(
            selected.id,
            requestId,
            preferences[SOURCE_NODE],
            preferences[LAST_REQUEST_ID],
            before,
            preferences[sourceRevisionKey(selected.id, preferences[SOURCE_EPOCH])],
            beforeEpoch,
            preferences[SOURCE_EPOCH],
          )
        }
      }
    context.wearDataStore.edit { preferences ->
      if (preferences[PENDING_REQUEST_ID] == requestId) preferences.remove(PENDING_REQUEST_ID)
    }
    return if (updated == null) SnapshotRequestResult.TIMED_OUT else SnapshotRequestResult.UPDATED
  }

  suspend fun receive(event: PhoneGroupsEvent) {
    if (event.path != GROUPS_PATH || event.source.isBlank()) return
    when (event.type) {
      DataEvent.TYPE_CHANGED -> {
        val connected = Wearable.getNodeClient(context).connectedNodes.await().map { it.id }.toSet()
        if (event.source in connected) {
          event.json?.let { accept(it, event.source, event.revision, event.requestId, event.epoch) }
        }
      }
      DataEvent.TYPE_DELETED -> Unit
    }
  }

  companion object {
    fun copyDataItem(
      uri: Uri,
      type: Int,
      json: String?,
      revision: Long?,
      requestId: String?,
      epoch: String? = null,
    ) =
      PhoneGroupsEvent.copy(
        uri.path.orEmpty(),
        uri.host.orEmpty(),
        type,
        json,
        revision,
        requestId,
        epoch,
      )
  }
}
