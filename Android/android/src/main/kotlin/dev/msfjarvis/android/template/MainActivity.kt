/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.spliit.domain.SplitMode
import dev.msfjarvis.android.template.activity.ActivityLogScreen
import dev.msfjarvis.android.template.activity.ActivityLogStrings
import dev.msfjarvis.android.template.activity.ActivityLogViewModel
import dev.msfjarvis.android.template.balances.FinanceParticipant
import dev.msfjarvis.android.template.balances.GroupBalancesContent
import dev.msfjarvis.android.template.balances.GroupFinanceLabels
import dev.msfjarvis.android.template.balances.GroupFinanceViewModel
import dev.msfjarvis.android.template.balances.GroupStatsContent
import dev.msfjarvis.android.template.create.GroupCreateRoute
import dev.msfjarvis.android.template.create.GroupCreateStringIds
import dev.msfjarvis.android.template.create.GroupCreateViewModel
import dev.msfjarvis.android.template.data.TRPCClient
import dev.msfjarvis.android.template.detail.GroupDetail
import dev.msfjarvis.android.template.detail.GroupDetailScreen
import dev.msfjarvis.android.template.detail.GroupDetailStrings
import dev.msfjarvis.android.template.detail.GroupDetailViewModel
import dev.msfjarvis.android.template.detail.formatAmount
import dev.msfjarvis.android.template.expense.detail.ExpenseDetailRoute
import dev.msfjarvis.android.template.expense.detail.ExpenseDetailStrings
import dev.msfjarvis.android.template.expense.detail.ExpenseDetailViewModel
import dev.msfjarvis.android.template.expense.detail.HttpsExpenseDetailApi
import dev.msfjarvis.android.template.expense.entry.ExpenseEntryRoute
import dev.msfjarvis.android.template.expense.entry.ExpenseEntryViewModel
import dev.msfjarvis.android.template.expense.ui.ExpenseFormStrings
import dev.msfjarvis.android.template.identity.ActiveParticipant
import dev.msfjarvis.android.template.identity.ActiveParticipantScreen
import dev.msfjarvis.android.template.identity.ActiveParticipantStrings
import dev.msfjarvis.android.template.identity.IdentityParticipant
import dev.msfjarvis.android.template.qr.ScanGroupQrScreen
import dev.msfjarvis.android.template.qr.ScanGroupQrStrings
import dev.msfjarvis.android.template.ui.GroupsListScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable private data class ExpenseRoute(val instance: String, val group: GroupDetail) : NavKey

@Serializable
private data class IdentityRoute(val instance: String, val group: GroupDetail) : NavKey

@Serializable
private data class ExpenseDetailDestination(
  val instance: String,
  val group: GroupDetail,
  val expenseId: String,
) : NavKey

@Serializable private data object GroupsRoute : NavKey

@Serializable private data object CreateGroupRoute : NavKey

@Serializable private data object ScanGroupRoute : NavKey

@Serializable private data class GroupRoute(val instance: String, val groupId: String) : NavKey

@Serializable
private data class FinanceRoute(val instance: String, val groupId: String, val totals: Boolean) :
  NavKey

