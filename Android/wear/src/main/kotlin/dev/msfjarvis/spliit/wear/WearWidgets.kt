/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.remote.creation.compose.action.RemoteAction
import androidx.compose.remote.creation.compose.action.rememberPendingIntentAction
import androidx.compose.remote.creation.compose.capture.RemoteImageVector
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteDrawScope
import androidx.compose.remote.creation.compose.layout.RemoteOffset
import androidx.compose.remote.creation.compose.layout.RemotePaddingValues
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.border
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.clip
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.fillMaxWidth
import androidx.compose.remote.creation.compose.modifier.height
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.modifier.size
import androidx.compose.remote.creation.compose.shapes.RemoteCircleShape
import androidx.compose.remote.creation.compose.shapes.RemoteRoundedCornerShape
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemotePaintingStyle
import androidx.compose.remote.creation.compose.state.rb
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.compose.state.rsp
import androidx.compose.remote.creation.compose.text.RemoteFontWeight
import androidx.compose.remote.creation.compose.text.RemoteTextAlign
import androidx.compose.remote.creation.compose.text.RemoteTextOverflow
import androidx.compose.remote.creation.compose.text.RemoteTypeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.glance.wear.AssociateWithGlanceWearWidget
import androidx.glance.wear.GlanceWearWidget
import androidx.glance.wear.GlanceWearWidgetService
import androidx.glance.wear.WearWidgetData
import androidx.glance.wear.WearWidgetDocument
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import androidx.glance.wear.core.WidgetInstanceId
import androidx.glance.wear.tooling.preview.RectangularAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.RoundAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.SquircleAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.WearWidgetPreview
import androidx.wear.compose.remote.material3.RemoteBorderStroke
import androidx.wear.compose.remote.material3.RemoteButton
import androidx.wear.compose.remote.material3.RemoteButtonDefaults
import androidx.wear.compose.remote.material3.RemoteCurvedProgressIndicator
import androidx.wear.compose.remote.material3.RemoteIcon
import androidx.wear.compose.remote.material3.RemoteIconButton
import androidx.wear.compose.remote.material3.RemoteIconButtonDefaults
import androidx.wear.compose.remote.material3.RemoteProgressIndicatorDefaults
import androidx.wear.compose.remote.material3.RemoteText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object WidgetColors {
  val OledBlack = Color(0xFF000000)
  val CardBackground = Color(0xFF14181B)
  val Surface = Color(0xFF262B30)
  val RowSurface = Color(0xFF21262A)
  val Border = Color(0xFF394047)
  val RowBorder = Color(0xFF32383E)
  val BadgeCircle = Color(0xFF32373D)
  val Mint = Color(0xFF84E8B2)
  val MintBright = Color(0xFF8CEEB8)
  val MintContainer = Color(0xFF1E352A)
  val Coral = Color(0xFFE97254)
  val CoralContainer = Color(0xFF3B221C)
  val Amber = Color(0xFFFFD180)
  val Track = Color(0xFF24292C)
  val TextPrimary = Color(0xFFF3F5F7)
  val TextSecondary = Color(0xFFB4BCC2)
  val HeaderText = Color(0xFFD5DCE1)
  val PlusSurface = Color(0xFF2B2F34)
}

internal enum class WidgetLayoutMode {
  SMALL,
  LARGE,
  FULL_ROUND,
}

internal enum class BalanceTone(
  val accent: Color,
  val arc: Color,
  val badgeContainer: Color,
  val rightProgress: Float,
) {
  POSITIVE(WidgetColors.MintBright, WidgetColors.Mint, WidgetColors.MintContainer, 0.72f),
  NEGATIVE(WidgetColors.Coral, WidgetColors.Coral, WidgetColors.CoralContainer, 0.72f),
  SETTLED(WidgetColors.Mint, WidgetColors.Mint, WidgetColors.MintContainer, 1f),
  NEUTRAL(WidgetColors.TextPrimary, WidgetColors.Border, WidgetColors.BadgeCircle, 0f),
}

internal data class BalanceWidgetUiState(
  val headerLabel: String,
  val initials: String,
  val amountText: String,
  val detailText: String,
  val actionLabel: String,
  val tone: BalanceTone,
  val hasLiveAmount: Boolean,
  val isStale: Boolean,
)

internal data class ExpenseRowUiModel(
  val title: String,
  val subtitle: String,
  val amountText: String,
  val isPositiveHighlight: Boolean,
  val isReimbursement: Boolean,
)

internal data class RecentExpensesWidgetUiState(
  val headerLabel: String,
  val groupName: String,
  val rows: List<ExpenseRowUiModel>,
  val statusMessage: String?,
  val staleBanner: String?,
  val fullActionLabel: String,
)

internal fun resolveWidgetLayoutMode(params: WearWidgetParams): WidgetLayoutMode =
  when {
    params.widthDp >= 180f && params.heightDp >= 180f -> WidgetLayoutMode.FULL_ROUND
    params.containerType == ContainerInfo.CONTAINER_TYPE_SMALL && params.heightDp < 90f ->
      WidgetLayoutMode.SMALL
    params.containerType == ContainerInfo.CONTAINER_TYPE_LARGE ||
      params.containerType == ContainerInfo.CONTAINER_TYPE_TILE_COMPAT ||
      params.heightDp >= 90f -> WidgetLayoutMode.LARGE
    else -> WidgetLayoutMode.SMALL
  }

internal fun participantInitials(name: String): String {
  val parts = name.trim().split(Regex("\\s+")).filter(String::isNotBlank)
  return when (parts.size) {
    0 -> "$"
    1 -> parts[0].take(2).uppercase()
    else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
  }
}

