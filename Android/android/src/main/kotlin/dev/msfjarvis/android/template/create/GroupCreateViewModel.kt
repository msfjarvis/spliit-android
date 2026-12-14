/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stable report keys; the screen resolves each through caller-supplied Android string resources.
 */
enum class GroupCreateReportKey {
  INVALID_INSTANCE_URL,
  NETWORK_FAILURE,
  SERVER_FAILURE,
  INVALID_RESPONSE,
}

data class GroupCreateUiState(
  val draft: GroupFormDraft = GroupFormDraft(),
  val instanceUrl: String = "https://spliit.app",
  val isSubmitting: Boolean = false,
  val showValidation: Boolean = false,
  val reportKey: GroupCreateReportKey? = null,
  val createdGroup: CreatedGroup? = null,
) {
  val problems: List<GroupFormDraft.Problem>
    get() = if (showValidation) draft.problems else emptyList()
}

internal fun newGroupDraft(
  locale: java.util.Locale = java.util.Locale.getDefault()
): GroupFormDraft {
  val currency = runCatching { java.util.Currency.getInstance(locale) }.getOrNull()
  return GroupFormDraft(
    currency = currency?.getSymbol(locale) ?: "$",
    currencyCode = currency?.currencyCode,
  )
}

/** Owns editable group form data, validation and the create-mutation lifecycle. */
class GroupCreateViewModel(
  application: Application,
  private val api: CreateGroupApi = HttpsCreateGroupApi(),
  defaultInstanceUrl: String = "https://spliit.app/",
) : AndroidViewModel(application) {
  private val mutableState =
    MutableStateFlow(GroupCreateUiState(draft = newGroupDraft(), instanceUrl = defaultInstanceUrl))
  val state = mutableState.asStateFlow()

  fun updateName(value: String) = updateDraft { it.copy(name = value) }

  fun updateCurrency(value: String) = updateDraft { it.copy(currency = value) }

  fun updateCurrencyCode(value: String) = updateDraft { it.copy(currencyCode = value) }

  fun useCurrency(symbol: String, code: String) = updateDraft {
    it.copy(currency = symbol, currencyCode = code)
  }

  fun useCustomSymbol() = updateDraft { it.copy(currencyCode = null) }

  fun updateInstanceUrl(value: String) {
    mutableState.update { it.copy(instanceUrl = value, reportKey = null, createdGroup = null) }
  }

  fun updateParticipantName(id: String, value: String) = updateDraft { draft ->
    draft.copy(
      participants =
        draft.participants
          .map { participant ->
            if (participant.id == id) participant.copy(name = value) else participant
          }
          .toMutableList()
    )
  }

  fun addParticipant() = updateDraft { draft ->
    draft.copy(participants = (draft.participants + ParticipantDraft()).toMutableList())
  }

  fun removeParticipant(id: String) = updateDraft { draft ->
    draft.copy(participants = draft.participants.filterNot { it.id == id }.toMutableList())
  }

  fun submit() {
    val current = mutableState.value
    if (current.isSubmitting || current.createdGroup != null) return
    val instance = normalizeInstanceUrl(current.instanceUrl)
    val validationProblems = current.draft.problems
    mutableState.update {
      it.copy(
        showValidation = true,
        reportKey = if (instance == null) GroupCreateReportKey.INVALID_INSTANCE_URL else null,
        createdGroup = null,
      )
    }
    if (validationProblems.isNotEmpty() || instance == null) return

    val formValues = current.draft.formValues()
    val request = CreateGroupRequest.from(formValues)
    mutableState.update { it.copy(isSubmitting = true, reportKey = null) }
    viewModelScope.launch {
      try {
        val groupId = withContext(Dispatchers.IO) { api.create(instance, request) }
        val created = CreatedGroup(id = groupId, name = formValues.name, instanceUrl = instance)
        mutableState.update { it.copy(createdGroup = created) }
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: CreateGroupApiException.Network) {
        mutableState.update { it.copy(reportKey = GroupCreateReportKey.NETWORK_FAILURE) }
      } catch (_: CreateGroupApiException.Server) {
        mutableState.update { it.copy(reportKey = GroupCreateReportKey.SERVER_FAILURE) }
      } catch (_: CreateGroupApiException.UnexpectedResponse) {
        mutableState.update { it.copy(reportKey = GroupCreateReportKey.INVALID_RESPONSE) }
      } catch (_: CreateGroupApiException.Decoding) {
        mutableState.update { it.copy(reportKey = GroupCreateReportKey.INVALID_RESPONSE) }
      } catch (_: Exception) {
        mutableState.update { it.copy(reportKey = GroupCreateReportKey.NETWORK_FAILURE) }
      } finally {
        mutableState.update { it.copy(isSubmitting = false) }
      }
    }
  }

  fun clearCreatedGroup() {
    mutableState.update { it.copy(createdGroup = null) }
  }

  private fun updateDraft(transform: (GroupFormDraft) -> GroupFormDraft) {
    mutableState.update {
      it.copy(
        draft = transform(it.draft),
        showValidation = it.showValidation,
        reportKey = null,
        createdGroup = null,
      )
    }
  }

  private fun normalizeInstanceUrl(value: String): String? {
    val candidate = value.trim().trimEnd('/')
    if (candidate.isEmpty()) return null
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() != "https" || uri.host.isNullOrBlank() || uri.userInfo != null)
      return null
    if (uri.query != null || uri.fragment != null) return null
    return candidate
  }
}
