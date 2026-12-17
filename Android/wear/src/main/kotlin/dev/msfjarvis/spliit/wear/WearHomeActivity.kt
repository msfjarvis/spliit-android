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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.Text
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class WearHomeActivity : ComponentActivity(), DataClient.OnDataChangedListener {
  private val phoneGroups by lazy { PhoneGroupSync(applicationContext) }

  override fun onDataChanged(events: DataEventBuffer) {
    val copied =
      try {
        events.map { event ->
          val item = event.dataItem
          val dataMap =
            if (event.type == DataEvent.TYPE_CHANGED && item.uri.path == GROUPS_PATH) {
              try {
                com.google.android.gms.wearable.DataMapItem.fromDataItem(item).dataMap
              } catch (_: Exception) {
                null
              }
            } else null
          PhoneGroupSync.copyDataItem(
            item.uri,
            event.type,
            dataMap?.getString("groups"),
            dataMap?.let { if (it.containsKey("revision")) it.getLong("revision") else null },
            dataMap?.getString("requestId"),
            dataMap?.getString("epoch"),
          )
        }
      } finally {
        events.release()
      }
    copied.forEach { event ->
      lifecycleScope.launch {
        try {
          phoneGroups.receive(event)
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          // Ignore invalid or disconnected DataItems without affecting the listener.
        }
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        val dataClient =
          com.google.android.gms.wearable.Wearable.getDataClient(this@WearHomeActivity)
        try {
          dataClient.addListener(this@WearHomeActivity).await()
          try {
            phoneGroups.loadInitial()
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (_: Exception) {
            // Keep the live listener active and continue serving the cached snapshot.
          }
          try {
            phoneGroups.requestSnapshot()
          } catch (cancelled: CancellationException) {
            throw cancelled
          } catch (_: Exception) {
            // A failed startup request must not tear down the listener.
          }
          kotlinx.coroutines.awaitCancellation()
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          // The screen remains usable with its last cached snapshot.
        } finally {
          dataClient.removeListener(this@WearHomeActivity)
        }
      }
    }
    setContent {
      MaterialTheme {
        Box(Modifier.fillMaxSize()) {
          val groups by phoneGroups.groups.collectAsStateWithLifecycle(emptyList())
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
            Button(
              enabled = !busy,
              onClick = {
                scope.launch {
                  busy = true
                  try {
                    message =
                      when (phoneGroups.requestSnapshot()) {
                        SnapshotRequestResult.UPDATED -> getString(R.string.synced_from_spliit)
                        SnapshotRequestResult.NOT_CONNECTED -> getString(R.string.sync_failed)
                        SnapshotRequestResult.TIMED_OUT -> getString(R.string.sync_failed)
                      }
                  } catch (cancelled: CancellationException) {
                    throw cancelled
                  } catch (_: Exception) {
                    message = getString(R.string.sync_failed)
                  } finally {
                    busy = false
                  }
                }
              },
            ) {
              Text(stringResource(R.string.refresh_now))
            }
            if (groups.isEmpty()) Text(stringResource(R.string.no_phone_groups))
            groups.forEach { synced ->
              Button(
                enabled = !busy,
                onClick = {
                  scope.launch {
                    busy = true
                    message = getString(R.string.loading_group)
                    try {
                      val loaded = repository.inspect(synced.instanceUrl, synced.groupId)
                      group = loaded
                      selected = preferredParticipant(synced, loaded.participants)
                      message =
                        if (selected == null) getString(R.string.select_participant)
                        else getString(R.string.phone_participant_selected)
                    } catch (cancelled: CancellationException) {
                      throw cancelled
                    } catch (_: Exception) {
                      message = getString(R.string.load_group_failed)
                    } finally {
                      busy = false
                    }
                  }
                },
              ) {
                Text(synced.name)
              }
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
                    try {
                      val refreshed = repository.refresh() == RefreshOutcome.UPDATED
                      message =
                        if (refreshed) getString(R.string.synced_from_spliit)
                        else getString(R.string.sync_failed)
                      RecentExpensesWidget().triggerUpdateAll(applicationContext)
                      ParticipantBalanceWidget().triggerUpdateAll(applicationContext)
                    } catch (cancelled: CancellationException) {
                      throw cancelled
                    } catch (_: Exception) {
                      message = getString(R.string.sync_failed)
                    } finally {
                      busy = false
                    }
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