internal fun toBalanceWidgetUiState(context: Context, state: WearSnapshot): BalanceWidgetUiState {
  val balance = state.participantBalance
  val hasLiveAmount = state.isFresh && balance != null
  val amountText =
    if (hasLiveAmount) {
      val formatted = formatMoney(abs(balance), state.currencyCode, state.currencySymbol)
      when {
        balance > 0L -> "+$formatted"
        balance < 0L -> "-$formatted"
        else -> formatted
      }
    } else {
      context.getString(R.string.open_spliit_to_sync)
    }
  val tone =
    when {
      !hasLiveAmount -> BalanceTone.NEUTRAL
      balance > 0L -> BalanceTone.POSITIVE
      balance < 0L -> BalanceTone.NEGATIVE
      else -> BalanceTone.SETTLED
    }
  val detailText =
    when {
      !state.isFresh && state.error != null -> context.getString(R.string.sync_issue_short)
      state.groupId.isBlank() -> context.getString(R.string.choose_group_person)
      !state.isFresh -> context.getString(R.string.saved_data_out_of_date)
      balance == null -> context.getString(R.string.choose_group_person)
      balance > 0L -> context.getString(R.string.balance_is_owed, state.participantName)
      balance < 0L -> context.getString(R.string.balance_owes, state.participantName)
      else -> context.getString(R.string.balance_settled, state.participantName)
    }
  return BalanceWidgetUiState(
    headerLabel =
      state.participantName
        .trim()
        .ifBlank { context.getString(R.string.widget_balance) }
        .uppercase(),
    initials = participantInitials(state.participantName),
    amountText = amountText,
    detailText = detailText,
    actionLabel = context.getString(R.string.widget_open_spliit),
    tone = tone,
    hasLiveAmount = hasLiveAmount,
    isStale = !state.isFresh && (state.error != null || state.groupId.isNotBlank()),
  )
}

internal fun toRecentExpensesWidgetUiState(
  context: Context,
  state: WearSnapshot,
): RecentExpensesWidgetUiState {
  val statusMessage =
    when {
      state.recentExpenses.isNotEmpty() -> null
      state.error != null -> context.getString(R.string.refresh_expenses_failed)
      state.groupId.isBlank() -> context.getString(R.string.setup_to_see_expenses)
      else -> context.getString(R.string.no_expenses_yet)
    }
  val staleBanner =
    if (state.recentExpenses.isNotEmpty() && !state.isFresh) {
      context.getString(
        if (state.error != null) R.string.refresh_failed_saved_data
        else R.string.saved_data_out_of_date
      )
    } else null
  val rows =
    state.recentExpenses.map { expense ->
      val paidByMe =
        state.participantName.isNotBlank() &&
          expense.payer.equals(state.participantName, ignoreCase = true)
      val subtitle =
        when {
          expense.isReimbursement -> context.getString(R.string.widget_reimbursement)
          paidByMe -> context.getString(R.string.widget_you_paid)
          else -> context.getString(R.string.widget_paid_by, expense.payer)
        }
      ExpenseRowUiModel(
        title = expense.title,
        subtitle = subtitle,
        amountText = formatMoney(expense.amount, state.currencyCode, state.currencySymbol),
        isPositiveHighlight = paidByMe || expense.isReimbursement,
        isReimbursement = expense.isReimbursement,
      )
    }
  return RecentExpensesWidgetUiState(
    headerLabel = context.getString(R.string.widget_recent_expenses).uppercase(),
    groupName = state.groupName.ifBlank { context.getString(R.string.choose_group) },
    rows = rows,
    statusMessage = statusMessage,
    staleBanner = staleBanner,
    fullActionLabel = context.getString(R.string.widget_view_all_transactions),
  )
}

internal object WearWidgetUpdater {
  private const val TAG = "WearWidgetUpdater"
  private val updateMutex = Mutex()
  val recentExpensesWidget = RecentExpensesWidget()
  val participantBalanceWidget = ParticipantBalanceWidget()

  suspend fun refreshAll(context: Context) {
    val appContext = context.applicationContext
    updateMutex.withLock {
      updateSafely(recentExpensesWidget, appContext, "RecentExpensesWidget")
      updateSafely(participantBalanceWidget, appContext, "ParticipantBalanceWidget")
      WearTileUpdater.requestAll(appContext)
    }
  }

  private suspend fun updateSafely(widget: GlanceWearWidget, context: Context, name: String) {
    try {
      widget.triggerUpdateAll(context)
    } catch (timeout: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "$name update timed out", timeout)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (error: Exception) {
      Log.e(TAG, "Failed to update $name", error)
    }
  }
}

class RecentExpensesWidget : GlanceWearWidget() {
  override suspend fun provideWidgetData(
    context: Context,
    params: WearWidgetParams,
  ): WearWidgetData =
    buildRecentExpensesDocument(context, params, WearRepository(context).snapshot())
}

class ParticipantBalanceWidget : GlanceWearWidget() {
  override suspend fun provideWidgetData(
    context: Context,
    params: WearWidgetParams,
  ): WearWidgetData = buildBalanceDocument(context, params, WearRepository(context).snapshot())
}

@AssociateWithGlanceWearWidget(RecentExpensesWidget::class)
class RecentExpensesWidgetService : GlanceWearWidgetService() {
  override val widget: GlanceWearWidget = WearWidgetUpdater.recentExpensesWidget
}

@AssociateWithGlanceWearWidget(ParticipantBalanceWidget::class)
class ParticipantBalanceWidgetService : GlanceWearWidgetService() {
  override val widget: GlanceWearWidget = WearWidgetUpdater.participantBalanceWidget
}

