/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class WearHomeActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      MaterialTheme {
        Box(Modifier.fillMaxSize()) {
          val link = rememberTextFieldState()
          var group by remember { mutableStateOf<WearGroup?>(null) }
          var selected by remember { mutableStateOf<WearParticipant?>(null) }
          var message by remember { mutableStateOf("") }
          var busy by remember { mutableStateOf(false) }
          val scope = rememberCoroutineScope()
          val repository = remember { WearRepository(applicationContext) }
          val snapshot by repository.snapshots.collectAsStateWithLifecycle(WearSnapshot())
          Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.setup_description))
            Text(stringResource(R.string.group_link_prompt))
            BasicTextField(
              state = link,
              modifier = Modifier.fillMaxWidth().background(Color(0xFF303030)).padding(8.dp),
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
            )
            Button(
              enabled = !busy && link.text.isNotBlank(),
              onClick = {
                scope.launch {
                  busy = true
                  message = getString(R.string.loading_group)
                  try {
                    group = repository.inspect(link.text.toString())
                    selected = null
                    message = getString(R.string.select_participant)
                  } catch (cancelled: CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    message = getString(R.string.load_group_failed)
                  } finally {
                    busy = false
                  }
                }
              },
            ) {
              Text(stringResource(R.string.load_group))
            }
            Text(message)
            group?.let { loaded ->
              Text(
                stringResource(
                  R.string.group_currency,
                  loaded.name,
                  loaded.currencyCode?.takeIf(String::isNotBlank) ?: loaded.currencySymbol,
                ),
                style = MaterialTheme.typography.titleMedium,
              )
              loaded.participants.forEach { participant ->
                RadioButton(
                  selected = selected?.id == participant.id,
                  onSelect = { selected = participant },
                  label = { Text(participant.name) },
                )
              }
              Button(
                enabled = selected != null && !busy,
                onClick = {
                  scope.launch {
                    busy = true
                    try {
                      val choice = selected ?: return@launch
                      repository.saveSelection(loaded, choice)
                      val refreshed = repository.refresh() == RefreshOutcome.UPDATED
                      RecentExpensesWidget().triggerUpdateAll(applicationContext)
                      ParticipantBalanceWidget().triggerUpdateAll(applicationContext)
                      message =
                        if (refreshed) getString(R.string.saved_synced)
                        else getString(R.string.saved_sync_retry)
                    } catch (cancelled: CancellationException) {
                      throw cancelled
                    } catch (error: Exception) {
                      message = getString(R.string.save_selection_failed)
                    } finally {
                      busy = false
                    }
                  }
                },
              ) {
                Text(stringResource(R.string.use_this_group))
              }
            }
            if (snapshot.groupName.isNotBlank()) {
              Text(
                stringResource(
                  R.string.current_group_participant,
                  snapshot.groupName,
                  snapshot.participantName,
                )
              )
              if (snapshot.recentExpenses.isEmpty()) {
                Text(snapshot.error ?: stringResource(R.string.no_recent_expenses))
              } else {
                Text(
                  stringResource(R.string.widget_recent_expenses),
                  style = MaterialTheme.typography.titleMedium,
                )
                snapshot.recentExpenses.forEach { expense ->
                  Text(
                    stringResource(
                      R.string.expense_summary,
                      expense.title,
                      formatMoney(expense.amount, snapshot.currencyCode, snapshot.currencySymbol),
                      expense.payer,
                    )
                  )
                }
              }
              if (snapshot.isFresh) {
                snapshot.participantBalance?.let {
                  Text(
                    stringResource(
                      R.string.your_balance,
                      formatMoney(it, snapshot.currencyCode, snapshot.currencySymbol),
                    )
                  )
                }
              }
              snapshot.error?.let { Text(stringResource(R.string.sync_issue, it)) }
              if (!snapshot.isFresh && snapshot.error == null) {
                Text(stringResource(R.string.saved_data_out_of_date))
              }
              Button(
                onClick = {
                  scope.launch {
                    busy = true
                    val refreshed = repository.refresh() == RefreshOutcome.UPDATED
                    message =
                      if (refreshed) getString(R.string.synced_from_spliit)
                      else getString(R.string.sync_failed)
                    RecentExpensesWidget().triggerUpdateAll(applicationContext)
                    ParticipantBalanceWidget().triggerUpdateAll(applicationContext)
                    busy = false
                  }
                },
                enabled = !busy,
              ) {
                Text(stringResource(R.string.refresh_now))
              }
            }
          }
        }
      }
    }
  }
}
