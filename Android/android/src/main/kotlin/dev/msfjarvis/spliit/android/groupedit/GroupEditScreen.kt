/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.groupedit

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.msfjarvis.spliit.android.create.GroupFormDraft
import dev.msfjarvis.spliit.android.create.ParticipantDraft

/** Resource identifiers supplied by app wiring; this feature does not depend on app resources. */
data class GroupEditStringIds(
  val title: Int,
  val name: Int,
  val currency: Int,
  val currencyCode: Int,
  val customCurrency: Int,
  val information: Int,
  val participants: Int,
  val addParticipant: Int,
  val removeParticipant: Int,
  val save: Int,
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
  val participantHasExpensesTitle: Int,
  val participantHasExpensesMessage: Int,
  val ok: Int,
  val networkFailure: Int,
  val serverFailure: Int,
  val invalidResponse: Int,
)

/** Connects lifecycle-aware ViewModel state to plain, testable group-edit content. */
@Composable
fun GroupEditRoute(
  viewModel: GroupEditViewModel,
  strings: GroupEditStringIds,
  onCancel: () -> Unit,
  onSaved: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  GroupEditScreen(
    state = state,
    strings = strings,
    onNameChange = viewModel::updateName,
    onCurrencyChange = viewModel::updateCurrency,
    onCurrencyCodeChange = { value ->
      if (value.isBlank()) viewModel.useCustomSymbol()
      else viewModel.useCurrency(state.draft.currency, value)
    },
    onCurrencySelected = { viewModel.useCurrency(it.symbol, it.code) },
    onCustomCurrency = viewModel::useCustomSymbol,
    onInformationChange = viewModel::updateInformation,
    onParticipantNameChange = viewModel::updateParticipantName,
    onAddParticipant = viewModel::addParticipant,
    onRemoveParticipant = viewModel::removeParticipant,
    onDismissBlockedParticipant = viewModel::dismissBlockedParticipant,
    onSave = viewModel::save,
    onCancel = onCancel,
    onSaved = onSaved,
    modifier = modifier,
  )
}

/** State-hoisted group editor; all mutable data and mutation effects come from callbacks. */
@Composable
fun GroupEditScreen(
  state: GroupEditUiState,
  strings: GroupEditStringIds,
  onNameChange: (String) -> Unit,
  onCurrencyChange: (String) -> Unit,
  onCurrencyCodeChange: (String) -> Unit,
  onCurrencySelected: (dev.msfjarvis.spliit.android.create.CurrencyOption) -> Unit,
  onCustomCurrency: () -> Unit,
  onInformationChange: (String) -> Unit,
  onParticipantNameChange: (String, String) -> Unit,
  onAddParticipant: () -> Unit,
  onRemoveParticipant: (String) -> Unit,
  onDismissBlockedParticipant: () -> Unit,
  onSave: () -> Unit,
  onCancel: () -> Unit,
  onSaved: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  LaunchedEffect(state.savedName) {
    state.savedName?.let(onSaved)
  }
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(strings.title)) },
        navigationIcon = {
          IconButton(onClick = onCancel, enabled = !state.isSaving) {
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
          if (!state.draft.usesCustomSymbol) {
            dev.msfjarvis.spliit.android.create.CurrencyCodeAutocomplete(
              value = state.draft.currencyCode.orEmpty(),
              label = stringResource(strings.currencyCode),
              onValueChange = onCurrencyCodeChange,
              onCurrencySelected = onCurrencySelected,
              isError = state.problems.contains(GroupFormDraft.Problem.CurrencyCodeInvalid),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          TextButton(onClick = onCustomCurrency, enabled = !state.isSaving) {
            Text(stringResource(strings.customCurrency))
          }
          OutlinedTextField(
            value = state.draft.information,
            onValueChange = onInformationChange,
            label = { Text(stringResource(strings.information)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 6,
          )
        }
      }
      item(key = "participants-heading") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            stringResource(strings.participants),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onAddParticipant, enabled = !state.isSaving) {
            Text(stringResource(strings.addParticipant), maxLines = 1)
          }
        }
      }
      items(state.draft.participants, key = ParticipantDraft::id) { participant ->
        ParticipantRow(
          participant = participant,
          state = state,
          strings = strings,
          onNameChange = { onParticipantNameChange(participant.id, it) },
          onRemove = { onRemoveParticipant(participant.id) },
        )
      }
      if (state.problems.isNotEmpty()) {
        item(key = "validation-errors") {
          Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            state.problems.forEach { problem ->
              Text(
                text = stringResource(strings.resourceFor(problem)),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }
      state.failure?.let { failure ->
        item(key = "save-error") {
          Text(
            text = stringResource(strings.resourceFor(failure)),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          )
        }
      }
      item(key = "actions") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onCancel, enabled = !state.isSaving) {
            Text(stringResource(strings.cancel))
          }
          Spacer(Modifier.size(8.dp))
          Button(
            onClick = onSave,
            enabled = !state.isSaving && state.savedName == null,
          ) {
            if (state.isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(stringResource(strings.save))
          }
        }
      }
    }
  }

  state.blockedParticipantName?.let { name ->
    AlertDialog(
      onDismissRequest = onDismissBlockedParticipant,
      title = { Text(stringResource(strings.participantHasExpensesTitle)) },
      text = { Text(stringResource(strings.participantHasExpensesMessage, name)) },
      confirmButton = {
        TextButton(onClick = onDismissBlockedParticipant) { Text(stringResource(strings.ok)) }
      },
    )
  }
}

@Composable
private fun ParticipantRow(
  participant: ParticipantDraft,
  state: GroupEditUiState,
  strings: GroupEditStringIds,
  onNameChange: (String) -> Unit,
  onRemove: () -> Unit,
) {
  val problem = state.problems.firstOrNull { it.participantIdOrNull() == participant.id }
  Column {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = participant.name,
        onValueChange = onNameChange,
        label = { Text(stringResource(strings.name)) },
        modifier = Modifier.weight(1f),
        singleLine = true,
        isError = problem != null,
      )
      Spacer(Modifier.size(8.dp))
      IconButton(onClick = onRemove, enabled = !state.isSaving) {
        Icon(Icons.Filled.Clear, contentDescription = stringResource(strings.removeParticipant))
      }
    }
    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
  }
}

private fun GroupEditStringIds.resourceFor(problem: GroupFormDraft.Problem): Int =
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

private fun GroupEditStringIds.resourceFor(failure: GroupEditFailure): Int =
  when (failure) {
    GroupEditFailure.NETWORK -> networkFailure
    GroupEditFailure.SERVER -> serverFailure
    GroupEditFailure.INVALID_RESPONSE -> invalidResponse
  }

private fun GroupFormDraft.Problem.participantIdOrNull(): String? =
  when (this) {
    is GroupFormDraft.Problem.ParticipantNameTooShort -> participantId
    is GroupFormDraft.Problem.ParticipantNameTooLong -> participantId
    is GroupFormDraft.Problem.DuplicateParticipantName -> participantId
    else -> null
  }