internal fun buildBalanceDocument(
  context: Context,
  params: WearWidgetParams,
  snapshot: WearSnapshot,
): WearWidgetDocument {
  val uiState = toBalanceWidgetUiState(context, snapshot)
  val mode = resolveWidgetLayoutMode(params)
  val isTileCompat = params.containerType == ContainerInfo.CONTAINER_TYPE_TILE_COMPAT
  val density = context.resources.displayMetrics.density
  return wearDocument(isSeamlessBlack = mode == WidgetLayoutMode.FULL_ROUND || isTileCompat) {
    val openApp = rememberOpenWearAppAction(requestCode = 1)
    when (mode) {
      WidgetLayoutMode.FULL_ROUND ->
        BalanceFullRoundContent(uiState, params.widthDp, params.heightDp, density, openApp)
      WidgetLayoutMode.LARGE ->
        BalanceLargeContent(state = uiState, isTileCompat = isTileCompat, openApp = openApp)
      WidgetLayoutMode.SMALL -> BalanceSmallContent(uiState, openApp)
    }
  }
}

internal fun buildRecentExpensesDocument(
  context: Context,
  params: WearWidgetParams,
  snapshot: WearSnapshot,
): WearWidgetDocument {
  val uiState = toRecentExpensesWidgetUiState(context, snapshot)
  val mode = resolveWidgetLayoutMode(params)
  val isTileCompat = params.containerType == ContainerInfo.CONTAINER_TYPE_TILE_COMPAT
  val density = context.resources.displayMetrics.density
  return wearDocument(isSeamlessBlack = mode == WidgetLayoutMode.FULL_ROUND || isTileCompat) {
    val openApp = rememberOpenWearAppAction(requestCode = 2)
    when (mode) {
      WidgetLayoutMode.FULL_ROUND ->
        RecentExpensesFullRoundContent(uiState, params.widthDp, params.heightDp, density, openApp)
      WidgetLayoutMode.LARGE ->
        RecentExpensesLargeContent(
          state = uiState,
          heightDp = params.heightDp,
          isNarrow = !isTileCompat && params.widthDp <= 165f,
          isTileCompat = isTileCompat,
          openApp = openApp,
        )
      WidgetLayoutMode.SMALL -> RecentExpensesSmallContent(uiState, openApp)
    }
  }
}

private fun wearDocument(
  isSeamlessBlack: Boolean,
  content: @RemoteComposable @Composable () -> Unit,
): WearWidgetDocument {
  val bg = if (isSeamlessBlack) WidgetColors.OledBlack else WidgetColors.CardBackground
  return WearWidgetDocument(
    edgeToEdge = isSeamlessBlack,
    background = { RemoteBox(RemoteModifier.fillMaxSize().background(bg.rc)) },
    content = content,
  )
}

