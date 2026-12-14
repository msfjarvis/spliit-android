/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.balances

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.spliit.android.detail.GroupDetail
import dev.msfjarvis.spliit.android.detail.GroupDetailApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FinanceScreenState(
  val group: GroupDetail? = null,
  val finance: GroupFinanceUiState =
    GroupFinanceUiState(isLoadingBalances = true, isLoadingStats = true),
)

class GroupFinanceViewModel(
  private val instance: String,
  private val groupId: String,
  private val errorMessage: String,
  private val resolveActor: suspend (GroupDetail) -> String?,
) : ViewModel() {
  private val mutableState = MutableStateFlow(FinanceScreenState())
  val state = mutableState.asStateFlow()
  private var refreshJob: Job? = null
  private var lastObservedRefreshVersion: Int? = null

  init {
    refresh()
  }

  /** Applies each navigation-driven refresh version once; the initial load already refreshes. */
  fun refreshForVersion(version: Int) {
    val previous = lastObservedRefreshVersion
    lastObservedRefreshVersion = version
    if (previous != null && previous != version) refresh()
  }

  fun refresh() {
    refreshJob?.cancel()
    refreshJob = viewModelScope.launch {
      mutableState.update {
        it.copy(
          finance =
            it.finance.copy(
              isLoadingBalances = true,
              isLoadingStats = true,
              balancesError = null,
              statsError = null,
            )
        )
      }
      try {
        val group =
          withContext(Dispatchers.IO) { GroupDetailApi(instance).groupDetails(groupId).group }
        mutableState.update { it.copy(group = group) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        mutableState.update {
          it.copy(
            finance =
              it.finance.copy(
                isLoadingBalances = false,
                isLoadingStats = false,
                balancesError = errorMessage,
                statsError = errorMessage,
              )
          )
        }
        return@launch
      }
      val repository = GroupFinanceRepository(instance)
      try {
        val balances = withContext(Dispatchers.IO) { repository.balances(groupId) }
        mutableState.update {
          it.copy(finance = it.finance.copy(balances = balances, isLoadingBalances = false))
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        mutableState.update {
          it.copy(
            finance = it.finance.copy(balancesError = errorMessage, isLoadingBalances = false)
          )
        }
      }
      try {
        val group = requireNotNull(mutableState.value.group)
        val actorId = resolveActor(group)
        val stats = withContext(Dispatchers.IO) { repository.stats(groupId, actorId) }
        mutableState.update {
          it.copy(
            finance =
              it.finance.copy(stats = stats, statsUnavailable = false, isLoadingStats = false)
          )
        }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: GroupFinanceServerException) {
        mutableState.update {
          it.copy(
            finance =
              it.finance.copy(
                statsUnavailable = error.isUnknownProcedure,
                statsError = if (error.isUnknownProcedure) null else errorMessage,
                isLoadingStats = false,
              )
          )
        }
      } catch (_: Exception) {
        mutableState.update {
          it.copy(finance = it.finance.copy(statsError = errorMessage, isLoadingStats = false))
        }
      }
    }
  }
}
