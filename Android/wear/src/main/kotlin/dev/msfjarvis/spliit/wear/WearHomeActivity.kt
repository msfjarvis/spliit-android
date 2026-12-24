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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OutlinedButton
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val SpliitWearColorScheme =
  ColorScheme(
    primary = Color(0xFF84E8B2),
    primaryDim = Color(0xFF63C992),
    primaryContainer = Color(0xFF1E352A),
    onPrimary = Color(0xFF072417),
    onPrimaryContainer = Color(0xFF8CEEB8),
    secondary = Color(0xFFA7D8BE),
    secondaryDim = Color(0xFF84B89D),
    secondaryContainer = Color(0xFF24332C),
    onSecondary = Color(0xFF102A1D),
    onSecondaryContainer = Color(0xFFD5EFE0),
    tertiary = Color(0xFFFFD180),
    tertiaryDim = Color(0xFFD9AE62),
    tertiaryContainer = Color(0xFF3A2E1A),
    onTertiary = Color(0xFF2B1F08),
    onTertiaryContainer = Color(0xFFFFE4B5),
    surfaceContainerLow = Color(0xFF14181B),
    surfaceContainer = Color(0xFF21262A),
    surfaceContainerHigh = Color(0xFF2B3137),
    onSurface = Color(0xFFF3F5F7),
    onSurfaceVariant = Color(0xFFB4BCC2),
    outline = Color(0xFF566069),
    outlineVariant = Color(0xFF394047),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF3F5F7),
    error = Color(0xFFE97254),
    errorDim = Color(0xFFC75B40),
    errorContainer = Color(0xFF3B221C),
    onError = Color(0xFF2D0E07),
    onErrorContainer = Color(0xFFFFB5A0),
  )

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
      val groups by phoneGroups.groups.collectAsStateWithLifecycle(emptyList())
      var pendingGroup by remember { mutableStateOf<WearGroup?>(null) }
      var selectedParticipant by remember { mutableStateOf<WearParticipant?>(null) }
      var statusMessage by remember { mutableStateOf("") }
      var busy by remember { mutableStateOf(false) }
      val scope = rememberCoroutineScope()
      val repository = remember { WearRepository(applicationContext) }
      val snapshot by repository.snapshots.collectAsStateWithLifecycle(WearSnapshot())

      SpliitWearTheme {
        WearHomeScreen(
          snapshot = snapshot,
          groups = WearPhoneGroups(groups),
          pendingGroup = pendingGroup,
          selectedParticipant = selectedParticipant,
          statusMessage = statusMessage,
          busy = busy,
          onRefresh = {
            scope.launch {
              busy = true
              try {
                val phoneResult = phoneGroups.requestSnapshot()
                if (snapshot.groupId.isNotBlank()) {
                  val refreshed = repository.refresh() == RefreshOutcome.UPDATED
                  WearWidgetUpdater.refreshAll(applicationContext)
                  statusMessage =
                    if (refreshed) getString(R.string.synced_from_spliit)
                    else getString(R.string.sync_failed)
                } else {
                  statusMessage =
                    when (phoneResult) {
                      SnapshotRequestResult.UPDATED -> getString(R.string.synced_from_spliit)
                      SnapshotRequestResult.NOT_CONNECTED,
                      SnapshotRequestResult.TIMED_OUT -> getString(R.string.sync_failed)
                    }
                }
              } catch (cancelled: CancellationException) {
                throw cancelled
              } catch (_: Exception) {
                statusMessage = getString(R.string.sync_failed)
              } finally {
                busy = false
              }
            }
          },
          onGroupClick = { synced ->
            scope.launch {
              busy = true
              statusMessage = getString(R.string.loading_group)
              try {
                val loaded = repository.inspect(synced.instanceUrl, synced.groupId)
                pendingGroup = loaded
                selectedParticipant = preferredParticipant(synced, loaded.participants)
                statusMessage =
                  if (selectedParticipant == null) getString(R.string.select_participant)
                  else getString(R.string.phone_participant_selected)
              } catch (cancelled: CancellationException) {
                throw cancelled
              } catch (_: Exception) {
                statusMessage = getString(R.string.load_group_failed)
              } finally {
                busy = false
              }
            }
          },
          onSelectParticipant = { selectedParticipant = it },
          onCancelParticipantPicker = {
            pendingGroup = null
            selectedParticipant = null
            statusMessage = ""
          },
          onConfirmSelection = {
            scope.launch {
              busy = true
              try {
                val loaded = pendingGroup ?: return@launch
                val choice = selectedParticipant ?: return@launch
                repository.saveSelection(loaded, choice)
                val refreshed = repository.refresh() == RefreshOutcome.UPDATED
                WearWidgetUpdater.refreshAll(applicationContext)
                pendingGroup = null
                statusMessage =
                  if (refreshed) getString(R.string.saved_synced)
                  else getString(R.string.saved_sync_retry)
              } catch (cancelled: CancellationException) {
                throw cancelled
              } catch (_: Exception) {
                statusMessage = getString(R.string.save_selection_failed)
              } finally {
                busy = false
              }
            }
          },
        )
      }
    }
  }
}