@RemoteComposable
@Composable
private fun rememberOpenWearAppAction(requestCode: Int): RemoteAction =
  rememberPendingIntentAction { ctx ->
    PendingIntent.getActivity(
      ctx,
      requestCode,
      Intent(ctx, WearHomeActivity::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

// --- Balance widget layouts ---

@RemoteComposable
@Composable
private fun BalanceFullRoundContent(
  state: BalanceWidgetUiState,
  widthDp: Float,
  heightDp: Float,
  density: Float,
  openApp: RemoteAction,
) {
  val scale = min(widthDp, heightDp) / 227f
  val arcColors =
    RemoteProgressIndicatorDefaults.colors(
      indicatorColor = state.tone.arc.rc,
      trackColor = WidgetColors.Track.rc,
    )
  val stroke = (5.5f * scale).rdp
  val arcPadding = (11f * scale).rdp

  RemoteBox(modifier = RemoteModifier.fillMaxSize().clickable(openApp)) {
    // Left + right symmetrical arcs via off-the-shelf RemoteCurvedProgressIndicator
    RemoteCurvedProgressIndicator(
      progress = (if (state.hasLiveAmount) 1f else 0f).rf,
      startAngle = 152f.rf,
      sweepAngle = 82f.rf,
      colors = arcColors,
      strokeWidth = stroke,
      padding = arcPadding,
      gapAngleDegrees = 0f.rf,
      dotCollapsible = false.rb,
    )
    RemoteCurvedProgressIndicator(
      progress = state.tone.rightProgress.rf,
      startAngle = 306f.rf,
      sweepAngle = 82f.rf,
      colors = arcColors,
      strokeWidth = stroke,
      padding = arcPadding,
      gapAngleDegrees = 0f.rf,
      dotCollapsible = false.rb,
    )
    CurvedHeaderCanvas(
      text = state.headerLabel.take(14),
      widthDp = widthDp,
      heightDp = heightDp,
      density = density,
      insetDp = 19.5f * scale,
      textSp = 10f * scale,
      textWeight = 600,
      textColor = WidgetColors.TextPrimary,
      startAngle = 275f,
      leadingBadgeInitials = state.initials,
      leadingBadgeAccent = state.tone.accent,
      leadingBadgeContainer = state.tone.badgeContainer,
    )

    RemoteColumn(
      modifier =
        RemoteModifier.fillMaxSize()
          .padding(
            start = (24f * scale).rdp,
            end = (24f * scale).rdp,
            top = (62f * scale).rdp,
            bottom = (14f * scale).rdp,
          ),
      horizontalAlignment = RemoteAlignment.CenterHorizontally,
      verticalArrangement = RemoteArrangement.SpaceBetween,
    ) {
      BalanceHeroReadout(state = state, baseAmountSp = 35f * scale, detailSp = 12f * scale)
      RemoteColumn(
        horizontalAlignment = RemoteAlignment.CenterHorizontally,
        verticalArrangement = RemoteArrangement.spacedBy((9f * scale).rdp),
      ) {
        ActionPillButton(
          label = state.actionLabel,
          onClick = openApp,
          heightDp = 36f * scale,
          fontSp = 12.5f * scale,
          leadingIcon = WearWidgetIcons.Handshake,
          iconSizeDp = 16f * scale,
        )
        RemoteIconButton(
          onClick = openApp,
          modifier = RemoteModifier.size((22f * scale).rdp),
          colors =
            RemoteIconButtonDefaults.filledIconButtonColors(
              containerColor = WidgetColors.PlusSurface.rc,
              contentColor = WidgetColors.TextSecondary.rc,
            ),
          border = RemoteBorderStroke(0.5f.rdp, WidgetColors.Border.rc),
        ) {
          RemoteIcon(
            imageVector = WearWidgetIcons.Add,
            contentDescription = state.actionLabel.rs,
            tint = WidgetColors.TextSecondary.rc,
            modifier = RemoteModifier.size((12f * scale).rdp),
          )
        }
      }
    }
  }
}

@RemoteComposable
@Composable
private fun BalanceLargeContent(
  state: BalanceWidgetUiState,
  isTileCompat: Boolean,
  openApp: RemoteAction,
) {
  RemoteColumn(
    modifier =
      RemoteModifier.fillMaxSize()
        .padding(
          horizontal = (if (isTileCompat) 4f else 0f).rdp,
          vertical = (if (isTileCompat) 4f else 0f).rdp,
        )
        .clickable(openApp),
    horizontalAlignment = RemoteAlignment.CenterHorizontally,
    verticalArrangement = RemoteArrangement.SpaceBetween,
  ) {
    RemoteRow(
      verticalAlignment = RemoteAlignment.CenterVertically,
      horizontalArrangement = RemoteArrangement.spacedBy(6.rdp),
    ) {
      InitialsBadge(
        initials = state.initials,
        accent = state.tone.accent,
        container = state.tone.badgeContainer,
        sizeDp = if (isTileCompat) 22f else 18f,
        fontSp = if (isTileCompat) 9f else 8f,
      )
      SingleLineText(
        text = state.headerLabel,
        color = WidgetColors.HeaderText,
        fontSizeSp = if (isTileCompat) 11.5f else 10f,
        fontWeight = RemoteFontWeight.SemiBold,
      )
    }
    BalanceHeroReadout(
      state = state,
      baseAmountSp = if (isTileCompat) 34f else 29f,
      detailSp = if (isTileCompat) 12f else 10.5f,
    )
    ActionPillButton(
      label = state.actionLabel,
      onClick = openApp,
      heightDp = if (isTileCompat) 34f else 26f,
      fontSp = if (isTileCompat) 12f else 10.5f,
      leadingIcon = WearWidgetIcons.Handshake,
      iconSizeDp = if (isTileCompat) 15f else 12f,
      padStartDp = if (isTileCompat) 14f else 10f,
      padEndDp = if (isTileCompat) 16f else 12f,
      spacingDp = if (isTileCompat) 6f else 5f,
    )
  }
}

@RemoteComposable
@Composable
private fun BalanceSmallContent(state: BalanceWidgetUiState, openApp: RemoteAction) {
  RemoteRow(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    verticalAlignment = RemoteAlignment.CenterVertically,
    horizontalArrangement = RemoteArrangement.spacedBy(8.rdp),
  ) {
    InitialsBadge(
      initials = state.initials,
      accent = state.tone.accent,
      container = state.tone.badgeContainer,
      sizeDp = 32f,
      fontSp = 11f,
    )
    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      SingleLineText(
        text = state.amountText,
        color = state.tone.accent,
        fontSizeSp = if (state.hasLiveAmount) 17.5f else 12f,
        fontWeight = RemoteFontWeight.Bold,
      )
      SingleLineText(
        text = state.detailText,
        color = if (state.isStale) WidgetColors.Amber else WidgetColors.TextSecondary,
        fontSizeSp = 10f,
      )
    }
  }
}

@RemoteComposable
@Composable
private fun BalanceHeroReadout(
  state: BalanceWidgetUiState,
  baseAmountSp: Float,
  detailSp: Float,
) {
  val amountSp =
    when {
      !state.hasLiveAmount -> baseAmountSp * 0.48f
      state.amountText.length >= 11 -> baseAmountSp * 0.68f
      state.amountText.length >= 9 -> baseAmountSp * 0.78f
      state.amountText.length >= 8 -> baseAmountSp * 0.86f
      else -> baseAmountSp
    }
  // Rely on RemoteColumn horizontal centering rather than RemoteTextAlign.Center or negative
  // letterSpacing, which offset and clip wrap-content text on watch Remote Compose players.
  RemoteColumn(
    modifier = RemoteModifier.fillMaxWidth(),
    horizontalAlignment = RemoteAlignment.CenterHorizontally,
  ) {
    RemoteText(
      text = state.amountText.rs,
      color = state.tone.accent.rc,
      fontSize = amountSp.rsp,
      fontWeight = RemoteFontWeight.Bold,
      overflow = RemoteTextOverflow.Ellipsis,
      maxLines = if (state.hasLiveAmount) 1 else 2,
    )
    SingleLineText(
      text = state.detailText,
      color = if (state.isStale) WidgetColors.Amber else WidgetColors.TextSecondary,
      fontSizeSp = detailSp,
      modifier = RemoteModifier.padding(top = 2.rdp),
    )
  }
}

// --- Recent expenses widget layouts ---

@RemoteComposable
@Composable
private fun RecentExpensesFullRoundContent(
  state: RecentExpensesWidgetUiState,
  widthDp: Float,
  heightDp: Float,
  density: Float,
  openApp: RemoteAction,
) {
  val scale = min(widthDp, heightDp) / 227f
  RemoteBox(modifier = RemoteModifier.fillMaxSize().clickable(openApp)) {
    CurvedHeaderCanvas(
      text = state.headerLabel,
      widthDp = widthDp,
      heightDp = heightDp,
      density = density,
      insetDp = 22f * scale,
      textSp = 10.5f * scale,
      textWeight = 500,
      textColor = WidgetColors.HeaderText,
      startAngle = 270f,
    )
    RemoteColumn(
      modifier =
        RemoteModifier.fillMaxSize()
          .padding(
            start = (20f * scale).rdp,
            end = (20f * scale).rdp,
            top = (54f * scale).rdp,
            bottom = (26f * scale).rdp,
          ),
      horizontalAlignment = RemoteAlignment.CenterHorizontally,
      verticalArrangement = RemoteArrangement.SpaceBetween,
    ) {
      if (state.rows.isEmpty()) {
        EmptyExpensesBlock(
          groupName = state.groupName,
          message = state.statusMessage.orEmpty(),
          centered = true,
          modifier = RemoteModifier.fillMaxWidth().padding(top = (18f * scale).rdp),
        )
      } else {
        RemoteColumn(
          modifier = RemoteModifier.fillMaxWidth(),
          verticalArrangement = RemoteArrangement.spacedBy((7f * scale).rdp),
        ) {
          state.rows.take(2).forEach { row ->
            ExpensePillRow(
              row = row,
              onClick = openApp,
              rowHeightDp = 48f * scale,
              badgeSizeDp = 34f * scale,
              iconSizeDp = 17f * scale,
              titleSp = 12.5f * scale,
              subtitleSp = 10.5f * scale,
              amountSp = 12f * scale,
            )
          }
          if (state.staleBanner != null) {
            SingleLineText(
              text = state.staleBanner,
              color = WidgetColors.Amber,
              fontSizeSp = 9.5f * scale,
              fontWeight = RemoteFontWeight.Medium,
              textAlign = RemoteTextAlign.Center,
              modifier = RemoteModifier.fillMaxWidth(),
            )
          }
        }
      }
      ActionPillButton(
        label = state.fullActionLabel,
        onClick = openApp,
        heightDp = 35f * scale,
        fontSp = 11.5f * scale,
        trailingIcon = WearWidgetIcons.ArrowForward,
        iconSizeDp = 13f * scale,
        padStartDp = 15f * scale,
        padEndDp = 12f * scale,
        spacingDp = 6f * scale,
      )
    }
  }
}

@RemoteComposable
@Composable
private fun RecentExpensesLargeContent(
  state: RecentExpensesWidgetUiState,
  heightDp: Float,
  isNarrow: Boolean,
  isTileCompat: Boolean,
  openApp: RemoteAction,
) {
  val isExtraTall = heightDp >= 132f
  val isTall = heightDp >= 118f
  val eyebrow = state.groupName.ifBlank { state.headerLabel }.uppercase()
  val rowHeight =
    when {
      isTileCompat && isExtraTall -> 48f
      isTileCompat -> 44f
      isExtraTall -> 46f
      isTall -> 42f
      else -> 38f
    }

  RemoteColumn(
    modifier =
      RemoteModifier.fillMaxSize()
        .padding(
          horizontal = (if (isTileCompat) 2f else 0f).rdp,
          vertical = (if (isTileCompat) 2f else 0f).rdp,
        )
        .clickable(openApp),
    horizontalAlignment = RemoteAlignment.CenterHorizontally,
    verticalArrangement = RemoteArrangement.SpaceBetween,
  ) {
    // Tile-compat hosts already draw the app icon + "Recent expenses" header above our container,
    // so skip the internal eyebrow there and fill the space with full-width rows + bottom CTA.
    if (!isTileCompat) {
      RemoteRow(
        modifier = RemoteModifier.fillMaxWidth().padding(horizontal = 4.rdp),
        verticalAlignment = RemoteAlignment.CenterVertically,
        horizontalArrangement = RemoteArrangement.SpaceBetween,
      ) {
        SingleLineText(
          text = eyebrow,
          color = WidgetColors.Mint,
          fontSizeSp = 9.5f,
          fontWeight = RemoteFontWeight.SemiBold,
        )
        if (state.staleBanner != null) {
          RemoteBox(
            modifier =
              RemoteModifier.size(6.rdp)
                .clip(RemoteCircleShape)
                .background(WidgetColors.Amber.rc, RemoteCircleShape)
          )
        }
      }
    }

    if (state.rows.isEmpty()) {
      EmptyExpensesBlock(
        groupName = state.groupName,
        message = state.statusMessage.orEmpty(),
        centered = isTileCompat,
        modifier = RemoteModifier.fillMaxWidth().padding(horizontal = 4.rdp),
      )
      if (isTileCompat) {
        ActionPillButton(
          label = state.fullActionLabel,
          onClick = openApp,
          heightDp = 32f,
          fontSp = 11f,
          trailingIcon = WearWidgetIcons.ArrowForward,
          iconSizeDp = 13f,
          padStartDp = 14f,
          padEndDp = 12f,
          spacingDp = 6f,
        )
      } else {
        RemoteBox(modifier = RemoteModifier.size(4.rdp))
      }
    } else {
      RemoteColumn(
        modifier = RemoteModifier.fillMaxWidth(),
        verticalArrangement = RemoteArrangement.spacedBy((if (isTall) 6f else 5f).rdp),
      ) {
        state.rows.take(2).forEach { row ->
          val baseAmountSp =
            when {
              isTileCompat -> 11.2f
              isNarrow -> 10.2f
              else -> 11f
            }
          val fittedAmountSp = if (row.amountText.length >= 8) baseAmountSp - 0.7f else baseAmountSp
          ExpensePillRow(
            row = row,
            onClick = openApp,
            rowHeightDp = rowHeight,
            badgeSizeDp =
              when {
                isTileCompat -> 26f
                isNarrow -> 24f
                isExtraTall -> 30f
                isTall -> 28f
                else -> 26f
              },
            iconSizeDp =
              when {
                isTileCompat -> 14f
                isNarrow -> 12.5f
                isExtraTall -> 15f
                else -> 14f
              },
            titleSp = if (isTileCompat) 11.8f else if (isNarrow) 10.5f else 11.5f,
            subtitleSp = if (isTileCompat) 9.8f else if (isNarrow) 9f else 9.5f,
            amountSp = fittedAmountSp,
            padStartDp = if (isNarrow) 5f else 6f,
            padEndDp = if (isNarrow) 8f else 10f,
            gapDp = if (isNarrow) 5f else 6f,
          )
        }
      }
      if (isTileCompat) {
        if (state.staleBanner != null) {
          SingleLineText(
            text = state.staleBanner,
            color = WidgetColors.Amber,
            fontSizeSp = 9.5f,
            fontWeight = RemoteFontWeight.Medium,
          )
        } else {
          ActionPillButton(
            label = state.fullActionLabel,
            onClick = openApp,
            heightDp = if (isExtraTall) 32f else 28f,
            fontSp = 11f,
            trailingIcon = WearWidgetIcons.ArrowForward,
            iconSizeDp = 13f,
            padStartDp = 14f,
            padEndDp = 12f,
            spacingDp = 6f,
          )
        }
      }
    }
  }
}

@RemoteComposable
@Composable
private fun RecentExpensesSmallContent(state: RecentExpensesWidgetUiState, openApp: RemoteAction) {
  val topRow = state.rows.firstOrNull()
  if (topRow == null) {
    RemoteColumn(
      modifier = RemoteModifier.fillMaxSize().clickable(openApp),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      SingleLineText(
        text = state.headerLabel,
        color = WidgetColors.Mint,
        fontSizeSp = 9.5f,
        fontWeight = RemoteFontWeight.SemiBold,
      )
      SingleLineText(
        text = state.statusMessage ?: state.groupName,
        color = WidgetColors.TextPrimary,
        fontSizeSp = 11.5f,
        fontWeight = RemoteFontWeight.Medium,
      )
    }
    return
  }

  val accent = if (topRow.isPositiveHighlight) WidgetColors.Mint else WidgetColors.Coral
  val badgeBg =
    if (topRow.isPositiveHighlight) WidgetColors.MintContainer else WidgetColors.CoralContainer
  RemoteRow(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    verticalAlignment = RemoteAlignment.CenterVertically,
  ) {
    ExpenseIconBadge(topRow.isReimbursement, accent, badgeBg, sizeDp = 30f, iconSizeDp = 15f)
    RemoteBox(modifier = RemoteModifier.size(7.rdp))
    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      SingleLineText(
        topRow.title,
        WidgetColors.TextPrimary,
        12f,
        fontWeight = RemoteFontWeight.SemiBold,
      )
      SingleLineText(
        text = topRow.subtitle,
        color = if (state.staleBanner != null) WidgetColors.Amber else WidgetColors.TextSecondary,
        fontSizeSp = 9.5f,
      )
    }
    RemoteBox(modifier = RemoteModifier.size(4.rdp))
    SingleLineText(topRow.amountText, accent, 11.5f, fontWeight = RemoteFontWeight.SemiBold)
  }
}

// --- Shared Remote Compose Material 3 building blocks ---

@RemoteComposable
@Composable
private fun ExpensePillRow(
  row: ExpenseRowUiModel,
  onClick: RemoteAction,
  rowHeightDp: Float,
  badgeSizeDp: Float,
  iconSizeDp: Float,
  titleSp: Float,
  subtitleSp: Float,
  amountSp: Float,
  padStartDp: Float = 6f,
  padEndDp: Float = 11f,
  gapDp: Float = 7f,
) {
  val accent = if (row.isPositiveHighlight) WidgetColors.Mint else WidgetColors.Coral
  val badgeBg =
    if (row.isPositiveHighlight) WidgetColors.MintContainer else WidgetColors.CoralContainer
  RemoteButton(
    onClick = onClick,
    modifier = RemoteModifier.fillMaxWidth().height(rowHeightDp.rdp),
    shape = RemoteRoundedCornerShape(50),
    colors =
      RemoteButtonDefaults.filledTonalButtonColors(
        containerColor = WidgetColors.RowSurface.rc,
        contentColor = WidgetColors.TextPrimary.rc,
      ),
    border = RemoteBorderStroke(0.75f.rdp, WidgetColors.RowBorder.rc),
    contentPadding =
      RemotePaddingValues(start = padStartDp.rdp, top = 0.rdp, end = padEndDp.rdp, bottom = 0.rdp),
  ) {
    ExpenseIconBadge(row.isReimbursement, accent, badgeBg, badgeSizeDp, iconSizeDp)
    RemoteBox(modifier = RemoteModifier.size(gapDp.rdp))
    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      SingleLineText(
        row.title,
        WidgetColors.TextPrimary,
        titleSp,
        fontWeight = RemoteFontWeight.SemiBold,
      )
      SingleLineText(row.subtitle, WidgetColors.TextSecondary, subtitleSp)
    }
    RemoteBox(modifier = RemoteModifier.size(4.rdp))
    SingleLineText(row.amountText, accent, amountSp, fontWeight = RemoteFontWeight.SemiBold)
  }
}