@Serializable private data class ActivityRoute(val instance: String, val groupId: String) : NavKey

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val colors =
        if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF10B981))
        else lightColorScheme(primary = Color(0xFF059669))
      MaterialTheme(colorScheme = colors) { SpliitNavigation() }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityRouteScreen(route: ActivityRoute, onBack: () -> Unit) {
  val model: ActivityLogViewModel = viewModel {
    ActivityLogViewModel(route.instance, route.groupId)
  }
  val state by model.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val labels =
    ActivityLogStrings(
      activityTitle = stringResource(R.string.finance_activity),
      groupLoadError = stringResource(R.string.detail_load_error),
      activityLoadError = stringResource(R.string.detail_load_error),
      serverNoResponse = stringResource(R.string.create_network_error),
      tryAgain = stringResource(R.string.groups_try_again),
      emptyTitle = stringResource(R.string.activity_empty),
      emptyDescription = stringResource(R.string.activity_empty_description),
      refresh = stringResource(R.string.groups_refresh),
      loadMore = stringResource(R.string.detail_load_more),
      loadingMore = stringResource(R.string.common_loading),
      someone = stringResource(R.string.activity_someone),
      today = stringResource(R.string.activity_today),
      yesterday = stringResource(R.string.activity_yesterday),
      earlierThisWeek = stringResource(R.string.activity_this_week),
      lastWeek = stringResource(R.string.activity_last_week),
      earlierThisMonth = stringResource(R.string.activity_this_month),
      lastMonth = stringResource(R.string.activity_last_month),
      earlierThisYear = stringResource(R.string.activity_this_year),
      lastYear = stringResource(R.string.activity_last_year),
      older = stringResource(R.string.activity_older),
      added = { who, title -> context.getString(R.string.activity_added, who, title) },
      updated = { who, title -> context.getString(R.string.activity_updated, who, title) },
      deleted = { who, title -> context.getString(R.string.activity_deleted, who, title) },
      changedGroup = { context.getString(R.string.activity_group_changed, it) },
      opensExpense = stringResource(R.string.activity_open),
    )
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.finance_activity)) },
        navigationIcon = {
          TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        },
      )
    }
  ) { padding ->
    ActivityLogScreen(
      state = state.ui,
      strings = labels,
      participantNames = state.names,
      onRetry = model::refresh,
      onRefresh = model::refresh,
      onLoadMore = model::loadMore,
      modifier = Modifier.padding(padding),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceRouteScreen(route: FinanceRoute, groups: GroupsViewModel, onBack: () -> Unit) {
  val error = stringResource(R.string.detail_load_error)
  val model: GroupFinanceViewModel = viewModel {
    GroupFinanceViewModel(route.instance, route.groupId, error) { group ->
      groups.actorId(route.instance, route.groupId, group.participants.map { it.id })
    }
  }
  val state by model.state.collectAsStateWithLifecycle()
  val labels =
    GroupFinanceLabels(
      loading = stringResource(R.string.common_loading),
      retry = stringResource(R.string.groups_try_again),
      balances = stringResource(R.string.finance_balances),
      balanceDescription = stringResource(R.string.finance_balance_description),
      suggestedPayments = stringResource(R.string.finance_suggested),
      everyoneSettled = stringResource(R.string.finance_settled),
      fewestPayments = stringResource(R.string.finance_fewest),
      noTotalsTitle = stringResource(R.string.finance_no_totals),
      noTotalsDescription = stringResource(R.string.finance_no_totals_description),
      group = stringResource(R.string.finance_group),
      groupSpending = stringResource(R.string.finance_spending),
      groupEarnings = stringResource(R.string.finance_earnings),
      yourSpending = stringResource(R.string.finance_your_spending),
      yourEarnings = stringResource(R.string.finance_your_earnings),
      yourShare = stringResource(R.string.finance_your_share),
      settlePayment = stringResource(R.string.finance_settle),
    )
  val format: (Long) -> String = { value ->
    formatAmount(value, state.group?.currency ?: "", state.group?.currencyCode)
  }
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(if (route.totals) labels.group else labels.balances) },
        navigationIcon = {
          TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        },
      )
    }
  ) { padding ->
    if (route.totals)
      GroupStatsContent(
        state.finance,
        labels,
        format,
        model::refresh,
        Modifier.fillMaxSize().padding(padding),
      )
    else
      GroupBalancesContent(
        state.finance,
        state.group?.participants.orEmpty().map { FinanceParticipant(it.id, it.name) },
        labels,
        format,
        model::refresh,
        modifier = Modifier.fillMaxSize().padding(padding),
      )
  }
}

