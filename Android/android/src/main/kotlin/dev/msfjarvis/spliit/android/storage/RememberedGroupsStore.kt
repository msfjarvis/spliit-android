/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.defaultsplit.DefaultSplit
import dev.msfjarvis.spliit.android.instances.InstanceUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A group the user has previously opened, keyed by its server and server-assigned ID. */
data class RememberedGroup(
  val instanceUrl: String,
  val groupId: String,
  val name: String,
  val isStarred: Boolean = false,
  val isArchived: Boolean = false,
  val activeParticipant: String? = null,
  val defaultSplit: DefaultSplit? = null,
  val lastPaidCurrencyCode: String? = null,
)

private val Context.rememberedGroupsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "remembered_groups")

/** Durable storage for groups remembered on each Spliit instance. */
class RememberedGroupsStore(private val dataStore: DataStore<Preferences>) {

  /** Adds a group if that instance/group pair is not already stored. */
  suspend fun add(group: RememberedGroup): Boolean {
    var added = false
    dataStore.edit { preferences ->
      val groups = preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty()
      val canonical = groups.canonicalized()
      val savedGroup = group.canonicalized()
      if (canonical.none { it.key == savedGroup.key }) {
        preferences[GROUPS_KEY] = RememberedGroupsCodec.encode(canonical + savedGroup)
        added = true
      } else if (canonical != groups) {
        preferences[GROUPS_KEY] = RememberedGroupsCodec.encode(canonical)
      }
    }
    return added
  }

  /** Replaces a saved group's data when its instance URL and group ID match. */
  suspend fun update(group: RememberedGroup): Boolean {
    var updated = false
    dataStore.edit { preferences ->
      val groups = preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty()
      val canonical = groups.canonicalized()
      val index = canonical.indexOfFirst { it.key == group.canonicalized().key }
      if (index >= 0) {
        preferences[GROUPS_KEY] =
          RememberedGroupsCodec.encode(
            canonical.toMutableList().apply { set(index, group.canonicalized()) }
          )
        updated = true
      } else if (canonical != groups) {
        preferences[GROUPS_KEY] = RememberedGroupsCodec.encode(canonical)
      }
    }
    return updated
  }

  /** Mutations retain all other rows and cannot star and archive the same group. */
  suspend fun setStarred(instanceUrl: String, groupId: String, starred: Boolean) {
    mutate(instanceUrl, groupId) {
      it.copy(isStarred = starred, isArchived = if (starred) false else it.isArchived)
    }
  }

  suspend fun setArchived(instanceUrl: String, groupId: String, archived: Boolean) {
    mutate(instanceUrl, groupId) {
      it.copy(isArchived = archived, isStarred = if (archived) false else it.isStarred)
    }
  }

  suspend fun setActiveParticipant(instanceUrl: String, groupId: String, selection: String) {
    mutate(instanceUrl, groupId) { it.copy(activeParticipant = selection) }
  }

  suspend fun setName(instanceUrl: String, groupId: String, name: String) {
    mutate(instanceUrl, groupId) { it.copy(name = name) }
  }

  suspend fun setLastPaidCurrencyCode(instanceUrl: String, groupId: String, currencyCode: String) {
    require(currencyCode.matches(Regex("[A-Z]{3}"))) {
      "Currency code must be an uppercase ISO code."
    }
    mutate(instanceUrl, groupId) { it.copy(lastPaidCurrencyCode = currencyCode) }
  }

  suspend fun setDefaultSplit(instanceUrl: String, groupId: String, split: DefaultSplit) {
    dataStore.edit { preferences ->
      val groups =
        preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty().canonicalized()
      val index = groups.indexOfFirst {
        it.instanceUrl == canonicalUrl(instanceUrl) && it.groupId == groupId
      }
      check(index >= 0) { "Cannot save a default split for an unremembered group." }
      preferences[GROUPS_KEY] =
        RememberedGroupsCodec.encode(
          groups.toMutableList().apply {
            set(index, get(index).copy(defaultSplit = split))
          }
        )
    }
  }

  suspend fun forget(instanceUrl: String, groupId: String) {
    dataStore.edit { preferences ->
      val groups =
        preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty().canonicalized()
      preferences[GROUPS_KEY] =
        RememberedGroupsCodec.encode(
          groups.filterNot { it.instanceUrl == canonicalUrl(instanceUrl) && it.groupId == groupId }
        )
    }
  }

  private suspend fun mutate(
    instanceUrl: String,
    groupId: String,
    transform: (RememberedGroup) -> RememberedGroup,
  ) {
    dataStore.edit { preferences ->
      val groups =
        preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty().canonicalized()
      preferences[GROUPS_KEY] =
        RememberedGroupsCodec.encode(
          groups.map {
            if (it.instanceUrl == canonicalUrl(instanceUrl) && it.groupId == groupId) transform(it)
            else it
          }
        )
    }
  }

  /** Streams the current canonical rows, including later edits, in insertion order. */
  fun observe(): Flow<List<RememberedGroup>> =
    dataStore.data
      .map { preferences ->
        preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty().canonicalized()
      }
      .distinctUntilChanged()

  /** Returns the stable publisher identity, creating it once for this installation. */
  suspend fun wearPublisherEpoch(): String {
    var epoch = ""
    dataStore.edit { preferences ->
      epoch = preferences[WEAR_EPOCH_KEY] ?: java.util.UUID.randomUUID().toString()
      preferences[WEAR_EPOCH_KEY] = epoch
    }
    return epoch
  }