@RemoteComposable
@Composable
private fun ActionPillButton(
  label: String,
  onClick: RemoteAction,
  heightDp: Float,
  fontSp: Float,
  leadingIcon: RemoteImageVector? = null,
  trailingIcon: RemoteImageVector? = null,
  iconSizeDp: Float = 14f,
  padStartDp: Float = 14f,
  padEndDp: Float = 16f,
  spacingDp: Float = 7f,
) {
  RemoteButton(
    onClick = onClick,
    modifier = RemoteModifier.height(heightDp.rdp),
    shape = RemoteRoundedCornerShape(50),
    colors =
      RemoteButtonDefaults.filledTonalButtonColors(
        containerColor = WidgetColors.Surface.rc,
        contentColor = WidgetColors.TextPrimary.rc,
      ),
    border = RemoteBorderStroke(0.75f.rdp, WidgetColors.Border.rc),
    contentPadding =
      RemotePaddingValues(start = padStartDp.rdp, top = 0.rdp, end = padEndDp.rdp, bottom = 0.rdp),
  ) {
    if (leadingIcon != null) {
      RemoteIcon(
        imageVector = leadingIcon,
        contentDescription = null,
        tint = WidgetColors.TextPrimary.rc,
        modifier = RemoteModifier.size(iconSizeDp.rdp),
      )
      RemoteBox(modifier = RemoteModifier.size(spacingDp.rdp))
    }
    SingleLineText(label, WidgetColors.TextPrimary, fontSp, fontWeight = RemoteFontWeight.SemiBold)
    if (trailingIcon != null) {
      RemoteBox(modifier = RemoteModifier.size(spacingDp.rdp))
      RemoteIcon(
        imageVector = trailingIcon,
        contentDescription = null,
        tint = WidgetColors.TextPrimary.rc,
        modifier = RemoteModifier.size(iconSizeDp.rdp),
      )
    }
  }
}

