/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.identity

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.R

/** Strings used by the automatic identity prompt; supplied by the app's resource catalogue. */
data class ActiveParticipantPromptStrings(
  @param:StringRes val message: Int,
  @param:StringRes val nobody: Int,
  @param:StringRes val notNow: Int,
)

/** Whether an unanswered identity should be prompted for during this visit to a group. */
fun shouldPromptForIdentity(
  selection: ActiveParticipant?,
  participantCount: Int,
  wasDeclined: Boolean,
): Boolean = selection == null && participantCount > 0 && !wasDeclined

/**
 * Automatically asks once when a group with members has no saved identity. Declining only
 * suppresses the prompt for this composition/saveable visit; the identity picker remains available
 * for an explicit choice later.
 */
@Composable
fun ActiveParticipantPrompt(
  groupKey: String,
  participants: List<IdentityParticipant>,
  selection: ActiveParticipant?,
  onSelect: (ActiveParticipant) -> Unit,
  strings: ActiveParticipantPromptStrings,
  modifier: Modifier = Modifier,
) {
  var wasDeclined by rememberSaveable(groupKey) { mutableStateOf(false) }
  if (!shouldPromptForIdentity(selection, participants.size, wasDeclined)) return

  AlertDialog(
    modifier = modifier,
    onDismissRequest = { wasDeclined = true },
    title = { Text(stringResource(R.string.identity_title)) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(strings.message), modifier = Modifier.padding(bottom = 8.dp))
        participants.forEach { participant ->
          TextButton(
            onClick = { onSelect(ActiveParticipant.Participant(participant.id)) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(participant.name)
          }
        }
        TextButton(
          onClick = { onSelect(ActiveParticipant.Nobody) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(stringResource(strings.nobody))
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = { wasDeclined = true }) { Text(stringResource(strings.notNow)) }
    },
  )
}