@Composable
private fun expenseDetailLabels(): ExpenseDetailStrings {
  val context = LocalContext.current
  val evenly = stringResource(R.string.expense_evenly)
  val shares = stringResource(R.string.expense_shares)
  val percentage = stringResource(R.string.expense_percentage)
  val amount = stringResource(R.string.expense_amount)
  return ExpenseDetailStrings(
    title = stringResource(R.string.expense_detail),
    loading = stringResource(R.string.common_loading),
    retry = stringResource(R.string.groups_try_again),
    amount = amount,
    date = stringResource(R.string.expense_date),
    category = stringResource(R.string.expense_category),
    paidBy = stringResource(R.string.expense_paid_by),
    paidFor = stringResource(R.string.expense_paid_for),
    notes = stringResource(R.string.expense_notes),
    reimbursement = stringResource(R.string.expense_reimbursement),
    splitMode = stringResource(R.string.expense_split),
    documents = stringResource(R.string.expense_documents),
    delete = stringResource(R.string.expense_delete),
    deleting = stringResource(R.string.expense_deleting),
    deleteTitle = stringResource(R.string.expense_delete_title),
    deleteMessage = stringResource(R.string.expense_delete_message),
    cancel = stringResource(R.string.groups_cancel),
    confirmDelete = stringResource(R.string.expense_delete),
    error = stringResource(R.string.expense_detail_error),
    document = { width, height ->
      context.getString(R.string.expense_document_size, width, height)
    },
    participant = { it },
    categoryValue = { it },
    splitModeValue = {
      when (it) {
        "EVENLY" -> evenly
        "BY_SHARES" -> shares
        "BY_PERCENTAGE" -> percentage
        "BY_AMOUNT" -> amount
        else -> it
      }
    },
  )
}

@Composable
private fun expenseLabels(): ExpenseFormStrings {
  val context = LocalContext.current
  val even = stringResource(R.string.expense_evenly_explanation)
  val sharesExplanation = stringResource(R.string.expense_shares_explanation)
  val percentageExplanation = stringResource(R.string.expense_percentage_sum)
  val amountExplanation = stringResource(R.string.expense_amount_sum)
  return ExpenseFormStrings(
    title = stringResource(R.string.expense_new),
    expenseTitle = stringResource(R.string.expense_title),
    amount = stringResource(R.string.expense_amount),
    date = stringResource(R.string.expense_date),
    paidBy = stringResource(R.string.expense_paid_by),
    paidFor = stringResource(R.string.expense_paid_for),
    selectAll = stringResource(R.string.expense_select_all),
    selectNone = stringResource(R.string.expense_select_none),
    splitMode = stringResource(R.string.expense_split),
    evenly = stringResource(R.string.expense_evenly),
    shares = stringResource(R.string.expense_shares),
    percentage = stringResource(R.string.expense_percentage),
    byAmount = stringResource(R.string.expense_amount),
    amountUnit = stringResource(R.string.expense_amount),
    reimbursement = stringResource(R.string.expense_reimbursement),
    submit = stringResource(R.string.expense_save),
    saving = stringResource(R.string.expense_saving),
    saveError = stringResource(R.string.expense_save_error),
    cancel = stringResource(R.string.groups_cancel),
    titleTooShort = stringResource(R.string.create_short),
    amountMissing = stringResource(R.string.expense_amount_missing),
    invalidNumber = stringResource(R.string.expense_number_invalid),
    amountZero = stringResource(R.string.expense_zero),
    amountTooLarge = stringResource(R.string.expense_too_large),
    payerMissing = stringResource(R.string.expense_payer_missing),
    noParticipants = stringResource(R.string.expense_no_participants),
    shareNotPositive = stringResource(R.string.expense_share_positive),
    amountsDoNotSum = amountExplanation,
    percentagesDoNotSum = percentageExplanation,
    splitExplanation = {
      when (it) {
        SplitMode.EVENLY -> even
        SplitMode.BY_SHARES -> sharesExplanation
        SplitMode.BY_PERCENTAGE -> percentageExplanation
        SplitMode.BY_AMOUNT -> amountExplanation
      }
    },
    datedLabel = { label, date -> context.getString(R.string.expense_date_label, label, date) },
  )
}

