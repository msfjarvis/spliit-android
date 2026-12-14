/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Resource IDs required by [GroupCreateScreen], kept outside the form and its state holder. */
data class GroupCreateStringIds(
  val title: Int,
  val name: Int,
  val currency: Int,
  val currencyCode: Int,
  val instanceUrl: Int,
  val participants: Int,
  val addParticipant: Int,
  val removeParticipant: Int,
  val submit: Int,
  val cancel: Int,
  val nameTooShort: Int,
  val nameTooLong: Int,
  val currencyMissing: Int,
  val currencyTooLong: Int,
  val currencyCodeInvalid: Int,
  val noParticipants: Int,
  val participantNameTooShort: Int,
  val participantNameTooLong: Int,
  val duplicateParticipantName: Int,
  val invalidInstanceUrl: Int,
  val networkFailure: Int,
  val serverFailure: Int,
  val invalidResponse: Int,
  val created: Int,
  val createdId: Int,
  val createdInstance: Int,
)

/** Collects durable screen state and connects the stateless form to its ViewModel. */
@Composable
fun GroupCreateRoute(
  viewModel: GroupCreateViewModel,
  strings: GroupCreateStringIds,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  GroupCreateScreen(
    state = state,
    strings = strings,
    onNameChange = viewModel::updateName,
    onCurrencyChange = viewModel::updateCurrency,
    onCurrencyCodeChange = viewModel::updateCurrencyCode,
    onCurrencySelected = { viewModel.useCurrency(it.symbol, it.code) },
    onInstanceUrlChange = viewModel::updateInstanceUrl,
    onParticipantNameChange = viewModel::updateParticipantName,
    onAddParticipant = viewModel::addParticipant,
    onRemoveParticipant = viewModel::removeParticipant,
    onSubmit = viewModel::submit,
    onCancel = onCancel,
    modifier = modifier,
  )
}