@RemoteComposable
@Composable
private fun InitialsBadge(
  initials: String,
  accent: Color,
  container: Color,
  sizeDp: Float,
  fontSp: Float,
) {
  RemoteBox(
    modifier =
      RemoteModifier.size(sizeDp.rdp)
        .clip(RemoteCircleShape)
        .background(container.rc, RemoteCircleShape)
        .border(0.75f.rdp, accent.rc, RemoteCircleShape),
    contentAlignment = RemoteAlignment.Center,
  ) {
    SingleLineText(initials, accent, fontSp, fontWeight = RemoteFontWeight.Bold)
  }
}

@RemoteComposable
@Composable
private fun ExpenseIconBadge(
  isReimbursement: Boolean,
  accent: Color,
  container: Color,
  sizeDp: Float,
  iconSizeDp: Float,
) {
  RemoteBox(
    modifier =
      RemoteModifier.size(sizeDp.rdp)
        .clip(RemoteCircleShape)
        .background(container.rc, RemoteCircleShape),
    contentAlignment = RemoteAlignment.Center,
  ) {
    RemoteIcon(
      imageVector = if (isReimbursement) WearWidgetIcons.Swap else WearWidgetIcons.Receipt,
      contentDescription = null,
      tint = accent.rc,
      modifier = RemoteModifier.size(iconSizeDp.rdp),
    )
  }
}

