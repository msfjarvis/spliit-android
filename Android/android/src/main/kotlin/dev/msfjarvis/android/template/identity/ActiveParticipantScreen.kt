/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.identity

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Group member shown by the identity picker. */
data class IdentityParticipant(val id: String, val name: String)

/** Resource IDs are supplied by the host so this feature does not own shared string catalogues. */
data class ActiveParticipantStrings(
  @param:StringRes val title: Int,
  @param:StringRes val nobody: Int,
  @param:StringRes val localPrivacyNote: Int,
  @param:StringRes val sharedPhoneNote: Int,
  @param:StringRes val cancel: Int,
)

/**
 * Stateless identity picker. The host owns persisted state and handles selection/dismissal. Pass
 * null for an unanswered selection; [ActiveParticipant.Nobody] is a distinct selected row.
 */
@Composable
fun ActiveParticipantScreen(
  participants: List<IdentityParticipant>,
  selection: ActiveParticipant?,
  onSelect: (ActiveParticipant) -> Unit,
  onCancel: () -> Unit,
  strings: ActiveParticipantStrings,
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
    LazyColumn(modifier = Modifier.padding(contentPadding)) {
      item(key = "local-privacy-note") {
        Text(
          text = stringResource(strings.localPrivacyNote),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
      }
      items(participants, key = { it.id }) { participant ->
        val choice = ActiveParticipant.Participant(participant.id)
        ChoiceRow(
          label = participant.name,
          selected = selection == choice,
          onClick = { onSelect(choice) },
        )
        HorizontalDivider()
      }
      item(key = "nobody-choice") {
        ChoiceRow(
          label = stringResource(strings.nobody),
          selected = selection == ActiveParticipant.Nobody,
          onClick = { onSelect(ActiveParticipant.Nobody) },
        )
        Text(
          text = stringResource(strings.sharedPhoneNote),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
  }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    RadioButton(selected = selected, onClick = onClick)
  }
}

@Preview
@Composable
private fun ChoiceRowPreview() {
  Column {
    ChoiceRow(label = "Ana", selected = true, onClick = {})
    ChoiceRow(label = "Nobody", selected = false, onClick = {})
  }
}

@Preview
@Composable
private fun ActiveParticipantScreenPreview() {
  ActiveParticipantScreen(
    participants = listOf(IdentityParticipant("ana", "Ana"), IdentityParticipant("bruno", "Bruno")),
    selection = ActiveParticipant.Participant("ana"),
    onSelect = {},
    onCancel = {},
    strings =
      ActiveParticipantStrings(
        title = android.R.string.dialog_alert_title,
        nobody = android.R.string.cancel,
        localPrivacyNote = android.R.string.ok,
        sharedPhoneNote = android.R.string.ok,
        cancel = android.R.string.cancel,
      ),
  )
}
