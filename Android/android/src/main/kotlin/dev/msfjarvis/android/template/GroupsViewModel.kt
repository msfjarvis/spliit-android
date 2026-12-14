/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.spliit.domain.defaultsplit.DefaultSplit
import dev.msfjarvis.android.template.data.TRPCClient
import dev.msfjarvis.android.template.identity.ActiveParticipant
import dev.msfjarvis.android.template.identity.decodeSelectionOrUnanswered
import dev.msfjarvis.android.template.identity.encodeSelection
import dev.msfjarvis.android.template.identity.participantId
import dev.msfjarvis.android.template.identity.resolveAgainst
import dev.msfjarvis.android.template.instances.DefaultInstanceSettings
import dev.msfjarvis.android.template.instances.InstanceUrl
import dev.msfjarvis.android.template.storage.RememberedGroup
import dev.msfjarvis.android.template.storage.RememberedGroupsStore
import dev.msfjarvis.android.template.ui.GroupListItem
import dev.msfjarvis.android.template.ui.GroupListSection
import dev.msfjarvis.android.template.ui.GroupsListUiState
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class GroupsViewModel(application: Application) : AndroidViewModel(application) {
  private val store = RememberedGroupsStore.from(application)
  private val settings = DefaultInstanceSettings.from(application)
  private val operations = Mutex()
  private val mutableState = MutableStateFlow(GroupsListUiState(isLoading = true))
  val state = mutableState.asStateFlow()

  init {
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      operations.withLock {
        mutableState.update { it.copy(isRefreshing = true) }
        try {
          val saved = store.list()
          // Show the locally saved names even when an instance is unavailable.
          mutableState.update {
            it.copy(groups = saved.map { group -> group.toRow() }, isLoading = false)
          }
          var failed = false
          val summaries = mutableMapOf<Pair<String, String>, GroupListItem>()
          saved
            .groupBy { it.instanceUrl }
            .forEach { (instance, groups) ->
              try {
                val response =
                  withContext(Dispatchers.IO) {
                    TRPCClient(instance).groups(groups.map { it.groupId })
                  }
                response.forEach { group ->
                  summaries[instance to group.id] =
                    GroupListItem(
                      id = "$instance|${group.id}",
                      instanceUrl = instance,
                      groupId = group.id,
                      name = group.name,
                      participantCount = group.participantCount,
                    )
                }
              } catch (cancelled: CancellationException) {
                throw cancelled
              } catch (_: Exception) {
                failed = true
              }
            }
          mutableState.update {
            it.copy(
              groups =
                saved.map { group ->
                  (summaries[group.instanceUrl to group.groupId] ?: group.toRow()).copy(
                    section = group.section()
                  )
                },
              errorMessage = if (failed) message(R.string.groups_load_error) else null,
            )
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          mutableState.update { it.copy(errorMessage = message(R.string.groups_storage_error)) }
        } finally {
          mutableState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
      }
    }
  }

  fun addGroup(text: String) {
    viewModelScope.launch {
      operations.withLock {
        val defaultInstance =
          try {
            settings.defaultInstanceUrl.first()
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (_: Exception) {
            mutableState.update { it.copy(errorMessage = message(R.string.groups_storage_error)) }
            return@launch
          }
        val link = parseLink(text, defaultInstance)
        if (link == null) {
          mutableState.update { it.copy(errorMessage = message(R.string.groups_invalid_link)) }
          return@launch
        }
        mutableState.update { it.copy(isRefreshing = true, errorMessage = null) }
        try {
          val group =
            withContext(Dispatchers.IO) {
              TRPCClient(link.first).groups(listOf(link.second)).firstOrNull {
                it.id == link.second
              }
            }
          if (group == null) {
            mutableState.update {
              it.copy(errorMessage = message(R.string.groups_not_found), isRefreshing = false)
            }
            return@launch
          }
          store.add(
            RememberedGroup(instanceUrl = link.first, groupId = group.id, name = group.name)
          )
          refresh()
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          mutableState.update {
            it.copy(errorMessage = message(R.string.groups_add_error), isRefreshing = false)
          }
        }
      }
    }
  }

  suspend fun defaultInstance(): String = settings.defaultInstanceUrl.first()

  suspend fun setDefaultInstance(instance: String) {
    check(settings.setDefaultInstanceUrl(instance))
  }

  suspend fun defaultSplit(
    instance: String,
    id: String,
    participantIds: Collection<String>,
  ): DefaultSplit? = savedGroup(instance, id)?.defaultSplit?.validatedFor(participantIds)

  suspend fun saveDefaultSplit(instance: String, id: String, split: DefaultSplit) {
    store.setDefaultSplit(instance, id, split)
  }

  suspend fun identity(
    instance: String,
    id: String,
    participantIds: Collection<String>,
  ): ActiveParticipant? =
    decodeSelectionOrUnanswered(savedGroup(instance, id)?.activeParticipant)
      .resolveAgainst(participantIds)

  suspend fun actorId(instance: String, id: String, participantIds: Collection<String>): String? =
    identity(instance, id, participantIds).participantId

  suspend fun renameGroup(instance: String, id: String, name: String) {
    operations.withLock {
      val saved = savedGroup(instance, id)
      if (saved != null) store.update(saved.copy(name = name))
      refresh()
    }
  }

  suspend fun setIdentity(instance: String, id: String, selection: ActiveParticipant) {
    store.setActiveParticipant(instance, id, selection.encodeSelection())
  }

  /**
   * Returns the canonical instance the group was saved under, which callers should navigate with.
   */
  suspend fun rememberCreated(instance: String, id: String, name: String): String {
    return operations.withLock {
      store.add(RememberedGroup(instanceUrl = instance, groupId = id, name = name))
      refresh()
      savedGroup(instance, id)?.instanceUrl ?: canonical(instance)
    }
  }

  private suspend fun savedGroup(instance: String, id: String): RememberedGroup? =
    store.list().firstOrNull { it.instanceUrl == canonical(instance) && it.groupId == id }

  /** Two spellings of one server must not become two local rows with different answers. */
  private fun canonical(instance: String): String = InstanceUrl.normalize(instance) ?: instance

  fun star(group: GroupListItem) = changeGroup {
    store.setStarred(group.instanceUrl, group.groupId, group.section != GroupListSection.STARRED)
  }

  fun archive(group: GroupListItem) = changeGroup {
    store.setArchived(group.instanceUrl, group.groupId, group.section != GroupListSection.ARCHIVED)
  }

  fun forget(group: GroupListItem) = changeGroup { store.forget(group.instanceUrl, group.groupId) }

  private fun changeGroup(action: suspend () -> Unit) {
    viewModelScope.launch {
      operations.withLock {
        try {
          action()
          refresh()
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          mutableState.update { it.copy(errorMessage = message(R.string.groups_storage_error)) }
        }
      }
    }
  }

  private fun message(id: Int) = getApplication<Application>().getString(id)

  private fun RememberedGroup.toRow() =
    GroupListItem(
      id = "$instanceUrl|$groupId",
      instanceUrl = instanceUrl,
      groupId = groupId,
      name = name,
      section = section(),
    )

  private fun RememberedGroup.section() =
    when {
      isArchived -> GroupListSection.ARCHIVED
      isStarred -> GroupListSection.STARRED
      else -> GroupListSection.RECENT
    }
}

internal fun parseLink(
  input: String,
  defaultInstance: String = "https://spliit.app/",
): Pair<String, String>? {
  val text = input.trim()
  if (text.isEmpty()) return null
  if (!text.contains('/') && !text.contains(' ') && !text.contains(':'))
    return defaultInstance.trimEnd('/') to text
  val candidate = if (text.contains("://")) text else "https://$text"
  val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
  if (uri.scheme?.lowercase() != "https" || uri.host == null || uri.userInfo != null) return null
  val parts = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
  val index = parts.indexOf("groups")
  if (index < 0 || index + 1 >= parts.size) return null
  val prefix = parts.take(index).joinToString("/", prefix = if (index > 0) "/" else "")
  val authority = uri.rawAuthority.lowercase()
  return "${uri.scheme.lowercase()}://$authority$prefix" to parts[index + 1]
}
