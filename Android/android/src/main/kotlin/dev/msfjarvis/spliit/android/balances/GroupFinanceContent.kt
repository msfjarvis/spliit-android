/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.balances

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Participant metadata comes from the group response; balances are keyed by participant ID. */
data class FinanceParticipant(val id: String, val name: String)

data class GroupFinanceUiState(
  val balances: BalancesResponse? = null,
  val stats: GroupStats? = null,
  val isLoadingBalances: Boolean = false,
  val isLoadingStats: Boolean = false,
  val statsUnavailable: Boolean = false,
  val balancesError: String? = null,
  val statsError: String? = null,
)

/** Initial content loading is shown in the pane; pull-to-refresh is for stale visible data. */
internal fun shouldShowFinanceRefreshIndicator(
  totals: Boolean,
  state: GroupFinanceUiState,
): Boolean =
  if (totals) state.isLoadingStats && state.stats != null
  else state.isLoadingBalances && state.balances != null

/**
 * Strings are provided by the caller so this content stays resource- and app-wiring-independent.
 */
data class GroupFinanceLabels(
  val loading: String,
  val retry: String,
  val balances: String,
  val balanceDescription: String,
  val suggestedPayments: String,
  val everyoneSettled: String,
  val fewestPayments: String,
  val noTotalsTitle: String,
  val noTotalsDescription: String,
  val group: String,
  val groupSpending: String,
  val groupEarnings: String,
  val yourSpending: String,
  val yourEarnings: String,
  val yourShare: String,
  val settlePayment: String,
)

/** State-driven rendering boundary; all network work and retry policy belong to the caller. */
@Composable
fun GroupBalancesContent(
  state: GroupFinanceUiState,
  participants: List<FinanceParticipant>,
  labels: GroupFinanceLabels,
  formatMinorUnits: (Long) -> String,
  onRetry: () -> Unit,
  onSettle: ((SuggestedPayment) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  when {
    state.isLoadingBalances && state.balances == null -> LoadingContent(labels.loading, modifier)
    state.balancesError != null && state.balances == null ->
      FailureContent(
        message = state.balancesError,
        retryLabel = labels.retry,
        onRetry = onRetry,
        modifier = modifier,
      )
    state.balances != null ->
      LazyColumn(modifier = modifier) {
        item {
          Text(
            labels.balances,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
          )
          Text(
            labels.balanceDescription,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        items(participants, key = { it.id }) { participant ->
          val balance = state.balances.balances[participant.id]
          Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(participant.name, style = MaterialTheme.typography.titleMedium)
            Text(formatMinorUnits(balance?.total ?: 0L), style = MaterialTheme.typography.bodyLarge)
          }
          HorizontalDivider()
        }
        item {
          Text(
            labels.suggestedPayments,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp),
          )
        }
        if (state.balances.reimbursements.isEmpty()) {
          item { Text(labels.everyoneSettled, modifier = Modifier.padding(16.dp)) }
        } else {
          items(state.balances.reimbursements) { payment ->
            val from = participants.firstOrNull { it.id == payment.from }?.name ?: payment.from
            val to = participants.firstOrNull { it.id == payment.to }?.name ?: payment.to
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("$from → $to · ${formatMinorUnits(payment.amount)}")
              if (onSettle != null)
                Button(onClick = { onSettle(payment) }) { Text(labels.settlePayment) }
            }
          }
          item {
            Text(
              labels.fewestPayments,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }
  }
}

/** Totals are integer minor units; no currency scaling is performed in this UI layer. */
@Composable
fun GroupStatsContent(
  state: GroupFinanceUiState,
  labels: GroupFinanceLabels,
  formatMinorUnits: (Long) -> String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  when {
    state.statsUnavailable ->
      Column(modifier.padding(16.dp)) {
        Text(labels.noTotalsTitle, style = MaterialTheme.typography.titleLarge)
        Text(labels.noTotalsDescription, style = MaterialTheme.typography.bodyMedium)
      }
    state.isLoadingStats && state.stats == null -> LoadingContent(labels.loading, modifier)
    state.statsError != null && state.stats == null ->
      FailureContent(
        message = state.statsError,
        retryLabel = labels.retry,
        onRetry = onRetry,
        modifier = modifier,
      )
    state.stats != null -> {
      val stats = state.stats
      Column(
        modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(labels.group, style = MaterialTheme.typography.titleLarge)
        AmountLine(
          label = if (stats.totalGroupSpendings < 0) labels.groupEarnings else labels.groupSpending,
          amount = formatMinorUnits(kotlin.math.abs(stats.totalGroupSpendings)),
        )
        stats.totalParticipantSpendings?.let { amount ->
          AmountLine(
            label = if (amount < 0) labels.yourEarnings else labels.yourSpending,
            amount = formatMinorUnits(kotlin.math.abs(amount)),
          )
        }
        stats.participantShareMinorUnits()?.let { amount ->
          AmountLine(label = labels.yourShare, amount = formatMinorUnits(kotlin.math.abs(amount)))
        }
      }
    }
  }
}

@Composable
private fun LoadingContent(label: String, modifier: Modifier = Modifier) {
  Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    CircularProgressIndicator()
    Text(label)
  }
}

@Composable
private fun FailureContent(
  message: String,
  retryLabel: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(message, color = MaterialTheme.colorScheme.error)
    Button(onClick = onRetry) { Text(retryLabel) }
  }
}

@Composable
private fun AmountLine(label: String, amount: String) {
  Column {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(amount, style = MaterialTheme.typography.headlineSmall)
  }
}