@Immutable internal data class WearPhoneGroups(val items: List<PhoneGroup>)

@Composable
internal fun SpliitWearTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = SpliitWearColorScheme, content = content)
}

@Composable
internal fun WearHomeScreen(
  snapshot: WearSnapshot,
  groups: WearPhoneGroups,
  pendingGroup: WearGroup?,
  selectedParticipant: WearParticipant?,
  statusMessage: String,
  busy: Boolean,
  onRefresh: () -> Unit,
  onGroupClick: (PhoneGroup) -> Unit,
  onSelectParticipant: (WearParticipant) -> Unit,
  onCancelParticipantPicker: () -> Unit,
  onConfirmSelection: () -> Unit,
) {
  val columnState = rememberTransformingLazyColumnState()
  val transformationSpec = rememberTransformationSpec()
  val overscrollEffect = rememberOverscrollEffect()
  val isScrollCapture = LocalScrollCaptureInProgress.current

  AppScaffold {
    ScreenScaffold(
      scrollState = columnState,
      scrollIndicator = {
        if (!isScrollCapture) {
          ScrollIndicator(state = columnState, modifier = Modifier.align(Alignment.CenterEnd))
        }
      },
      edgeButton = {
        val edgeModifier =
          Modifier.scrollable(
            columnState,
            orientation = Orientation.Vertical,
            reverseDirection = true,
            overscrollEffect = overscrollEffect,
          )
        if (pendingGroup != null) {
          EdgeButton(
            onClick = onConfirmSelection,
            enabled = selectedParticipant != null && !busy,
            modifier = edgeModifier,
          ) {
            Text(
              text = stringResource(R.string.use_this_group),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          EdgeButton(onClick = onRefresh, enabled = !busy, modifier = edgeModifier) {
            Text(
              text = stringResource(R.string.refresh_now),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      },
    ) { contentPadding ->
      TransformingLazyColumn(
        state = columnState,
        contentPadding = contentPadding,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize(),
      ) {
        if (pendingGroup != null) {
          item(key = "picker-header") {
            ListHeader(
              modifier =
                Modifier.fillMaxWidth()
                  .transformedHeight(this, transformationSpec)
                  .minimumVerticalContentPadding(
                    ListHeaderDefaults.minimumTopListContentPadding,
                    ListHeaderDefaults.minimumBottomListContentPadding,
                  ),
              transformation = SurfaceTransformation(transformationSpec),
            ) {
              Text(
                text =
                  stringResource(
                    R.string.group_currency,
                    pendingGroup.name,
                    pendingGroup.currencyCode?.takeIf(String::isNotBlank)
                      ?: pendingGroup.currencySymbol,
                  ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (statusMessage.isNotBlank()) {
            item(key = "picker-status") {
              Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }

          items(items = pendingGroup.participants, key = { "participant-${it.id}" }) { participant
            ->
            RadioButton(
              selected = selectedParticipant?.id == participant.id,
              onSelect = { onSelectParticipant(participant) },
              enabled = !busy,
              transformation = SurfaceTransformation(transformationSpec),
              modifier =
                Modifier.fillMaxWidth()
                  .transformedHeight(this, transformationSpec)
                  .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
              label = {
                Text(text = participant.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
              },
            )
          }

          item(key = "picker-back") {
            OutlinedButton(
              onClick = onCancelParticipantPicker,
              enabled = !busy,
              transformation = SurfaceTransformation(transformationSpec),
              modifier =
                Modifier.fillMaxWidth()
                  .transformedHeight(this, transformationSpec)
                  .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
            ) {
              Text(
                text = stringResource(R.string.wear_back_to_groups),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        } else {
          item(key = "home-header") {
            ListHeader(
              modifier =
                Modifier.fillMaxWidth()
                  .transformedHeight(this, transformationSpec)
                  .minimumVerticalContentPadding(
                    ListHeaderDefaults.minimumTopListContentPadding,
                    ListHeaderDefaults.minimumBottomListContentPadding,
                  ),
              transformation = SurfaceTransformation(transformationSpec),
            ) {
              Text(
                text = snapshot.groupName.ifBlank { stringResource(R.string.app_name) },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (snapshot.groupName.isNotBlank()) {
            item(key = "balance-card") {
              val balance = snapshot.participantBalance
              val balanceColor =
                when {
                  !snapshot.isFresh || balance == null -> MaterialTheme.colorScheme.onSurface
                  balance > 0L -> MaterialTheme.colorScheme.primary
                  balance < 0L -> MaterialTheme.colorScheme.error
                  else -> MaterialTheme.colorScheme.primary
                }
              val amountLabel =
                if (snapshot.isFresh && balance != null) {
                  val formatted =
                    formatMoney(abs(balance), snapshot.currencyCode, snapshot.currencySymbol)
                  when {
                    balance > 0L -> "+$formatted"
                    balance < 0L -> "-$formatted"
                    else -> formatted
                  }
                } else {
                  stringResource(R.string.open_spliit_to_sync)
                }
              val detailLabel =
                when {
                  !snapshot.isFresh && snapshot.error != null ->
                    stringResource(R.string.sync_issue, snapshot.error)
                  !snapshot.isFresh -> stringResource(R.string.saved_data_out_of_date)
                  balance == null -> stringResource(R.string.choose_group_person)
                  balance > 0L -> stringResource(R.string.balance_is_owed, snapshot.participantName)
                  balance < 0L -> stringResource(R.string.balance_owes, snapshot.participantName)
                  else -> stringResource(R.string.balance_settled, snapshot.participantName)
                }
              TitleCard(
                onClick = onRefresh,
                enabled = !busy,
                transformation = SurfaceTransformation(transformationSpec),
                modifier =
                  Modifier.fillMaxWidth()
                    .transformedHeight(this, transformationSpec)
                    .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                time = {
                  Text(
                    text = snapshot.participantName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                title = {
                  Text(
                    text = amountLabel,
                    style =
                      if (snapshot.isFresh && balance != null) {
                        MaterialTheme.typography.numeralSmall
                      } else {
                        MaterialTheme.typography.titleMedium
                      },
                    color = balanceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                subtitle = {
                  Text(
                    text = detailLabel,
                    color =
                      if (!snapshot.isFresh) MaterialTheme.colorScheme.tertiary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
              )
            }

            item(key = "expenses-header") {
              ListSubHeader(
                modifier =
                  Modifier.fillMaxWidth()
                    .transformedHeight(this, transformationSpec)
                    .minimumVerticalContentPadding(
                      ListHeaderDefaults.minimumTopListContentPadding,
                      ListHeaderDefaults.minimumBottomListContentPadding,
                    ),
                transformation = SurfaceTransformation(transformationSpec),
              ) {
                Text(
                  text = stringResource(R.string.widget_recent_expenses),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (snapshot.recentExpenses.isEmpty()) {
              item(key = "expenses-empty") {
                Card(
                  onClick = onRefresh,
                  enabled = !busy,
                  transformation = SurfaceTransformation(transformationSpec),
                  modifier =
                    Modifier.fillMaxWidth()
                      .transformedHeight(this, transformationSpec)
                      .minimumVerticalContentPadding(
                        CardDefaults.minimumVerticalListContentPadding
                      ),
                ) {
                  Text(
                    text = snapshot.error ?: stringResource(R.string.no_recent_expenses),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              items(items = snapshot.recentExpenses, key = { "expense-${it.id}" }) { expense ->
                val paidByMe =
                  snapshot.participantName.isNotBlank() &&
                    expense.payer.equals(snapshot.participantName, ignoreCase = true)
                val subtitleText =
                  when {
                    expense.isReimbursement -> stringResource(R.string.widget_reimbursement)
                    paidByMe -> stringResource(R.string.widget_you_paid)
                    else -> stringResource(R.string.widget_paid_by, expense.payer)
                  }
                val amountColor =
                  if (paidByMe || expense.isReimbursement) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.error
                TitleCard(
                  onClick = onRefresh,
                  enabled = !busy,
                  transformation = SurfaceTransformation(transformationSpec),
                  modifier =
                    Modifier.fillMaxWidth()
                      .transformedHeight(this, transformationSpec)
                      .minimumVerticalContentPadding(
                        CardDefaults.minimumVerticalListContentPadding
                      ),
                  title = {
                    Text(text = expense.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                  },
                  time = {
                    Text(
                      text =
                        formatMoney(expense.amount, snapshot.currencyCode, snapshot.currencySymbol),
                      color = amountColor,
                      maxLines = 1,
                    )
                  },
                  subtitle = {
                    Text(
                      text = subtitleText,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                )
              }
            }
          } else {
            item(key = "setup-description") {
              Text(
                text = stringResource(R.string.setup_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          if (statusMessage.isNotBlank()) {
            item(key = "home-status") {
              Text(
                text = statusMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }

          item(key = "groups-header") {
            ListSubHeader(
              modifier =
                Modifier.fillMaxWidth()
                  .transformedHeight(this, transformationSpec)
                  .minimumVerticalContentPadding(
                    ListHeaderDefaults.minimumTopListContentPadding,
                    ListHeaderDefaults.minimumBottomListContentPadding,
                  ),
              transformation = SurfaceTransformation(transformationSpec),
            ) {
              Text(
                text = stringResource(R.string.wear_groups_header),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (groups.items.isEmpty()) {
            item(key = "groups-empty") {
              Card(
                onClick = onRefresh,
                enabled = !busy,
                transformation = SurfaceTransformation(transformationSpec),
                modifier =
                  Modifier.fillMaxWidth()
                    .transformedHeight(this, transformationSpec)
                    .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
              ) {
                Text(
                  text = stringResource(R.string.no_phone_groups),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            items(items = groups.items, key = { "group-${it.instanceUrl}-${it.groupId}" }) { synced
              ->
              val isActive =
                snapshot.groupId == synced.groupId && snapshot.instance == synced.instanceUrl
              FilledTonalButton(
                onClick = { onGroupClick(synced) },
                enabled = !busy,
                transformation = SurfaceTransformation(transformationSpec),
                modifier =
                  Modifier.fillMaxWidth()
                    .transformedHeight(this, transformationSpec)
                    .minimumVerticalContentPadding(
                      ButtonDefaults.minimumVerticalListContentPadding
                    ),
                label = {
                  Text(text = synced.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                secondaryLabel =
                  if (isActive) {
                    { Text(text = stringResource(R.string.wear_active_group), maxLines = 1) }
                  } else null,
              )
            }
          }
        }
      }
    }
  }
}

private val PreviewWearSnapshot =
  WearSnapshot(
    instance = "https://spliit.app",
    groupId = "trip-1",
    groupName = "SIN & BKK Trip",
    currencyCode = "INR",
    currencySymbol = "₹",
    participantId = "p1",
    participantName = "Harsh",
    participantBalance = -5689281L,
    recentExpenses =
      listOf(
        RecentExpense(
          id = "e1",
          title = "Taco Bell Samyan Mitrtown",
          amount = 237809L,
          expenseDate = "2026-12-24",
          createdAt = "2026-12-24T12:00:00Z",
          payer = "Akhil",
          isReimbursement = false,
        ),
        RecentExpense(
          id = "e2",
          title = "Grab",
          amount = 21615L,
          expenseDate = "2026-12-24",
          createdAt = "2026-12-24T10:00:00Z",
          payer = "Harsh",
          isReimbursement = false,
        ),
        RecentExpense(
          id = "e3",
          title = "Jim Thompson Silk Cafe",
          amount = 158694L,
          expenseDate = "2026-12-23",
          createdAt = "2026-12-23T15:00:00Z",
          payer = "Harsh",
          isReimbursement = false,
        ),
      ),
    updatedAt = 1L,
    isFresh = true,
  )

private val PreviewPhoneGroups =
  WearPhoneGroups(
    listOf(
      PhoneGroup("https://spliit.app", "trip-1", "SIN & BKK Trip", "p1"),
      PhoneGroup("https://spliit.app", "home-1", "Flatmates", "p2"),
    )
  )

@Preview(
  name = "Wear Home • Dashboard 45mm",
  device = "spec:width=227dp,height=227dp,dpi=320,isRound=true",
  showSystemUi = true,
)
@Composable
private fun WearHomeDashboardPreview() {
  SpliitWearTheme {
    WearHomeScreen(
      snapshot = PreviewWearSnapshot,
      groups = PreviewPhoneGroups,
      pendingGroup = null,
      selectedParticipant = null,
      statusMessage = "",
      busy = false,
      onRefresh = {},
      onGroupClick = {},
      onSelectParticipant = {},
      onCancelParticipantPicker = {},
      onConfirmSelection = {},
    )
  }
}

@Preview(
  name = "Wear Home • Setup 45mm",
  device = "spec:width=227dp,height=227dp,dpi=320,isRound=true",
  showSystemUi = true,
)
@Composable
private fun WearHomeSetupPreview() {
  SpliitWearTheme {
    WearHomeScreen(
      snapshot = WearSnapshot(),
      groups = PreviewPhoneGroups,
      pendingGroup = null,
      selectedParticipant = null,
      statusMessage = "",
      busy = false,
      onRefresh = {},
      onGroupClick = {},
      onSelectParticipant = {},
      onCancelParticipantPicker = {},
      onConfirmSelection = {},
    )
  }
}

@Preview(
  name = "Wear Home • Participant Picker 45mm",
  device = "spec:width=227dp,height=227dp,dpi=320,isRound=true",
  showSystemUi = true,
)
@Composable
private fun WearHomeParticipantPickerPreview() {
  val participants = listOf(WearParticipant("p1", "Harsh"), WearParticipant("p2", "Akhil"))
  SpliitWearTheme {
    WearHomeScreen(
      snapshot = WearSnapshot(),
      groups = PreviewPhoneGroups,
      pendingGroup =
        WearGroup("https://spliit.app", "trip-1", "SIN & BKK Trip", "INR", "₹", participants),
      selectedParticipant = participants.first(),
      statusMessage = "Your phone’s participant is selected.",
      busy = false,
      onRefresh = {},
      onGroupClick = {},
      onSelectParticipant = {},
      onCancelParticipantPicker = {},
      onConfirmSelection = {},
    )
  }
}