@RemoteComposable
@Composable
private fun EmptyExpensesBlock(
  groupName: String,
  message: String,
  centered: Boolean,
  modifier: RemoteModifier = RemoteModifier,
) {
  val align = if (centered) RemoteAlignment.CenterHorizontally else RemoteAlignment.Start
  val textAlign = if (centered) RemoteTextAlign.Center else RemoteTextAlign.Start
  RemoteColumn(
    modifier = modifier,
    horizontalAlignment = align,
    verticalArrangement = RemoteArrangement.spacedBy(3.rdp),
  ) {
    SingleLineText(
      groupName,
      WidgetColors.TextPrimary,
      13f,
      fontWeight = RemoteFontWeight.SemiBold,
      textAlign = textAlign,
    )
    RemoteText(
      text = message.rs,
      color = WidgetColors.TextSecondary.rc,
      fontSize = 11.rsp,
      textAlign = textAlign,
      overflow = RemoteTextOverflow.Ellipsis,
      maxLines = 2,
    )
  }
}

@RemoteComposable
@Composable
private fun SingleLineText(
  text: String,
  color: Color,
  fontSizeSp: Float,
  modifier: RemoteModifier = RemoteModifier,
  fontWeight: RemoteFontWeight = RemoteFontWeight.Normal,
  textAlign: RemoteTextAlign? = null,
) {
  RemoteText(
    text = text.rs,
    color = color.rc,
    fontSize = fontSizeSp.rsp,
    fontWeight = fontWeight,
    textAlign = textAlign,
    overflow = RemoteTextOverflow.Ellipsis,
    maxLines = 1,
    modifier = modifier,
  )
}

/**
 * Draws curved header text along the top watch bezel. Remote Material 3 only ships
 * [androidx.wear.compose.remote.material3.RemoteTimeText] and not a general curved text composable,
 * and `DrawTextOnCircle.updateVariables()` does not resolve variable IDs on the player, so constant
 * pixel floats derived from [widthDp]/[heightDp]/[density] are used here.
 */