  /** Atomically allocates a durable, strictly increasing revision for a Wear snapshot. */
  suspend fun nextWearRevision(): Long {
    var revision = 0L
    dataStore.edit { preferences ->
      revision = Math.addExact(preferences[WEAR_REVISION_KEY] ?: 0L, 1L)
      preferences[WEAR_REVISION_KEY] = revision
    }
    return revision
  }

  /** Returns the saved groups in insertion order. Read and decode failures are propagated. */
  suspend fun list(): List<RememberedGroup> {
    var groups: List<RememberedGroup> = emptyList()
    dataStore.edit { preferences ->
      val original = preferences[GROUPS_KEY]?.let(RememberedGroupsCodec::decode).orEmpty()
      groups = original.canonicalized()
      if (groups != original) preferences[GROUPS_KEY] = RememberedGroupsCodec.encode(groups)
    }
    return groups
  }

  private val RememberedGroup.key: Pair<String, String>
    get() = canonicalUrl(instanceUrl) to groupId

  private fun RememberedGroup.canonicalized(): RememberedGroup =
    copy(instanceUrl = canonicalUrl(instanceUrl))

  private fun List<RememberedGroup>.canonicalized(): List<RememberedGroup> {
    val merged = linkedMapOf<Pair<String, String>, RememberedGroup>()
    for (raw in this) {
      val group = raw.canonicalized()
      val previous = merged[group.key]
      merged[group.key] = if (previous == null) group else previous.merge(group)
    }
    return merged.values.toList()
  }

  /** Keep the first row's identity/name; recover missing optional data from later duplicates. */
  private fun RememberedGroup.merge(other: RememberedGroup): RememberedGroup {
    val starred = isStarred || other.isStarred
    return copy(
      isStarred = starred,
      isArchived = !starred && (isArchived || other.isArchived),
      activeParticipant = activeParticipant ?: other.activeParticipant,
      defaultSplit = defaultSplit ?: other.defaultSplit,
      lastPaidCurrencyCode = lastPaidCurrencyCode ?: other.lastPaidCurrencyCode,
    )
  }

  private fun canonicalUrl(value: String): String = InstanceUrl.normalize(value) ?: value

  companion object {
    private val GROUPS_KEY = stringPreferencesKey("groups_json")
    private val WEAR_REVISION_KEY = longPreferencesKey("wear_revision")
    private val WEAR_EPOCH_KEY = stringPreferencesKey("wear_epoch")

    /** Creates a store backed by this application's remembered-groups DataStore. */
    fun from(context: Context): RememberedGroupsStore =
      RememberedGroupsStore(context.rememberedGroupsDataStore)
  }
}

/**
 * JSON encoding deliberately uses JsonElement APIs, so no serialization compiler plugin is needed.
 */
internal object RememberedGroupsCodec {
  private val json = Json

  fun encode(groups: List<RememberedGroup>): String =
    json.encodeToString(
      JsonElement.serializer(),
      buildJsonArray {
        groups.forEach { group ->
          add(
            buildJsonObject {
              put("instanceUrl", JsonPrimitive(group.instanceUrl))
              put("groupId", JsonPrimitive(group.groupId))
              put("name", JsonPrimitive(group.name))
              put("isStarred", JsonPrimitive(group.isStarred))
              put("isArchived", JsonPrimitive(group.isArchived))
              group.activeParticipant?.let { put("activeParticipant", JsonPrimitive(it)) }
              group.lastPaidCurrencyCode?.let { put("lastPaidCurrencyCode", JsonPrimitive(it)) }
              group.defaultSplit?.let { split ->
                put(
                  "defaultSplit",
                  buildJsonObject {
                    put("splitMode", JsonPrimitive(split.splitMode.name))
                    split.shares?.let { shares ->
                      put(
                        "shares",
                        buildJsonObject {
                          shares.forEach { (participantId, value) ->
                            put(participantId, JsonPrimitive(value))
                          }
                        },
                      )
                    }
                  },
                )
              }
            }
          )
        }
      },
    )

  fun decode(value: String): List<RememberedGroup> =
    json.parseToJsonElement(value).jsonArray.map { it.toRememberedGroup() }

  private fun JsonElement.toRememberedGroup(): RememberedGroup {
    val fields: JsonObject = jsonObject
    return RememberedGroup(
      instanceUrl = fields.getValue("instanceUrl").jsonPrimitive.content,
      groupId = fields.getValue("groupId").jsonPrimitive.content,
      name = fields.getValue("name").jsonPrimitive.content,
      isStarred = fields["isStarred"]?.jsonPrimitive?.content?.toBooleanStrict() ?: false,
      isArchived = fields["isArchived"]?.jsonPrimitive?.content?.toBooleanStrict() ?: false,
      activeParticipant = fields["activeParticipant"]?.jsonPrimitive?.content,
      lastPaidCurrencyCode =
        fields["lastPaidCurrencyCode"]?.jsonPrimitive?.content?.takeIf {
          it.matches(Regex("[A-Z]{3}"))
        },
      // A split from a future version must not make the group itself unreadable.
      defaultSplit =
        fields["defaultSplit"]?.let { raw ->
          runCatching {
            val split = raw.jsonObject
            val mode = SplitMode.valueOf(split.getValue("splitMode").jsonPrimitive.content)
            val shares =
              split["shares"]?.jsonObject?.mapValues { (_, value) ->
                value.jsonPrimitive.content.toLong()
              }
            DefaultSplit(mode, shares)
          }
            .getOrNull()
        },
    )
  }
}