private fun createLabels() =
  GroupCreateStringIds(
    title = R.string.create_group,
    name = R.string.create_name,
    currency = R.string.create_currency,
    currencyCode = R.string.create_currency_code,
    instanceUrl = R.string.create_instance,
    participants = R.string.detail_participants,
    addParticipant = R.string.create_add_participant,
    removeParticipant = R.string.create_remove_participant,
    submit = R.string.create_group,
    cancel = R.string.groups_cancel,
    nameTooShort = R.string.create_short,
    nameTooLong = R.string.create_long,
    currencyMissing = R.string.create_currency_missing,
    currencyTooLong = R.string.create_currency_long,
    currencyCodeInvalid = R.string.create_currency_invalid,
    noParticipants = R.string.create_participant_missing,
    participantNameTooShort = R.string.create_short,
    participantNameTooLong = R.string.create_long,
    duplicateParticipantName = R.string.create_participant_duplicate,
    invalidInstanceUrl = R.string.create_instance_invalid,
    networkFailure = R.string.create_network_error,
    serverFailure = R.string.create_server_error,
    invalidResponse = R.string.create_response_error,
    created = R.string.create_success,
    createdId = R.string.create_success_id,
    createdInstance = R.string.create_success_instance,
  )

@Composable
private fun SpliitNavigation() {
  val groups: GroupsViewModel = viewModel()
  val backStack = rememberNavBackStack(GroupsRoute)
  NavDisplay(
    backStack = backStack,
    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
    entryDecorators =
      listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      ),
    entryProvider = { route ->
      when (route) {
        GroupsRoute ->
          NavEntry(route) {
            val state = groups.state.collectAsStateWithLifecycle()
            GroupsListScreen(
              state = state.value,
              onRefresh = groups::refresh,
              onAddGroupUrl = groups::addGroup,
              onCreateGroup = { backStack.add(CreateGroupRoute) },
              onScanGroup = { backStack.add(ScanGroupRoute) },
              onOpenGroup = { backStack.add(GroupRoute(it.instanceUrl, it.groupId)) },
              onStar = groups::star,
              onArchive = groups::archive,
              onForget = groups::forget,
            )
          }
        ScanGroupRoute ->
          NavEntry(route) {
            val context = LocalContext.current
            ScanGroupQrScreen(
              strings =
                ScanGroupQrStrings(
                  title = R.string.qr_title,
                  cancel = R.string.groups_cancel,
                  scan = R.string.qr_scan,
                  permissionDenied = R.string.qr_denied,
                  permissionRationale = R.string.qr_rationale,
                  openSettings = R.string.qr_settings,
                  cameraUnavailable = R.string.qr_unavailable,
                  pointCamera = R.string.qr_point,
                  adding = R.string.qr_adding,
                  invalidCode = R.string.qr_invalid,
                  notFound = { context.getString(R.string.qr_not_found, it) },
                  lookupFailed = R.string.qr_failed,
                ),
              resolveGroup = { payload ->
                val group =
                  withContext(Dispatchers.IO) {
                    TRPCClient(payload.instanceUrl).groups(listOf(payload.groupId)).firstOrNull {
                      it.id == payload.groupId
                    }
                  }
                if (group != null) groups.rememberCreated(payload.instanceUrl, group.id, group.name)
                group?.name
              },
              onAdded = { group ->
                backStack.removeLastOrNull()
                backStack.add(GroupRoute(group.instanceUrl, group.groupId))
              },
              onBack = { backStack.removeLastOrNull() },
            )
          }
        CreateGroupRoute ->
          NavEntry(route) {
            val application = LocalContext.current.applicationContext as Application
            val model: GroupCreateViewModel = viewModel { GroupCreateViewModel(application) }
            val state by model.state.collectAsStateWithLifecycle()
            var saveFailed by remember { mutableStateOf(false) }
            val created = state.createdGroup
            LaunchedEffect(created) {
              if (created != null) {
                try {
                  groups.rememberCreated(created.instanceUrl, created.id, created.name)
                  backStack.removeLastOrNull()
                  backStack.add(GroupRoute(created.instanceUrl, created.id))
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                  throw cancelled
                } catch (_: Exception) {
                  saveFailed = true
                }
              }
            }
            GroupCreateRoute(
              viewModel = model,
              strings = createLabels(),
              onCancel = { backStack.removeLastOrNull() },
            )
            if (saveFailed)
              AlertDialog(
                onDismissRequest = { saveFailed = false },
                title = { Text(stringResource(R.string.create_group)) },
                text = { Text(stringResource(R.string.create_save_error)) },
                confirmButton = {
                  TextButton(onClick = { saveFailed = false }) {
                    Text(stringResource(R.string.groups_cancel))
                  }
                },
              )
          }
        is ExpenseDetailDestination ->
          NavEntry(route) {
            val actor by
              produceState<Result<String?>?>(initialValue = null, route) {
                value =
                  try {
                    Result.success(
                      groups.actorId(
                        route.instance,
                        route.group.id,
                        route.group.participants.map { it.id },
                      )
                    )
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            if (actor?.isSuccess == true) {
              val vm: ExpenseDetailViewModel = viewModel {
                ExpenseDetailViewModel(
                  groupId = route.group.id,
                  expenseId = route.expenseId,
                  actorId = actor?.getOrNull(),
                  api = HttpsExpenseDetailApi(route.instance),
                )
              }
              ExpenseDetailRoute(
                viewModel = vm,
                participants = route.group.participants,
                currency = route.group.currency,
                currencyCode = route.group.currencyCode,
                strings = expenseDetailLabels(),
                onBack = { backStack.removeLastOrNull() },
                onDeleted = {
                  backStack.removeLastOrNull()
                  backStack.removeLastOrNull()
                  backStack.add(GroupRoute(route.instance, route.group.id))
                },
              )
            } else if (actor?.isFailure == true) Text(stringResource(R.string.groups_storage_error))
            else Text(stringResource(R.string.common_loading))
          }
        is IdentityRoute ->
          NavEntry(route) {
            val scope = rememberCoroutineScope()
            var failed by remember { mutableStateOf(false) }
            val selection by
              produceState<Result<ActiveParticipant?>?>(initialValue = null, route) {
                value =
                  try {
                    Result.success(
                      groups.identity(
                        route.instance,
                        route.group.id,
                        route.group.participants.map { it.id },
                      )
                    )
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            if (selection?.isSuccess == true) {
              ActiveParticipantScreen(
                participants = route.group.participants.map { IdentityParticipant(it.id, it.name) },
                selection = selection?.getOrNull(),
                onSelect = { selected ->
                  scope.launch {
                    try {
                      groups.setIdentity(route.instance, route.group.id, selected)
                      backStack.removeLastOrNull()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                      throw cancelled
                    } catch (_: Exception) {
                      failed = true
                    }
                  }
                },
                onCancel = { backStack.removeLastOrNull() },
                strings =
                  ActiveParticipantStrings(
                    title = R.string.identity_title,
                    nobody = R.string.identity_nobody,
                    localPrivacyNote = R.string.identity_privacy,
                    sharedPhoneNote = R.string.identity_shared,
                    cancel = R.string.groups_cancel,
                  ),
              )
            } else if (selection?.isFailure == true) {
              Text(stringResource(R.string.groups_storage_error))
            } else {
              Text(stringResource(R.string.common_loading))
            }
            if (failed)
              AlertDialog(
                onDismissRequest = { failed = false },
                title = { Text(stringResource(R.string.identity_title)) },
                text = { Text(stringResource(R.string.groups_storage_error)) },
                confirmButton = {
                  TextButton(onClick = { failed = false }) {
                    Text(stringResource(R.string.groups_cancel))
                  }
                },
              )
          }
        is ExpenseRoute ->
          NavEntry(route) {
            val actor by
              produceState<Result<String?>?>(initialValue = null, route) {
                value =
                  try {
                    Result.success(
                      groups.actorId(
                        route.instance,
                        route.group.id,
                        route.group.participants.map { it.id },
                      )
                    )
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            if (actor?.isSuccess == true) {
              val entry: ExpenseEntryViewModel = viewModel {
                ExpenseEntryViewModel(
                  instanceUrl = route.instance,
                  groupId = route.group.id,
                  participants = route.group.participants,
                  groupCurrencyCode = route.group.currencyCode,
                  actorId = actor?.getOrNull(),
                )
              }
              ExpenseEntryRoute(
                viewModel = entry,
                instanceUrl = route.instance,
                strings = expenseLabels(),
                onCancel = { backStack.removeLastOrNull() },
                onCreated = {
                  backStack.removeLastOrNull()
                  backStack.removeLastOrNull()
                  backStack.add(GroupRoute(route.instance, route.group.id))
                },
              )
            } else if (actor?.isFailure == true) {
              Text(stringResource(R.string.groups_storage_error))
            } else {
              Text(stringResource(R.string.common_loading))
            }
          }
        is GroupRoute ->
          NavEntry(route) {
            val context = LocalContext.current
            val error = stringResource(R.string.detail_load_error)
            val model: GroupDetailViewModel = viewModel {
              GroupDetailViewModel(route.instance, route.groupId, error)
            }
            val state = model.state.collectAsStateWithLifecycle()
            val labels =
              GroupDetailStrings(
                title = stringResource(R.string.detail_title),
                participants = stringResource(R.string.detail_participants),
                expenses = stringResource(R.string.detail_expenses),
                noExpenses = stringResource(R.string.detail_empty),
                loading = stringResource(R.string.detail_load_more),
                addExpense = stringResource(R.string.detail_add_expense),
                refresh = stringResource(R.string.groups_refresh),
                reimbursed = stringResource(R.string.detail_reimbursement),
                paidBy = { context.getString(R.string.detail_paid_by, it) },
                documents = {
                  context.resources.getQuantityString(R.plurals.detail_documents, it, it)
                },
              )
            GroupDetailScreen(
              state = state.value,
              onBack = { backStack.removeLastOrNull() },
              onRefresh = model::refresh,
              onLoadMore = model::loadMore,
              onExpenseClick =
                state.value.group?.let { group ->
                  { expense ->
                    backStack.add(ExpenseDetailDestination(route.instance, group, expense.id))
                  }
                },
              onAddExpense =
                state.value.group?.let { group ->
                  { backStack.add(ExpenseRoute(route.instance, group)) }
                },
              onBalances = { backStack.add(FinanceRoute(route.instance, route.groupId, false)) },
              onTotals = { backStack.add(FinanceRoute(route.instance, route.groupId, true)) },
              onActivity = { backStack.add(ActivityRoute(route.instance, route.groupId)) },
              onIdentity =
                state.value.group?.let { group ->
                  { backStack.add(IdentityRoute(route.instance, group)) }
                },
              strings =
                labels.copy(
                  balances = stringResource(R.string.finance_balances),
                  totals = stringResource(R.string.finance_totals),
                  activity = stringResource(R.string.finance_activity),
                  identity = stringResource(R.string.identity_title),
                ),
            )
          }
        is FinanceRoute ->
          NavEntry(route) {
            FinanceRouteScreen(route, groups, onBack = { backStack.removeLastOrNull() })
          }
        is ActivityRoute ->
          NavEntry(route) { ActivityRouteScreen(route, onBack = { backStack.removeLastOrNull() }) }
        else -> error("Unknown route: $route")
      }
    },
  )
}