@RemoteComposable
@Composable
private fun CurvedHeaderCanvas(
  text: String,
  widthDp: Float,
  heightDp: Float,
  density: Float,
  insetDp: Float,
  textSp: Float,
  textWeight: Int,
  textColor: Color,
  startAngle: Float,
  leadingBadgeInitials: String? = null,
  leadingBadgeAccent: Color = WidgetColors.Mint,
  leadingBadgeContainer: Color = WidgetColors.MintContainer,
) {
  val scale = min(widthDp, heightDp) / 227f
  val centerXPx = (widthDp * density) / 2f
  val centerYPx = (heightDp * density) / 2f
  val headerRadiusPx = (min(widthDp, heightDp) * density) / 2f - (insetDp * density)

  RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
    if (leadingBadgeInitials != null) {
      val badgeDiameterPx = 14f * scale * density
      val badgeAngle = 253.5
      val rad = badgeAngle * PI / 180.0
      val badgeR = headerRadiusPx + 2f * scale * density
      val bx = centerXPx + badgeR * cos(rad).toFloat()
      val by = centerYPx + badgeR * sin(rad).toFloat()
      drawCircle(
        paint = RemotePaint { color = leadingBadgeAccent.rc },
        radius = (badgeDiameterPx / 2f + 0.75f * scale * density).rf,
        center = RemoteOffset(bx.rf, by.rf),
      )
      drawCircle(
        paint = RemotePaint { color = leadingBadgeContainer.rc },
        radius = (badgeDiameterPx / 2f).rf,
        center = RemoteOffset(bx.rf, by.rf),
      )
      drawTextOnCircle(
        text = leadingBadgeInitials.rs,
        center = RemoteOffset(centerXPx.rf, centerYPx.rf),
        radius = (headerRadiusPx - 1.1f * scale * density).rf,
        startAngle = badgeAngle.toFloat().rf,
        warpRadiusOffset = 0f.rf,
        paint =
          RemotePaint {
            textSize = (6.6f * scale * density).rf
            style = RemotePaintingStyle.Fill
            color = leadingBadgeAccent.rc
            typeface = RemoteTypeface.Named("sans-serif", weight = 700)
          },
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )
    }
    drawTextOnCircle(
      text = text.rs,
      center = RemoteOffset(centerXPx.rf, centerYPx.rf),
      radius =
        (headerRadiusPx - if (leadingBadgeInitials != null) 1.5f * scale * density else 0f).rf,
      startAngle = startAngle.rf,
      warpRadiusOffset = 0f.rf,
      paint =
        RemotePaint {
          textSize = (textSp * density).rf
          style = RemotePaintingStyle.Fill
          color = textColor.rc
          typeface = RemoteTypeface.Named("sans-serif", weight = textWeight)
        },
      alignment = RemoteDrawScope.CircularAlignment.Center,
      placement = RemoteDrawScope.CircularPlacement.Outside,
    )
  }
}

// --- Previews ---

internal val PreviewSampleSnapshot =
  WearSnapshot(
    instance = "https://spliit.app",
    groupId = "preview-group",
    groupName = "Weekend trip",
    currencyCode = "USD",
    currencySymbol = "$",
    participantId = "p1",
    participantName = "Sarah K.",
    participantBalance = 4250L,
    recentExpenses =
      listOf(
        RecentExpense(
          id = "e1",
          title = "Blue Bottle",
          amount = 1200L,
          expenseDate = "2026-12-24",
          createdAt = "2026-12-24T10:00:00Z",
          payer = "Sarah K.",
          isReimbursement = false,
        ),
        RecentExpense(
          id = "e2",
          title = "Group Dinner",
          amount = 2840L,
          expenseDate = "2026-12-23",
          createdAt = "2026-12-23T20:00:00Z",
          payer = "Leo",
          isReimbursement = false,
        ),
      ),
    updatedAt = 1L,
    isFresh = true,
  )

@SuppressLint("RestrictedApi")
private val Preview45mmRoundParams =
  WearWidgetParams(
    instanceId = WidgetInstanceId(namespace = "preview", id = 101),
    containerType = ContainerInfo.CONTAINER_TYPE_LARGE,
    widthDp = 227f,
    heightDp = 227f,
    horizontalPaddingDp = 0f,
    verticalPaddingDp = 0f,
    cornerRadiusDp = 113.5f,
  )

@SuppressLint("RestrictedApi")
private val PreviewTileCompatParams =
  WearWidgetParams(
    instanceId = WidgetInstanceId(namespace = "preview", id = 103),
    containerType = ContainerInfo.CONTAINER_TYPE_TILE_COMPAT,
    widthDp = 180f,
    heightDp = 136f,
    horizontalPaddingDp = 12f,
    verticalPaddingDp = 12f,
    cornerRadiusDp = 28f,
  )

@Composable
private fun RecentExpensesPreview(params: WearWidgetParams) {
  val context = LocalContext.current
  val doc =
    remember(context, params) {
      buildRecentExpensesDocument(context, params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = doc, params = params)
}

@Composable
private fun BalancePreview(params: WearWidgetParams) {
  val context = LocalContext.current
  val doc =
    remember(context, params) { buildBalanceDocument(context, params, PreviewSampleSnapshot) }
  WearWidgetPreview(document = doc, params = params)
}

@Preview(name = "Recent expenses • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) = RecentExpensesPreview(params)

@Preview(name = "Recent expenses • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) = RecentExpensesPreview(params)

@Preview(name = "Recent expenses • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesPickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) = RecentExpensesPreview(params)

@Preview(
  name = "Recent expenses • 45mm full",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun RecentExpensesFullRoundPreview() = RecentExpensesPreview(Preview45mmRoundParams)

@Preview(name = "Balance • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) = BalancePreview(params)

@Preview(name = "Balance • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) = BalancePreview(params)

@Preview(name = "Balance • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalancePickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) = BalancePreview(params)

@Preview(
  name = "Balance • 45mm full",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun BalanceFullRoundPreview() = BalancePreview(Preview45mmRoundParams)

internal val PreviewRealWatchSnapshot =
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
      ),
    updatedAt = 1L,
    isFresh = true,
  )

@Preview(
  name = "Balance • tile compat",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun BalanceTileCompatPreview() {
  val context = LocalContext.current
  val doc =
    remember(context) {
      buildBalanceDocument(context, PreviewTileCompatParams, PreviewRealWatchSnapshot)
    }
  WearWidgetPreview(document = doc, params = PreviewTileCompatParams)
}

@Preview(
  name = "Recent expenses • tile compat",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun RecentExpensesTileCompatPreview() {
  val context = LocalContext.current
  val doc =
    remember(context) {
      buildRecentExpensesDocument(context, PreviewTileCompatParams, PreviewRealWatchSnapshot)
    }
  WearWidgetPreview(document = doc, params = PreviewTileCompatParams)
}
