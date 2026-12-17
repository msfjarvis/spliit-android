/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import dev.msfjarvis.spliit.android.activity.ActivityLogScreen
import dev.msfjarvis.spliit.android.activity.ActivityLogStrings
import dev.msfjarvis.spliit.android.activity.ActivityLogViewModel
import dev.msfjarvis.spliit.android.balances.FinanceParticipant
import dev.msfjarvis.spliit.android.balances.GroupBalancesContent
import dev.msfjarvis.spliit.android.balances.GroupFinanceLabels
import dev.msfjarvis.spliit.android.balances.GroupFinanceViewModel
import dev.msfjarvis.spliit.android.balances.GroupStatsContent
import dev.msfjarvis.spliit.android.balances.shouldShowFinanceRefreshIndicator
import dev.msfjarvis.spliit.android.categories.CategoryPickerRoute
import dev.msfjarvis.spliit.android.create.GroupCreateRoute
import dev.msfjarvis.spliit.android.create.GroupCreateStringIds
import dev.msfjarvis.spliit.android.create.GroupCreateViewModel
import dev.msfjarvis.spliit.android.data.TRPCClient
import dev.msfjarvis.spliit.android.detail.GroupDetail
import dev.msfjarvis.spliit.android.detail.GroupDetailScreen
import dev.msfjarvis.spliit.android.detail.GroupDetailStrings
import dev.msfjarvis.spliit.android.detail.GroupDetailViewModel
import dev.msfjarvis.spliit.android.detail.displayDate
import dev.msfjarvis.spliit.android.detail.formatAmount
import dev.msfjarvis.spliit.android.documents.ui.DocumentAttachmentStrings
import dev.msfjarvis.spliit.android.documents.ui.DocumentAttachments
import dev.msfjarvis.spliit.android.documents.ui.rememberDocumentUploadStateHolder
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptCategory
import dev.msfjarvis.spliit.android.expense.detail.ExpenseDetailRoute
import dev.msfjarvis.spliit.android.expense.detail.ExpenseDetailStrings
import dev.msfjarvis.spliit.android.expense.detail.ExpenseDetailViewModel
import dev.msfjarvis.spliit.android.expense.detail.HttpsExpenseDetailApi
import dev.msfjarvis.spliit.android.expense.edit.ExpenseEditViewModel
import dev.msfjarvis.spliit.android.expense.entry.ExpenseEntryRoute
import dev.msfjarvis.spliit.android.expense.entry.ExpenseEntryViewModel
import dev.msfjarvis.spliit.android.expense.transport.ExpenseDetails
import dev.msfjarvis.spliit.android.expense.ui.ExpenseFormScreen
import dev.msfjarvis.spliit.android.expense.ui.ExpenseFormStrings
import dev.msfjarvis.spliit.android.expense.ui.canSubmitExpense
import dev.msfjarvis.spliit.android.groupedit.GroupEditRoute
import dev.msfjarvis.spliit.android.groupedit.GroupEditStringIds
import dev.msfjarvis.spliit.android.groupedit.GroupEditViewModel
import dev.msfjarvis.spliit.android.identity.ActiveParticipant
import dev.msfjarvis.spliit.android.identity.ActiveParticipantPrompt
import dev.msfjarvis.spliit.android.identity.ActiveParticipantPromptStrings
import dev.msfjarvis.spliit.android.identity.ActiveParticipantScreen
import dev.msfjarvis.spliit.android.identity.ActiveParticipantStrings
import dev.msfjarvis.spliit.android.identity.IdentityParticipant
import dev.msfjarvis.spliit.android.identity.resolveIdentity
import dev.msfjarvis.spliit.android.links.IncomingLink
import dev.msfjarvis.spliit.android.qr.ScanGroupQrScreen
import dev.msfjarvis.spliit.android.qr.ScanGroupQrStrings
import dev.msfjarvis.spliit.android.receipt.ReceiptCapture
import dev.msfjarvis.spliit.android.receipt.ReceiptCaptureStringIds
import dev.msfjarvis.spliit.android.receipt.ReceiptImagePicker
import dev.msfjarvis.spliit.android.receipt.toReceiptCategories
import dev.msfjarvis.spliit.android.search.ExpenseSearchScreen
import dev.msfjarvis.spliit.android.search.ExpenseSearchStrings
import dev.msfjarvis.spliit.android.search.ExpenseSearchViewModel
import dev.msfjarvis.spliit.android.settings.SettingsRouteContent
import dev.msfjarvis.spliit.android.settings.SettingsStringIds
import dev.msfjarvis.spliit.android.ui.GroupsListScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable private data class ExpenseRoute(val instance: String, val group: GroupDetail) : NavKey

@Serializable
private data class IdentityRoute(val instance: String, val group: GroupDetail) : NavKey

