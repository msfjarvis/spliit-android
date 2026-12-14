/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.groupedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.msfjarvis.android.template.create.GroupFormDraft
import dev.msfjarvis.android.template.create.GroupFormValues
import dev.msfjarvis.android.template.create.ParticipantDraft
import dev.msfjarvis.android.template.detail.GroupDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GroupEditUiState(
  val draft: GroupFormDraft,
  val participantsWithExpenses: Set<String> = emptySet(),
  val isSaving: Boolean = false,
  val showValidation: Boolean = false,
  val failure: GroupEditFailure? = null,
  val blockedParticipantName: String? = null,
  val savedName: String? = null,
) {
  val problems: List<GroupFormDraft.Problem>
    get() = if (showValidation) draft.problems else emptyList()
}

enum class GroupEditFailure {
  NETWORK,
  SERVER,
  INVALID_RESPONSE,
}

/** Owns an existing group's editable fields and the `groups.update` mutation lifecycle. */
class GroupEditViewModel(
  private val instanceUrl: String,
  private val group: GroupDetail,
  participantsWithExpenses: Set<String>,
  private val actorId: String? = null,
  private val api: GroupUpdateApi = HttpsGroupUpdateApi(),
) : ViewModel() {
  private val mutableState =
    MutableStateFlow(
      GroupEditUiState(
        draft =
          GroupFormDraft(
            name = group.name,
            currency = group.currency,
            currencyCode = group.currencyCode,
            information = group.information.orEmpty(),
            participants =
              group.participants
                .map { ParticipantDraft(serverId = it.id, name = it.name) }
                .toMutableList(),
          ),
        participantsWithExpenses = participantsWithExpenses.toSet(),
      )
    )
  val state = mutableState.asStateFlow()

  fun updateName(value: String) = updateDraft { it.copy(name = value) }

  fun updateCurrency(value: String) = updateDraft { it.copy(currency = value) }

  fun useCurrency(symbol: String, code: String) = updateDraft {
    it.copy(currency = symbol, currencyCode = code)
  }

  fun useCustomSymbol() = updateDraft { it.copy(currencyCode = null) }

  fun updateInformation(value: String) = updateDraft { it.copy(information = value) }

  fun updateParticipantName(id: String, value: String) = updateDraft { draft ->
    draft.copy(
      participants =
        draft.participants.map { if (it.id == id) it.copy(name = value) else it }.toMutableList()
    )
  }

  fun addParticipant() = updateDraft { draft ->
    draft.copy(participants = (draft.participants + ParticipantDraft()).toMutableList())
  }

  fun removeParticipant(id: String) {
    val current = mutableState.value
    val participant = current.draft.participants.firstOrNull { it.id == id } ?: return
    if (participant.serverId?.let(current.participantsWithExpenses::contains) == true) {
      mutableState.update { it.copy(blockedParticipantName = participant.name) }
      return
    }
    updateDraft { draft ->
      draft.copy(participants = draft.participants.filterNot { it.id == id }.toMutableList())
    }
  }

  fun dismissBlockedParticipant() = mutableState.update { it.copy(blockedParticipantName = null) }

  fun dismissFailure() = mutableState.update { it.copy(failure = null) }

  fun save() {
    val current = mutableState.value
    if (current.isSaving || current.savedName != null) return
    mutableState.update { it.copy(showValidation = true, failure = null) }
    if (!current.draft.isValid) return

    // An omitted optional leaves the old column untouched on update.
    val values: GroupFormValues =
      current.draft.formValues().copy(information = current.draft.information.trim())
    mutableState.update { it.copy(isSaving = true, failure = null) }
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          api.update(instanceUrl, group.id, values, actorId)
        }
        mutableState.update { it.copy(savedName = values.name) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: GroupUpdateApiException.Network) {
        mutableState.update { it.copy(failure = GroupEditFailure.NETWORK) }
      } catch (_: GroupUpdateApiException.Server) {
        mutableState.update { it.copy(failure = GroupEditFailure.SERVER) }
      } catch (_: GroupUpdateApiException.UnexpectedResponse) {
        mutableState.update { it.copy(failure = GroupEditFailure.INVALID_RESPONSE) }
      } catch (_: GroupUpdateApiException.Decoding) {
        mutableState.update { it.copy(failure = GroupEditFailure.INVALID_RESPONSE) }
      } catch (_: Exception) {
        mutableState.update { it.copy(failure = GroupEditFailure.NETWORK) }
      } finally {
        mutableState.update { it.copy(isSaving = false) }
      }
    }
  }

  private fun updateDraft(transform: (GroupFormDraft) -> GroupFormDraft) {
    mutableState.update { current ->
      if (current.isSaving || current.savedName != null) current
      else
        current.copy(
          draft = transform(current.draft),
          failure = null,
          blockedParticipantName = null,
        )
    }
  }
}
