/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.android.template.detail.GroupDetailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ActivityScreenState(
  val ui: ActivityLogUiState = ActivityLogUiState(isLoading = true),
  val names: Map<String, String> = emptyMap(),
)

class ActivityLogViewModel(private val instance: String, private val groupId: String) :
  ViewModel() {
  private val stateMutable = MutableStateFlow(ActivityScreenState())
  val state = stateMutable.asStateFlow()
  private val lock = Mutex()
  private val repository = ActivityLogRepository(instance)
  private var activities = emptyList<GroupActivity>()
  private var cursor = 0

  init {
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      lock.withLock {
        stateMutable.update { it.copy(ui = it.ui.copy(isLoading = true, error = null)) }
        try {
          val group =
            withContext(Dispatchers.IO) { GroupDetailApi(instance).groupDetails(groupId).group }
          stateMutable.update {
            it.copy(names = group.participants.associate { person -> person.id to person.name })
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          stateMutable.update {
            it.copy(ui = it.ui.copy(isLoading = false, error = ActivityLogError.GROUP))
          }
          return@withLock
        }
        try {
          val page = withContext(Dispatchers.IO) { repository.page(groupId) }
          activities = page.activities
          cursor = page.nextCursor
          stateMutable.update {
            it.copy(
              ui =
                ActivityLogUiState(sections = activitySections(activities), hasMore = page.hasMore)
            )
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          stateMutable.update {
            it.copy(ui = it.ui.copy(isLoading = false, error = ActivityLogError.ACTIVITY))
          }
        }
      }
    }
  }

  fun loadMore() {
    viewModelScope.launch {
      lock.withLock {
        if (!stateMutable.value.ui.hasMore) return@withLock
        stateMutable.update { it.copy(ui = it.ui.copy(isLoadingMore = true)) }
        try {
          val page = withContext(Dispatchers.IO) { repository.page(groupId, cursor) }
          activities = (activities + page.activities).distinctBy { it.id }
          cursor = page.nextCursor
          stateMutable.update {
            it.copy(
              ui =
                it.ui.copy(
                  sections = activitySections(activities),
                  hasMore = page.hasMore,
                  isLoadingMore = false,
                )
            )
          }
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          stateMutable.update {
            it.copy(ui = it.ui.copy(isLoadingMore = false, error = ActivityLogError.ACTIVITY))
          }
        }
      }
    }
  }
}