@Serializable
private data class ExpenseEditDestination(
  val instance: String,
  val group: GroupDetail,
  val expense: ExpenseDetails,
  val actorId: String?,
) : NavKey

@Serializable
private data class ExpenseDetailDestination(
  val instance: String,
  val group: GroupDetail,
  val expenseId: String,
  /** Bumped when a mutation makes the entry's own state stale; the key then denotes a new entry. */
  val generation: Long = 0,
) : NavKey

@Serializable
private data class GroupEditDestination(
  val instance: String,
  val group: GroupDetail,
  val participantsWithExpenses: List<String>,
) : NavKey

@Serializable private data object GroupsRoute : NavKey

@Serializable private data object CreateGroupRoute : NavKey

@Serializable private data object ScanGroupRoute : NavKey

@Serializable private data object SettingsRoute : NavKey

@Serializable private data class SearchRoute(val instance: String, val group: GroupDetail) : NavKey

@Serializable
private data class GroupRoute(
  val instance: String,
  val groupId: String,
  val generation: Long = 0,
) : NavKey

@Serializable
private data class FinanceRoute(val instance: String, val groupId: String, val totals: Boolean) :
  NavKey

@Serializable private data class ActivityRoute(val instance: String, val groupId: String) : NavKey

private enum class GroupTab {
  EXPENSES,
  BALANCES,
  TOTALS,
  ACTIVITY,
  SEARCH,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityRouteScreen(
  route: ActivityRoute,
  onBack: () -> Unit,
  showTopBar: Boolean = true,
) {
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
    contentWindowInsets =
      if (showTopBar) androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
      else androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    topBar = {
      if (showTopBar)
        TopAppBar(
          title = { Text(stringResource(R.string.finance_activity)) },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
              )
            }
          },
        )
    },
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
private fun FinanceRouteScreen(
  route: FinanceRoute,
  groups: GroupsViewModel,
  onBack: () -> Unit,
  showTopBar: Boolean = true,
  refreshVersion: Int = 0,
) {
  val error = stringResource(R.string.detail_load_error)
  val model: GroupFinanceViewModel =
    viewModel(key = "${route.instance}:${route.groupId}:${route.totals}") {
      GroupFinanceViewModel(route.instance, route.groupId, error) { group ->
        groups.actorId(route.instance, route.groupId, group.participants.map { it.id })
      }
    }
  val state by model.state.collectAsStateWithLifecycle()
  LaunchedEffect(refreshVersion, model) { model.refreshForVersion(refreshVersion) }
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
    contentWindowInsets =
      if (showTopBar) androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
      else androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    topBar = {
      if (showTopBar)
        TopAppBar(
          title = { Text(if (route.totals) labels.group else labels.balances) },
          navigationIcon = {
            IconButton(onClick = onBack) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
              )
            }
          },
        )
    },
  ) { padding ->
    PullToRefreshBox(
      isRefreshing = shouldShowFinanceRefreshIndicator(route.totals, state.finance),
      onRefresh = model::refresh,
      modifier = Modifier.fillMaxSize().padding(padding),
    ) {
      if (route.totals)
        GroupStatsContent(
          state.finance,
          labels,
          format,
          model::refresh,
          Modifier.fillMaxSize(),
        )
      else
        GroupBalancesContent(
          state.finance,
          state.group?.participants.orEmpty().map { FinanceParticipant(it.id, it.name) },
          labels,
          format,
          model::refresh,
          modifier = Modifier.fillMaxSize(),
        )
    }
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
    edit = stringResource(R.string.expense_edit),
    back = stringResource(R.string.common_back),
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
    openImage = stringResource(R.string.document_open_image),
    closeImage = stringResource(R.string.document_close_image),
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
    originalCurrency = stringResource(R.string.expense_original_currency),
    originalAmount = stringResource(R.string.expense_original_amount),
    conversionRate = stringResource(R.string.expense_conversion_rate),
    invalidCurrency = stringResource(R.string.expense_currency_invalid),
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
    saveAsDefault = stringResource(R.string.split_save_default),
    submit = stringResource(R.string.expense_save),
    saving = stringResource(R.string.expense_saving),
    saveError = stringResource(R.string.expense_save_error),
    cancel = stringResource(R.string.groups_cancel),
    addPhotoAction = stringResource(R.string.expense_attach_photo),
    readReceiptAction = stringResource(R.string.expense_read_receipt),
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

private fun groupEditLabels() =
  GroupEditStringIds(
    title = R.string.group_edit,
    name = R.string.create_name,
    currency = R.string.create_currency,
    currencyCode = R.string.create_currency_code,
    customCurrency = R.string.group_custom_currency,
    information = R.string.group_information,
    participants = R.string.detail_participants,
    addParticipant = R.string.create_add_participant,
    removeParticipant = R.string.create_remove_participant,
    save = R.string.expense_save,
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
    participantHasExpensesTitle = R.string.group_participant_blocked_title,
    participantHasExpensesMessage = R.string.group_participant_blocked,
    ok = R.string.common_ok,
    networkFailure = R.string.create_network_error,
    serverFailure = R.string.create_server_error,
    invalidResponse = R.string.create_response_error,
  )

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpliitNavigation(incoming: String?, onIncomingHandled: (String) -> Unit) {
  val groups: GroupsViewModel = viewModel()
  val backStack = rememberNavBackStack(GroupsRoute)
  var routeGeneration by remember { mutableLongStateOf(0L) }
  var financeRefreshVersion by remember { mutableIntStateOf(0) }
  var groupSearchActive by remember { mutableStateOf(false) }
  var searchBackRequest by remember { mutableIntStateOf(0) }
  // Re-adding a key with the same value reuses the entry, and its ViewModel with it. A mutation
  // that invalidates what that entry holds has to move the key, not just the stack.
  fun freshGeneration(): Long {
    routeGeneration += 1
    return routeGeneration
  }
  var linkError by remember { mutableStateOf(false) }
  LaunchedEffect(incoming) {
    val text = incoming ?: return@LaunchedEffect
    try {
      val link = IncomingLink.parse(text) ?: throw IllegalArgumentException("Invalid incoming link")
      val instance = link.instanceUrl ?: groups.defaultInstance().trimEnd('/')
      val found =
        withContext(Dispatchers.IO) {
          TRPCClient(instance).groups(listOf(link.groupId)).firstOrNull { it.id == link.groupId }
        } ?: throw IllegalArgumentException("Group not found")
      val savedInstance = groups.rememberCreated(instance, found.id, found.name)
      backStack.add(GroupRoute(savedInstance, found.id))
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      linkError = true
    }
    onIncomingHandled(text)
  }
  if (linkError)
    AlertDialog(
      onDismissRequest = { linkError = false },
      title = { Text(stringResource(R.string.groups_add_url_title)) },
      text = { Text(stringResource(R.string.groups_add_error)) },
      confirmButton = {
        TextButton(onClick = { linkError = false }) { Text(stringResource(R.string.common_ok)) }
      },
    )
  NavDisplay(
    backStack = backStack,
    transitionSpec = {
      androidx.compose.animation.slideInHorizontally(initialOffsetX = { it }) togetherWith
        androidx.compose.animation.slideOutHorizontally(targetOffsetX = { -it })
    },
    popTransitionSpec = {
      androidx.compose.animation.slideInHorizontally(initialOffsetX = { -it }) togetherWith
        androidx.compose.animation.slideOutHorizontally(targetOffsetX = { it })
    },
    predictivePopTransitionSpec = {
      androidx.compose.animation.slideInHorizontally(initialOffsetX = { -it }) togetherWith
        androidx.compose.animation.slideOutHorizontally(targetOffsetX = { it })
    },
    onBack = {
      if (groupSearchActive) searchBackRequest += 1
      else if (backStack.size > 1) backStack.removeLastOrNull()
    },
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
              onSettings = { backStack.add(SettingsRoute) },
              onScanGroup = { backStack.add(ScanGroupRoute) },
              onOpenGroup = { backStack.add(GroupRoute(it.instanceUrl, it.groupId)) },
              onStar = groups::star,
              onArchive = groups::archive,
              onForget = groups::forget,
            )
          }
        SettingsRoute ->
          NavEntry(route) {
            val context = LocalContext.current
            SettingsRouteContent(
              strings =
                SettingsStringIds(
                  title = R.string.settings_title,
                  done = R.string.settings_done,
                  about = R.string.settings_about,
                  visitWebsite = R.string.settings_website,
                  viewOnGitHub = R.string.settings_github,
                  aboutDescription = R.string.settings_about_description,
                  feedback = R.string.settings_feedback,
                  reportProblem = R.string.settings_report,
                  feedbackDescription = R.string.settings_feedback_description,
                  diagnostics = R.string.settings_diagnostics,
                  exportDebugLogs = R.string.settings_debug_logs,
                  exportDebugLogsDescription = R.string.settings_debug_logs_description,
                  saveDebugLogs = R.string.settings_debug_logs_save,
                  exportingDebugLogs = R.string.settings_debug_logs_exporting,
                  exportDebugLogsFailed = R.string.settings_debug_logs_failed,
                  version = R.string.settings_version,
                ),
              versionText =
                stringResource(
                  R.string.settings_version_value,
                  BuildConfig.VERSION_NAME,
                  BuildConfig.VERSION_CODE,
                ),
              onDone = { backStack.removeLastOrNull() },
              onOpenExternalLink = { url ->
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
              },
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
            val defaultInstance by
              produceState<Result<String>?>(initialValue = null) {
                value =
                  try {
                    Result.success(groups.defaultInstance())
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            val instance = defaultInstance?.getOrNull()
            if (instance != null) {
              val application = LocalContext.current.applicationContext as Application
              val model: GroupCreateViewModel = viewModel {
                GroupCreateViewModel(application, defaultInstanceUrl = instance)
              }
              val state by model.state.collectAsStateWithLifecycle()
              var saveFailed by remember { mutableStateOf(false) }
              val created = state.createdGroup
              LaunchedEffect(created) {
                if (created != null) {
                  try {
                    val savedInstance =
                      groups.rememberCreated(created.instanceUrl, created.id, created.name)
                    groups.setDefaultInstance(created.instanceUrl)
                    backStack.removeLastOrNull()
                    backStack.add(GroupRoute(savedInstance, created.id, freshGeneration()))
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
            } else if (defaultInstance?.isFailure == true)
              Text(stringResource(R.string.groups_storage_error))
            else Text(stringResource(R.string.common_loading))
          }
        is SearchRoute ->
          NavEntry(route) {
            val context = LocalContext.current
            val error = stringResource(R.string.detail_load_error)
            val vm: ExpenseSearchViewModel = viewModel {
              ExpenseSearchViewModel(route.instance, route.group.id, error)
            }
            val state by vm.state.collectAsStateWithLifecycle()
            val labels =
              ExpenseSearchStrings(
                fieldLabel = stringResource(R.string.search_title),
                promptTitle = stringResource(R.string.search_prompt),
                promptDescription = stringResource(R.string.search_hint),
                noResultsTitle = stringResource(R.string.search_no_results),
                noResultsDescription = { context.getString(R.string.search_no_results_for, it) },
                loading = stringResource(R.string.common_loading),
                loadMore = stringResource(R.string.detail_load_more),
                retry = stringResource(R.string.groups_try_again),
                paidBy = { context.getString(R.string.detail_paid_by, it) },
                amount = {
                  formatAmount(it.amount, route.group.currency, route.group.currencyCode)
                },
                date = { displayDate(it.expenseDate) },
                loadingMore = stringResource(R.string.common_loading),
              )
            Scaffold(
              topBar = {
                TopAppBar(
                  title = { Text(stringResource(R.string.search_title)) },
                  navigationIcon = {
                    IconButton(onClick = { backStack.removeLastOrNull() }) {
                      Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                      )
                    }
                  },
                )
              }
            ) { padding ->
              ExpenseSearchScreen(
                state = state,
                onQueryChanged = vm::onQueryChanged,
                onLoadNextPage = vm::loadNextPage,
                onExpenseClick = { expense ->
                  backStack.add(ExpenseDetailDestination(route.instance, route.group, expense.id))
                },
                modifier = Modifier.padding(padding),
                strings = labels,
              )
            }
          }
        is GroupEditDestination ->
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
            val scope = rememberCoroutineScope()
            if (actor?.isSuccess == true) {
              val vm: GroupEditViewModel = viewModel {
                GroupEditViewModel(
                  instanceUrl = route.instance,
                  group = route.group,
                  participantsWithExpenses = route.participantsWithExpenses.toSet(),
                  actorId = actor?.getOrNull(),
                )
              }
              GroupEditRoute(
                viewModel = vm,
                strings = groupEditLabels(),
                onCancel = { backStack.removeLastOrNull() },
                onSaved = { name ->
                  scope.launch {
                    try {
                      groups.renameGroup(route.instance, route.group.id, name)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                      throw cancelled
                    } catch (_: Exception) {
                      /* The group remains reachable under its existing saved name. */
                    }
                    backStack.removeLastOrNull()
                    backStack.removeLastOrNull()
                    backStack.add(GroupRoute(route.instance, route.group.id, freshGeneration()))
                  }
                },
              )
            } else if (actor?.isFailure == true) Text(stringResource(R.string.groups_storage_error))
            else Text(stringResource(R.string.common_loading))
          }
        is ExpenseEditDestination ->
          NavEntry(route) {
            val vm: ExpenseEditViewModel = viewModel {
              ExpenseEditViewModel(route.instance, route.group, route.expense, route.actorId)
            }
            val state by vm.state.collectAsStateWithLifecycle()
            val uploads = rememberDocumentUploadStateHolder(route.instance, state.edit.documents)
            val uploadState by uploads.state.collectAsStateWithLifecycle()
            var receiptImage by remember { mutableStateOf<Uri?>(null) }
            var receiptScanPending by remember { mutableStateOf(false) }
            var receiptCategories by remember { mutableStateOf(emptyList<ReceiptCategory>()) }
            var imagePurpose by rememberSaveable { mutableStateOf<String?>(null) }
            imagePurpose?.let { purpose ->
              ReceiptImagePicker(
                onDismiss = { imagePurpose = null },
                onImage = { uri ->
                  imagePurpose = null
                  if (purpose == "attach") {
                    if (
                      !vm.state.value.isSaving &&
                        !vm.state.value.saved &&
                        !uploads.state.value.unsupported
                    ) {
                      uploads.attach(uri.toString())
                    }
                  } else {
                    receiptImage = uri
                    receiptScanPending = true
                  }
                },
              )
            }
            LaunchedEffect(state.saved) {
              if (state.saved) {
                financeRefreshVersion += 1
                backStack.removeLastOrNull()
                backStack.removeLastOrNull()
                backStack.add(
                  ExpenseDetailDestination(
                    route.instance,
                    route.group,
                    route.expense.id,
                    freshGeneration(),
                  )
                )
              }
            }
            ExpenseFormScreen(
              draft = state.edit.draft,
              expenseDate = state.date,
              expenseId = state.edit.expenseId,
              isReimbursement = state.edit.isReimbursement,
              strings = expenseLabels().copy(title = stringResource(R.string.expense_edit)),
              onDraftChange = vm::updateDraft,
              onExpenseDateChange = vm::updateDate,
              onReimbursementChange = vm::updateReimbursement,
              onSubmit = {
                val latest = uploads.state.value
                if (canSubmitExpense(latest.isUploading, receiptScanPending)) {
                  vm.save(latest.documents)
                }
              },
              onCancel = { backStack.removeLastOrNull() },
              isSubmitting = state.isSaving || uploadState.isUploading || receiptScanPending,
              hasSaveError = state.hasError,
              onAttachPhoto = {
                if (
                  !vm.state.value.isSaving &&
                    !uploadState.isUploading &&
                    !vm.state.value.saved &&
                    !uploads.state.value.unsupported
                ) {
                  imagePurpose = "attach"
                }
              },
              canAttachPhoto = !uploadState.unsupported,
              onReadReceiptPhoto = {
                receiptImage = null
                imagePurpose = "scan"
              },
              additionalContent = {
                CategoryPickerRoute(
                  instanceUrl = route.instance,
                  selected = state.edit.categoryId,
                  onSelected = vm::updateCategory,
                  onCategoriesLoaded = {
                    receiptCategories = it.toReceiptCategories()
                    vm.updateCategories(it)
                  },
                )
                OutlinedTextField(
                  value = state.edit.notes.orEmpty(),
                  onValueChange = vm::updateNotes,
                  label = { Text(stringResource(R.string.expense_notes)) },
                  modifier = Modifier.fillMaxWidth(),
                )
                DocumentAttachments(
                  holder = uploads,
                  enabled = !state.isSaving,
                  canModify = { !vm.state.value.isSaving && !vm.state.value.saved },
                  strings =
                    DocumentAttachmentStrings(
                      uploading = stringResource(R.string.document_uploading),
                      unsupported = stringResource(R.string.document_unsupported),
                      failed = stringResource(R.string.document_failed),
                      remove = stringResource(R.string.document_remove),
                      openImage = stringResource(R.string.document_open_image),
                      closeImage = stringResource(R.string.document_close_image),
                    ),
                )
                ReceiptCapture(
                  imageUri = receiptImage,
                  categories = receiptCategories,
                  strings =
                    ReceiptCaptureStringIds(
                      chooseImage = R.string.receipt_choose,
                      scanning = R.string.receipt_scanning,
                      scanFailed = R.string.receipt_failure,
                      noDetailsFound = R.string.receipt_empty,
                      titleLabel = R.string.receipt_title,
                      totalLabel = R.string.receipt_total,
                      dateLabel = R.string.receipt_date,
                      notAttached = R.string.receipt_not_attached,
                    ),
                  onScan = vm::applyReceipt,
                  onScanningChanged = { receiptScanPending = it },
                )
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
                onEdit = { expense ->
                  backStack.add(
                    ExpenseEditDestination(route.instance, route.group, expense, actor?.getOrNull())
                  )
                },
                onDeleted = {
                  backStack.removeLastOrNull()
                  backStack.removeLastOrNull()
                  backStack.add(GroupRoute(route.instance, route.group.id, freshGeneration()))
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
            val defaultSplit by
              produceState<Result<dev.msfjarvis.spliit.android.domain.defaultsplit.DefaultSplit?>?>(
                initialValue = null,
                route,
              ) {
                value =
                  try {
                    Result.success(
                      groups.defaultSplit(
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
            val lastPaidCurrency by
              produceState<Result<String?>?>(initialValue = null, route) {
                value =
                  try {
                    Result.success(groups.lastPaidCurrencyCode(route.instance, route.group.id))
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            if (
              actor?.isSuccess == true &&
                defaultSplit?.isSuccess == true &&
                lastPaidCurrency?.isSuccess == true
            ) {
              val entry: ExpenseEntryViewModel = viewModel {
                ExpenseEntryViewModel(
                  instanceUrl = route.instance,
                  groupId = route.group.id,
                  participants = route.group.participants,
                  groupCurrencyCode = route.group.currencyCode,
                  actorId = actor?.getOrNull(),
                  defaultSplit = defaultSplit?.getOrNull(),
                  lastPaidCurrencyCode = lastPaidCurrency?.getOrNull(),
                  onRememberPaidCurrency = { currencyCode ->
                    groups.rememberPaidCurrency(route.instance, route.group.id, currencyCode)
                  },
                  onSaveDefaultSplit = { split ->
                    groups.saveDefaultSplit(route.instance, route.group.id, split)
                  },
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
            } else if (
              actor?.isFailure == true ||
                defaultSplit?.isFailure == true ||
                lastPaidCurrency?.isFailure == true
            ) {
              Text(stringResource(R.string.groups_storage_error))
            } else {
              Text(stringResource(R.string.common_loading))
            }
          }
        is GroupRoute ->
          NavEntry(route) {
            val context = LocalContext.current
            val error = stringResource(R.string.detail_load_error)
            var selectedTabName by
              rememberSaveable(route.groupId) {
                mutableStateOf(GroupTab.EXPENSES.name)
              }
            var tabBeforeSearchName by
              rememberSaveable(route.groupId) {
                mutableStateOf(GroupTab.EXPENSES.name)
              }
            val selectedTab = GroupTab.valueOf(selectedTabName)
            val tabs = remember { GroupTab.entries.filter { it != GroupTab.SEARCH } }
            val pagerState =
              rememberPagerState(
                initialPage =
                  tabs
                    .indexOf(
                      if (selectedTab == GroupTab.SEARCH) GroupTab.valueOf(tabBeforeSearchName)
                      else selectedTab
                    )
                    .coerceAtLeast(0),
                pageCount = { tabs.size },
              )
            val searchTextFieldState = rememberTextFieldState()
            val searchBarState = rememberSearchBarState()
            val searchFocusRequester = remember { FocusRequester() }
            val isCommittedGroupDestination = backStack.lastOrNull() == route
            val currentSelectedTab by rememberUpdatedState(selectedTab)
            LaunchedEffect(selectedTab, pagerState) {
              if (selectedTab != GroupTab.SEARCH) {
                val page = tabs.indexOf(selectedTab)
                if (pagerState.currentPage != page) pagerState.animateScrollToPage(page)
              }
            }
            LaunchedEffect(pagerState, tabs) {
              snapshotFlow { pagerState.settledPage }
                .collect { page ->
                  if (currentSelectedTab != GroupTab.SEARCH) selectedTabName = tabs[page].name
                }
            }
            LaunchedEffect(selectedTab, isCommittedGroupDestination) {
              if (selectedTab == GroupTab.SEARCH && isCommittedGroupDestination) {
                searchFocusRequester.requestFocus()
              }
            }
            SideEffect {
              groupSearchActive = isCommittedGroupDestination && selectedTab == GroupTab.SEARCH
            }
            LaunchedEffect(searchBackRequest) {
              if (searchBackRequest > 0 && backStack.lastOrNull() == route) {
                selectedTabName = tabBeforeSearchName
              }
            }
            fun openSearch() {
              if (selectedTab != GroupTab.SEARCH) tabBeforeSearchName = selectedTab.name
              selectedTabName = GroupTab.SEARCH.name
            }
            BackHandler(enabled = selectedTab == GroupTab.SEARCH && isCommittedGroupDestination) {
              selectedTabName = tabBeforeSearchName
            }
            val model: GroupDetailViewModel = viewModel {
              GroupDetailViewModel(route.instance, route.groupId, error)
            }
            val state = model.state.collectAsStateWithLifecycle()
            val group = state.value.group
            val searchViewModel = group?.let { loadedGroup ->
              viewModel<ExpenseSearchViewModel>(
                key = "search:${route.instance}:${loadedGroup.id}"
              ) {
                ExpenseSearchViewModel(route.instance, loadedGroup.id, error)
              }
            }
            LaunchedEffect(selectedTab, searchViewModel) {
              if (selectedTab != GroupTab.SEARCH) {
                searchViewModel?.cancelSearch()
                searchTextFieldState.clearText()
              }
            }
            val participantIds = group?.participants?.map { it.id }.orEmpty()
            val identity by
              produceState<Result<ActiveParticipant?>?>(
                initialValue = null,
                route.instance,
                route.groupId,
                participantIds,
              ) {
                val loadedGroup = group ?: return@produceState
                value =
                  try {
                    Result.success(groups.identity(route.instance, loadedGroup.id, participantIds))
                  } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                  } catch (error: Exception) {
                    Result.failure(error)
                  }
              }
            var savedIdentity by
              remember(route.instance, route.groupId) {
                mutableStateOf<ActiveParticipant?>(null)
              }
            val scope = rememberCoroutineScope()
            if (group != null && identity?.isSuccess == true) {
              ActiveParticipantPrompt(
                groupKey = "${route.instance}:${group.id}",
                participants = group.participants.map { IdentityParticipant(it.id, it.name) },
                selection = resolveIdentity(savedIdentity, identity?.getOrNull(), participantIds),
                onSelect = { selected ->
                  scope.launch {
                    try {
                      groups.setIdentity(route.instance, group.id, selected)
                      savedIdentity = selected
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                      throw cancelled
                    } catch (_: Exception) {
                      // Leave the prompt available so the user can try again.
                    }
                  }
                },
                strings =
                  ActiveParticipantPromptStrings(
                    message = R.string.identity_prompt_message,
                    nobody = R.string.identity_nobody,
                    notNow = R.string.identity_not_now,
                  ),
              )
            }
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
            Scaffold(
              contentWindowInsets =
                androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(
                  androidx.compose.foundation.layout.WindowInsetsSides.Horizontal +
                    androidx.compose.foundation.layout.WindowInsetsSides.Bottom
                ),
              topBar = {
                if (selectedTab == GroupTab.SEARCH && isCommittedGroupDestination) {
                  androidx.compose.material3.TopAppBar(
                    title = {
                      SearchBarDefaults.InputField(
                        textFieldState = searchTextFieldState,
                        searchBarState = searchBarState,
                        onSearch = {
                          searchViewModel?.onQueryChanged(searchTextFieldState.text.toString())
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester),
                        placeholder = { Text(stringResource(R.string.search_title)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                          IconButton(
                            onClick = {
                              if (searchTextFieldState.text.isNotEmpty()) {
                                searchTextFieldState.clearText()
                              } else {
                                searchViewModel?.cancelSearch()
                                searchTextFieldState.clearText()
                                selectedTabName = tabBeforeSearchName
                              }
                            }
                          ) {
                            Icon(
                              Icons.Filled.Close,
                              contentDescription =
                                stringResource(
                                  if (searchTextFieldState.text.isNotEmpty()) R.string.search_clear
                                  else R.string.search_close
                                ),
                            )
                          }
                        },
                      )
                    },
                    navigationIcon = {
                      IconButton(
                        onClick = {
                          searchViewModel?.cancelSearch()
                          searchTextFieldState.clearText()
                          selectedTabName = tabBeforeSearchName
                        }
                      ) {
                        Icon(
                          Icons.AutoMirrored.Filled.ArrowBack,
                          contentDescription = stringResource(R.string.common_back),
                        )
                      }
                    },
                  )
                } else {
                  androidx.compose.material3.TopAppBar(
                    title = {
                      Text(state.value.group?.name ?: stringResource(R.string.detail_title))
                    },
                    navigationIcon = {
                      IconButton(
                        onClick = {
                          if (selectedTab == GroupTab.SEARCH && isCommittedGroupDestination) {
                            selectedTabName = tabBeforeSearchName
                          } else {
                            backStack.removeLastOrNull()
                          }
                        }
                      ) {
                        Icon(
                          Icons.AutoMirrored.Filled.ArrowBack,
                          contentDescription = stringResource(R.string.common_back),
                        )
                      }
                    },
                    actions = {
                      if (group != null)
                        IconButton(onClick = ::openSearch) {
                          Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.search_title),
                          )
                        }
                      IconButton(
                        onClick = {
                          val link =
                            Uri.parse(route.instance)
                              .buildUpon()
                              .appendPath("groups")
                              .appendPath(route.groupId)
                              .build()
                              .toString()
                          val intent =
                            Intent(Intent.ACTION_SEND)
                              .setType("text/plain")
                              .putExtra(Intent.EXTRA_TEXT, link)
                          context.startActivity(
                            Intent.createChooser(intent, context.getString(R.string.group_share))
                          )
                        }
                      ) {
                        Icon(
                          Icons.Filled.Share,
                          contentDescription = stringResource(R.string.group_share),
                        )
                      }
                    },
                  )
                }
              },
            ) { contentPadding ->
              Box(Modifier.fillMaxSize().padding(contentPadding)) {
                Column(Modifier.fillMaxSize()) {
                  if (selectedTab != GroupTab.SEARCH) {
                    PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                      tabs.forEach { tab ->
                        val label =
                          when (tab) {
                            GroupTab.EXPENSES -> stringResource(R.string.detail_expenses)
                            GroupTab.BALANCES -> stringResource(R.string.finance_balances)
                            GroupTab.TOTALS -> stringResource(R.string.finance_totals)
                            GroupTab.ACTIVITY -> stringResource(R.string.finance_activity)
                            GroupTab.SEARCH -> ""
                          }
                        Tab(
                          selected = selectedTab == tab,
                          onClick = { selectedTabName = tab.name },
                          text = { Text(label) },
                        )
                      }
                    }
                  }
                  if (selectedTab != GroupTab.SEARCH) {
                    HorizontalPager(
                      state = pagerState,
                      modifier = Modifier.weight(1f),
                      key = { page -> tabs[page].name },
                    ) { page ->
                      when (tabs[page]) {
                        GroupTab.EXPENSES ->
                          GroupDetailScreen(
                            state = state.value,
                            onBack = { backStack.removeLastOrNull() },
                            onRefresh = model::refresh,
                            onLoadMore = model::loadMore,
                            onExpenseClick =
                              state.value.group?.let { group ->
                                { expense ->
                                  backStack.add(
                                    ExpenseDetailDestination(route.instance, group, expense.id)
                                  )
                                }
                              },
                            onAddExpense =
                              state.value.group?.let { group ->
                                { backStack.add(ExpenseRoute(route.instance, group)) }
                              },
                            onBalances = { selectedTabName = GroupTab.BALANCES.name },
                            onTotals = { selectedTabName = GroupTab.TOTALS.name },
                            onActivity = { selectedTabName = GroupTab.ACTIVITY.name },
                            onSearch = if (group != null) ::openSearch else null,
                            onShare = null,
                            modifier = Modifier.fillMaxSize(),
                            showTopBar = false,
                            showNavigation = false,
                            onEditGroup =
                              state.value.group?.let { group ->
                                {
                                  backStack.add(
                                    GroupEditDestination(
                                      route.instance,
                                      group,
                                      state.value.participantsWithExpenses,
                                    )
                                  )
                                }
                              },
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
                                editGroup = stringResource(R.string.group_edit),
                                share = stringResource(R.string.group_share),
                                search = stringResource(R.string.search_title),
                              ),
                          )
                        GroupTab.BALANCES ->
                          FinanceRouteScreen(
                            FinanceRoute(route.instance, route.groupId, false),
                            groups,
                            onBack = {},
                            showTopBar = false,
                            refreshVersion = financeRefreshVersion,
                          )
                        GroupTab.TOTALS ->
                          FinanceRouteScreen(
                            FinanceRoute(route.instance, route.groupId, true),
                            groups,
                            onBack = {},
                            showTopBar = false,
                            refreshVersion = financeRefreshVersion,
                          )
                        GroupTab.ACTIVITY ->
                          ActivityRouteScreen(
                            ActivityRoute(route.instance, route.groupId),
                            onBack = {},
                            showTopBar = false,
                          )
                        GroupTab.SEARCH -> Unit
                      }
                    }
                  }
                  val searchGroup = group
                  if (selectedTab == GroupTab.SEARCH && isCommittedGroupDestination) {
                    if (searchGroup != null && searchViewModel != null) {
                      val vm = searchViewModel
                      val searchState by vm.state.collectAsStateWithLifecycle()
                      LaunchedEffect(searchTextFieldState, vm) {
                        snapshotFlow { searchTextFieldState.text.toString() }
                          .collect(vm::onQueryChanged)
                      }
                      ExpenseSearchScreen(
                        state = searchState,
                        onQueryChanged = vm::onQueryChanged,
                        onLoadNextPage = vm::loadNextPage,
                        onExpenseClick = { expense ->
                          backStack.add(
                            ExpenseDetailDestination(route.instance, searchGroup, expense.id)
                          )
                        },
                        modifier = Modifier.fillMaxSize(),
                        strings =
                          ExpenseSearchStrings(
                            fieldLabel = stringResource(R.string.search_title),
                            promptTitle = stringResource(R.string.search_prompt),
                            promptDescription = stringResource(R.string.search_hint),
                            noResultsTitle = stringResource(R.string.search_no_results),
                            noResultsDescription = {
                              context.getString(R.string.search_no_results_for, it)
                            },
                            loading = stringResource(R.string.common_loading),
                            loadMore = stringResource(R.string.detail_load_more),
                            retry = stringResource(R.string.groups_try_again),
                            paidBy = { context.getString(R.string.detail_paid_by, it) },
                            amount = {
                              formatAmount(
                                it.amount,
                                searchGroup.currency,
                                searchGroup.currencyCode,
                              )
                            },
                            date = { displayDate(it.expenseDate) },
                            loadingMore = stringResource(R.string.common_loading),
                          ),
                        showSearchBar = false,
                      )
                    }
                  }
                }
              }
            }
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