/**
 * Stateless group-creation form. State, mutation lifecycle, and cancellation belong to the caller.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupCreateScreen(
  state: GroupCreateUiState,
  strings: GroupCreateStringIds,
  onNameChange: (String) -> Unit,
  onCurrencyChange: (String) -> Unit,
  onCurrencyCodeChange: (String) -> Unit,
  onCurrencySelected: (CurrencyOption) -> Unit,
  onInstanceUrlChange: (String) -> Unit,
  onParticipantNameChange: (String, String) -> Unit,
  onAddParticipant: () -> Unit,
  onRemoveParticipant: (String) -> Unit,
  onSubmit: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(strings.title)) },
        navigationIcon = {
          IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(strings.cancel))
          }
        },
      )
    },
  ) { contentPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(contentPadding),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "group-fields") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedTextField(
            value = state.draft.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(strings.name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError =
              state.problems.any {
                it == GroupFormDraft.Problem.NameTooShort ||
                  it == GroupFormDraft.Problem.NameTooLong
              },
          )
          OutlinedTextField(
            value = state.draft.currency,
            onValueChange = onCurrencyChange,
            label = { Text(stringResource(strings.currency)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError =
              state.problems.any {
                it == GroupFormDraft.Problem.CurrencyMissing ||
                  it == GroupFormDraft.Problem.CurrencyTooLong
              },
          )
          CurrencyCodeAutocomplete(
            value = state.draft.currencyCode.orEmpty(),
            label = stringResource(strings.currencyCode),
            onValueChange = onCurrencyCodeChange,
            onCurrencySelected = onCurrencySelected,
            isError = state.problems.contains(GroupFormDraft.Problem.CurrencyCodeInvalid),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = state.instanceUrl,
            onValueChange = onInstanceUrlChange,
            label = { Text(stringResource(strings.instanceUrl)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = state.reportKey == GroupCreateReportKey.INVALID_INSTANCE_URL,
          )
        }
      }
      item(key = "participants-heading") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(strings.participants), style = MaterialTheme.typography.titleMedium)
          TextButton(onClick = onAddParticipant, enabled = !state.isSubmitting) {
            Text(stringResource(strings.addParticipant))
          }
        }
      }
      items(state.draft.participants, key = { it.id }) { participant ->
        val participantProblem =
          state.problems.firstOrNull {
            when (it) {
              is GroupFormDraft.Problem.ParticipantNameTooShort ->
                it.participantId == participant.id
              is GroupFormDraft.Problem.ParticipantNameTooLong -> it.participantId == participant.id
              is GroupFormDraft.Problem.DuplicateParticipantName ->
                it.participantId == participant.id
              else -> false
            }
          }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = participant.name,
            onValueChange = { onParticipantNameChange(participant.id, it) },
            label = { Text(stringResource(strings.name)) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            isError = participantProblem != null,
          )
          Spacer(Modifier.size(8.dp))
          IconButton(
            onClick = { onRemoveParticipant(participant.id) },
            enabled = !state.isSubmitting,
          ) {
            Icon(
              Icons.Filled.Clear,
              contentDescription = stringResource(strings.removeParticipant),
            )
          }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
      }
      if (state.problems.isNotEmpty()) {
        item(key = "validation-errors") {
          Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            state.problems.forEach { problem ->
              val resourceId = strings.resourceFor(problem)
              val participantName = problem.participantName(state.draft)
              Text(
                text =
                  if (participantName == null) stringResource(resourceId)
                  else stringResource(resourceId, participantName),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }
      state.reportKey?.let { reportKey ->
        item(key = "create-error") {
          Text(
            stringResource(strings.resourceFor(reportKey)),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          )
        }
      }
      state.createdGroup?.let { group ->
        item(key = "create-success") {
          Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
              stringResource(strings.created, group.name),
              color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(strings.createdId, group.id))
            Text(stringResource(strings.createdInstance, group.instanceUrl))
          }
        }
      }
      item(key = "create-actions") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onCancel) {
            Text(stringResource(strings.cancel))
          }
          Spacer(Modifier.size(8.dp))
          Button(onClick = onSubmit, enabled = !state.isSubmitting && state.createdGroup == null) {
            if (state.isSubmitting) {
              CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
              Text(stringResource(strings.submit))
            }
          }
        }
      }
    }
  }
}

private fun GroupCreateStringIds.resourceFor(problem: GroupFormDraft.Problem): Int =
  when (problem) {
    GroupFormDraft.Problem.NameTooShort -> nameTooShort
    GroupFormDraft.Problem.NameTooLong -> nameTooLong
    GroupFormDraft.Problem.CurrencyMissing -> currencyMissing
    GroupFormDraft.Problem.CurrencyTooLong -> currencyTooLong
    GroupFormDraft.Problem.CurrencyCodeInvalid -> currencyCodeInvalid
    GroupFormDraft.Problem.NoParticipants -> noParticipants
    is GroupFormDraft.Problem.ParticipantNameTooShort -> participantNameTooShort
    is GroupFormDraft.Problem.ParticipantNameTooLong -> participantNameTooLong
    is GroupFormDraft.Problem.DuplicateParticipantName -> duplicateParticipantName
  }

private fun GroupCreateStringIds.resourceFor(key: GroupCreateReportKey): Int =
  when (key) {
    GroupCreateReportKey.INVALID_INSTANCE_URL -> invalidInstanceUrl
    GroupCreateReportKey.NETWORK_FAILURE -> networkFailure
    GroupCreateReportKey.SERVER_FAILURE -> serverFailure
    GroupCreateReportKey.INVALID_RESPONSE -> invalidResponse
  }

private fun GroupFormDraft.Problem.participantName(draft: GroupFormDraft): String? {
  val participantId =
    when (this) {
      is GroupFormDraft.Problem.ParticipantNameTooShort -> participantId
      is GroupFormDraft.Problem.ParticipantNameTooLong -> participantId
      is GroupFormDraft.Problem.DuplicateParticipantName -> participantId
      else -> return null
    }
  return draft.participants.firstOrNull { it.id == participantId }?.name
}
