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
import androidx.compose.remote.creation.compose.capture.path
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteDrawScope
import androidx.compose.remote.creation.compose.layout.RemoteOffset
import androidx.compose.remote.creation.compose.layout.RemoteRow
import androidx.compose.remote.creation.compose.layout.RemoteSize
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
import androidx.compose.remote.creation.compose.shaders.RemoteBrush
import androidx.compose.remote.creation.compose.shaders.solidColor
import androidx.compose.remote.creation.compose.shapes.RemoteCircleShape
import androidx.compose.remote.creation.compose.shapes.RemoteRoundedCornerShape
import androidx.compose.remote.creation.compose.state.RemoteColor
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemotePaintingStyle
import androidx.compose.remote.creation.compose.state.RemoteStrokeCap
import androidx.compose.remote.creation.compose.state.RemoteStrokeJoin
import androidx.compose.remote.creation.compose.state.min
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.compose.state.rsp
import androidx.compose.remote.creation.compose.text.RemoteFontWeight
import androidx.compose.remote.creation.compose.text.RemoteTextAlign
import androidx.compose.remote.creation.compose.text.RemoteTextOverflow
import androidx.compose.remote.creation.compose.text.RemoteTextStyle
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
import androidx.wear.compose.remote.material3.RemoteIcon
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

private val WidgetOledBlack = Color(0xFF000000)
private val WidgetCardBackground = Color(0xFF14181B)
private val WidgetSurface = Color(0xFF262B30)
private val WidgetRowSurface = Color(0xFF21262A)
private val WidgetBorder = Color(0xFF394047)
private val WidgetRowBorder = Color(0xFF32383E)
private val WidgetBadgeCircle = Color(0xFF32373D)
private val WidgetMint = Color(0xFF84E8B2)
private val WidgetMintBright = Color(0xFF8CEEB8)
private val WidgetMintContainer = Color(0xFF1E352A)
private val WidgetCoral = Color(0xFFE97254)
private val WidgetCoralContainer = Color(0xFF3B221C)
private val WidgetAmber = Color(0xFFFFD180)
private val WidgetTrack = Color(0xFF24292C)
private val WidgetTextPrimary = Color(0xFFF3F5F7)
private val WidgetTextSecondary = Color(0xFFB4BCC2)
private val WidgetHeaderText = Color(0xFFD5DCE1)
private val WidgetPlusSurface = Color(0xFF2B2F34)

internal enum class WidgetLayoutMode {
  SMALL,
  LARGE,
  FULL_ROUND,
}

internal enum class BalanceTone {
  POSITIVE,
  NEGATIVE,
  SETTLED,
  NEUTRAL,
}

internal data class BalanceWidgetUiState(
  val headerLabel: String,
  val initials: String,
  val groupName: String,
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
  val actionLabel: String,
  val fullActionLabel: String,
)

internal fun resolveWidgetLayoutMode(params: WearWidgetParams): WidgetLayoutMode =
  when {
    params.widthDp >= 180f && params.heightDp >= 180f -> WidgetLayoutMode.FULL_ROUND
    params.containerType == ContainerInfo.CONTAINER_TYPE_LARGE -> WidgetLayoutMode.LARGE
    else -> WidgetLayoutMode.SMALL
  }

internal fun participantInitials(name: String): String {
  val parts = name.trim().split(Regex("\\s+")).filter(String::isNotBlank)
  if (parts.isEmpty()) return "$"
  if (parts.size == 1) return parts[0].take(2).uppercase()
  return (parts.first().take(1) + parts.last().take(1)).uppercase()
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
      !state.isFresh -> context.getString(R.string.saved_data_out_of_date)
      balance == null -> context.getString(R.string.choose_group_person)
      balance > 0L -> context.getString(R.string.balance_is_owed, state.participantName)
      balance < 0L -> context.getString(R.string.balance_owes, state.participantName)
      else -> context.getString(R.string.balance_settled, state.participantName)
    }
  val headerLabel =
    state.participantName.trim().ifBlank { context.getString(R.string.widget_balance) }.uppercase()
  return BalanceWidgetUiState(
    headerLabel = headerLabel,
    initials = participantInitials(state.participantName),
    groupName = state.groupName.ifBlank { context.getString(R.string.choose_group) },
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
    } else {
      null
    }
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
    actionLabel = context.getString(R.string.widget_view_all),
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
  ): WearWidgetData {
    val snapshot = WearRepository(context).snapshot()
    return buildRecentExpensesDocument(context, params, snapshot)
  }
}

class ParticipantBalanceWidget : GlanceWearWidget() {
  override suspend fun provideWidgetData(
    context: Context,
    params: WearWidgetParams,
  ): WearWidgetData {
    val snapshot = WearRepository(context).snapshot()
    return buildBalanceDocument(context, params, snapshot)
  }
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
  val layoutMode = resolveWidgetLayoutMode(params)
  val density = context.resources.displayMetrics.density
  val isFullRound = layoutMode == WidgetLayoutMode.FULL_ROUND
  val backgroundColor = if (isFullRound) WidgetOledBlack else WidgetCardBackground
  return WearWidgetDocument(
    edgeToEdge = isFullRound,
    background = { RemoteBox(RemoteModifier.fillMaxSize().background(backgroundColor.rc)) },
  ) {
    val openApp = rememberOpenWearAppAction(requestCode = 1)
    when (layoutMode) {
      WidgetLayoutMode.FULL_ROUND ->
        BalanceFullRoundContent(
          state = uiState,
          widthDp = params.widthDp,
          heightDp = params.heightDp,
          density = density,
          openApp = openApp,
        )
      WidgetLayoutMode.LARGE -> BalanceLargeContent(state = uiState, openApp = openApp)
      WidgetLayoutMode.SMALL -> BalanceSmallContent(state = uiState, openApp = openApp)
    }
  }
}

internal fun buildRecentExpensesDocument(
  context: Context,
  params: WearWidgetParams,
  snapshot: WearSnapshot,
): WearWidgetDocument {
  val uiState = toRecentExpensesWidgetUiState(context, snapshot)
  val layoutMode = resolveWidgetLayoutMode(params)
  val density = context.resources.displayMetrics.density
  val isFullRound = layoutMode == WidgetLayoutMode.FULL_ROUND
  val backgroundColor = if (isFullRound) WidgetOledBlack else WidgetCardBackground
  return WearWidgetDocument(
    edgeToEdge = isFullRound,
    background = { RemoteBox(RemoteModifier.fillMaxSize().background(backgroundColor.rc)) },
  ) {
    val openApp = rememberOpenWearAppAction(requestCode = 2)
    when (layoutMode) {
      WidgetLayoutMode.FULL_ROUND ->
        RecentExpensesFullRoundContent(
          state = uiState,
          widthDp = params.widthDp,
          heightDp = params.heightDp,
          density = density,
          openApp = openApp,
        )
      WidgetLayoutMode.LARGE ->
        RecentExpensesLargeContent(
          state = uiState,
          isTallCard = params.heightDp >= 120f,
          isNarrowCard = params.widthDp <= 155f,
          openApp = openApp,
        )
      WidgetLayoutMode.SMALL -> RecentExpensesSmallContent(state = uiState, openApp = openApp)
    }
  }
}

@RemoteComposable
@Composable
private fun rememberOpenWearAppAction(requestCode: Int): RemoteAction =
  rememberPendingIntentAction { ctx ->
    val intent = Intent(ctx, WearHomeActivity::class.java)
    PendingIntent.getActivity(
      ctx,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

private fun BalanceTone.accentColor(): Color =
  when (this) {
    BalanceTone.POSITIVE -> WidgetMintBright
    BalanceTone.NEGATIVE -> WidgetCoral
    BalanceTone.SETTLED -> WidgetMint
    BalanceTone.NEUTRAL -> WidgetTextPrimary
  }

private fun BalanceTone.arcColor(): Color =
  when (this) {
    BalanceTone.POSITIVE -> WidgetMint
    BalanceTone.NEGATIVE -> WidgetCoral
    BalanceTone.SETTLED -> WidgetMint
    BalanceTone.NEUTRAL -> WidgetBorder
  }

private fun BalanceTone.badgeContainerColor(): Color =
  when (this) {
    BalanceTone.POSITIVE -> WidgetMintContainer
    BalanceTone.NEGATIVE -> WidgetCoralContainer
    BalanceTone.SETTLED -> WidgetMintContainer
    BalanceTone.NEUTRAL -> WidgetBadgeCircle
  }

@RemoteComposable
@Composable
private fun BalanceFullRoundContent(
  state: BalanceWidgetUiState,
  widthDp: Float,
  heightDp: Float,
  density: Float,
  openApp: RemoteAction,
) {
  val handshakeIcon = remember { createHandshakeVector() }
  val addIcon = remember { createPlusVector() }
  val accentColor = state.tone.accentColor()
  val arcColor = state.tone.arcColor()
  val badgeBgColor = state.tone.badgeContainerColor()

  val diameterDp = min(widthDp, heightDp)
  val scale = diameterDp / 227f
  val centerXPx = (widthDp * density) / 2f
  val centerYPx = (heightDp * density) / 2f
  val radiusPx = (diameterDp * density) / 2f
  val headerRadiusPx = radiusPx - (19.5f * scale * density)
  val amountFontSp =
    when {
      !state.hasLiveAmount -> 16f * scale
      state.amountText.length >= 10 -> 24f * scale
      state.amountText.length >= 8 -> 29f * scale
      else -> 35f * scale
    }

  RemoteBox(modifier = RemoteModifier.fillMaxSize().clickable(openApp)) {
    // Outer symmetrical progress arcs and curved participant header with initials badge.
    // DrawTextOnCircle does not resolve variable IDs on the player, so use constant pixel floats.
    RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
      val diameter = min(width, height)
      val cx = width / 2f.rf
      val cy = height / 2f.rf

      val strokePx = (5.5f * scale).rdp.toPx()
      val arcInsetPx = (11f * scale).rdp.toPx()
      val arcRadius = (diameter / 2f.rf) - arcInsetPx - (strokePx / 2f.rf)
      val arcDimen = arcRadius * 2f.rf
      val arcTopLeft = RemoteOffset(cx - arcRadius, cy - arcRadius)
      val arcSize = RemoteSize(arcDimen, arcDimen)

      val trackPaint = RemotePaint {
        color = WidgetTrack.rc
        style = RemotePaintingStyle.Stroke
        strokeWidth = strokePx
        strokeCap = RemoteStrokeCap.Round
      }
      val activePaint = RemotePaint {
        color = arcColor.rc
        style = RemotePaintingStyle.Stroke
        strokeWidth = strokePx
        strokeCap = RemoteStrokeCap.Round
      }

      val rightProgressSweep =
        when (state.tone) {
          BalanceTone.POSITIVE -> 58f
          BalanceTone.NEGATIVE -> 58f
          BalanceTone.SETTLED -> 82f
          BalanceTone.NEUTRAL -> 0f
        }

      drawArc(
        paint = if (state.hasLiveAmount) activePaint else trackPaint,
        startAngle = 152f.rf,
        sweepAngle = 82f.rf,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
      )
      drawArc(
        paint = trackPaint,
        startAngle = 306f.rf,
        sweepAngle = 82f.rf,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
      )
      if (rightProgressSweep > 0f) {
        drawArc(
          paint = activePaint,
          startAngle = 306f.rf,
          sweepAngle = rightProgressSweep.rf,
          useCenter = false,
          topLeft = arcTopLeft,
          size = arcSize,
        )
      }

      val headerText = state.headerLabel.take(14)
      val badgeDiameterPx = 14f * scale * density
      val badgeAngleRad = (253.5 * PI / 180.0)
      val badgeCx =
        centerXPx + (headerRadiusPx + 2f * scale * density) * cos(badgeAngleRad).toFloat()
      val badgeCy =
        centerYPx + (headerRadiusPx + 2f * scale * density) * sin(badgeAngleRad).toFloat()

      drawCircle(
        paint =
          RemotePaint {
            color = accentColor.rc
            style = RemotePaintingStyle.Fill
          },
        radius = (badgeDiameterPx / 2f + 0.75f * scale * density).rf,
        center = RemoteOffset(badgeCx.rf, badgeCy.rf),
      )
      drawCircle(
        paint =
          RemotePaint {
            color = badgeBgColor.rc
            style = RemotePaintingStyle.Fill
          },
        radius = (badgeDiameterPx / 2f).rf,
        center = RemoteOffset(badgeCx.rf, badgeCy.rf),
      )

      val initialsPaint = RemotePaint {
        textSize = (6.6f * scale * density).rf
        style = RemotePaintingStyle.Fill
        color = accentColor.rc
        typeface = RemoteTypeface.Named("sans-serif", weight = 700)
      }
      drawTextOnCircle(
        text = state.initials.rs,
        center = RemoteOffset(centerXPx.rf, centerYPx.rf),
        radius = (headerRadiusPx - 1.1f * scale * density).rf,
        startAngle = 253.5f.rf,
        warpRadiusOffset = 0f.rf,
        paint = initialsPaint,
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )

      val labelPaint = RemotePaint {
        textSize = (10f * scale * density).rf
        style = RemotePaintingStyle.Fill
        color = WidgetTextPrimary.rc
        typeface = RemoteTypeface.Named("sans-serif", weight = 600)
      }
      drawTextOnCircle(
        text = headerText.rs,
        center = RemoteOffset(centerXPx.rf, centerYPx.rf),
        radius = (headerRadiusPx - 1.5f * scale * density).rf,
        startAngle = 275f.rf,
        warpRadiusOffset = 0f.rf,
        paint = labelPaint,
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )
    }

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
      RemoteColumn(horizontalAlignment = RemoteAlignment.CenterHorizontally) {
        RemoteText(
          text = state.amountText.rs,
          color = accentColor.rc,
          fontSize = amountFontSp.rsp,
          fontWeight = RemoteFontWeight.Bold,
          textAlign = RemoteTextAlign.Center,
          overflow = RemoteTextOverflow.Ellipsis,
          maxLines = if (state.hasLiveAmount) 1 else 2,
          style =
            if (state.hasLiveAmount) RemoteTextStyle(letterSpacing = (-0.6f).rsp)
            else RemoteTextStyle.Default,
        )
        RemoteText(
          text = state.detailText.rs,
          color = (if (state.isStale) WidgetAmber else WidgetTextSecondary).rc,
          fontSize = (12f * scale).rsp,
          fontWeight = RemoteFontWeight.Normal,
          textAlign = RemoteTextAlign.Center,
          overflow = RemoteTextOverflow.Ellipsis,
          maxLines = 1,
          modifier = RemoteModifier.padding(top = (2f * scale).rdp),
        )
      }

      RemoteColumn(
        horizontalAlignment = RemoteAlignment.CenterHorizontally,
        verticalArrangement = RemoteArrangement.spacedBy((9f * scale).rdp),
      ) {
        RemoteRow(
          modifier =
            RemoteModifier.height((36f * scale).rdp)
              .clip(RemoteRoundedCornerShape(50))
              .background(WidgetSurface.rc, RemoteRoundedCornerShape(50))
              .border(0.75f.rdp, WidgetBorder.rc, RemoteRoundedCornerShape(50))
              .clickable(openApp)
              .padding(start = (14f * scale).rdp, end = (16f * scale).rdp),
          verticalAlignment = RemoteAlignment.CenterVertically,
          horizontalArrangement = RemoteArrangement.spacedBy((7f * scale).rdp),
        ) {
          RemoteIcon(
            imageVector = handshakeIcon,
            contentDescription = null,
            tint = WidgetTextPrimary.rc,
            modifier = RemoteModifier.size((16f * scale).rdp),
          )
          RemoteText(
            text = state.actionLabel.rs,
            color = WidgetTextPrimary.rc,
            fontSize = (12.5f * scale).rsp,
            fontWeight = RemoteFontWeight.SemiBold,
            overflow = RemoteTextOverflow.Ellipsis,
            maxLines = 1,
          )
        }

        RemoteBox(
          modifier =
            RemoteModifier.size((22f * scale).rdp)
              .clip(RemoteCircleShape)
              .background(WidgetPlusSurface.rc, RemoteCircleShape)
              .border(0.5f.rdp, WidgetBorder.rc, RemoteCircleShape)
              .clickable(openApp),
          contentAlignment = RemoteAlignment.Center,
        ) {
          RemoteIcon(
            imageVector = addIcon,
            contentDescription = state.actionLabel.rs,
            tint = WidgetTextSecondary.rc,
            modifier = RemoteModifier.size((12f * scale).rdp),
          )
        }
      }
    }
  }
}

@RemoteComposable
@Composable
private fun BalanceLargeContent(state: BalanceWidgetUiState, openApp: RemoteAction) {
  val handshakeIcon = remember { createHandshakeVector() }
  val accentColor = state.tone.accentColor()
  val badgeBgColor = state.tone.badgeContainerColor()
  val amountFontSp =
    when {
      !state.hasLiveAmount -> 14f
      state.amountText.length >= 10 -> 21f
      state.amountText.length >= 8 -> 25f
      else -> 29f
    }

  RemoteColumn(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    horizontalAlignment = RemoteAlignment.CenterHorizontally,
    verticalArrangement = RemoteArrangement.SpaceBetween,
  ) {
    // Top participant eyebrow with circular initials badge
    RemoteRow(
      verticalAlignment = RemoteAlignment.CenterVertically,
      horizontalArrangement = RemoteArrangement.spacedBy(5.rdp),
    ) {
      RemoteBox(
        modifier =
          RemoteModifier.size(18.rdp)
            .clip(RemoteCircleShape)
            .background(badgeBgColor.rc, RemoteCircleShape)
            .border(0.75f.rdp, accentColor.rc, RemoteCircleShape),
        contentAlignment = RemoteAlignment.Center,
      ) {
        RemoteText(
          text = state.initials.rs,
          color = accentColor.rc,
          fontSize = 8.rsp,
          fontWeight = RemoteFontWeight.Bold,
          maxLines = 1,
        )
      }
      RemoteText(
        text = state.headerLabel.rs,
        color = WidgetHeaderText.rc,
        fontSize = 10.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }

    // Center hero balance + detail caption
    RemoteColumn(horizontalAlignment = RemoteAlignment.CenterHorizontally) {
      RemoteText(
        text = state.amountText.rs,
        color = accentColor.rc,
        fontSize = amountFontSp.rsp,
        fontWeight = RemoteFontWeight.Bold,
        textAlign = RemoteTextAlign.Center,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
        style =
          if (state.hasLiveAmount) RemoteTextStyle(letterSpacing = (-0.5f).rsp)
          else RemoteTextStyle.Default,
      )
      RemoteText(
        text = state.detailText.rs,
        color = (if (state.isStale) WidgetAmber else WidgetTextSecondary).rc,
        fontSize = 10.5f.rsp,
        fontWeight = RemoteFontWeight.Normal,
        textAlign = RemoteTextAlign.Center,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }

    // Compact action pill
    RemoteRow(
      modifier =
        RemoteModifier.height(26.rdp)
          .clip(RemoteRoundedCornerShape(50))
          .background(WidgetSurface.rc, RemoteRoundedCornerShape(50))
          .border(0.75f.rdp, WidgetBorder.rc, RemoteRoundedCornerShape(50))
          .clickable(openApp)
          .padding(start = 10.rdp, end = 12.rdp),
      verticalAlignment = RemoteAlignment.CenterVertically,
      horizontalArrangement = RemoteArrangement.spacedBy(5.rdp),
    ) {
      RemoteIcon(
        imageVector = handshakeIcon,
        contentDescription = null,
        tint = WidgetTextPrimary.rc,
        modifier = RemoteModifier.size(12.rdp),
      )
      RemoteText(
        text = state.actionLabel.rs,
        color = WidgetTextPrimary.rc,
        fontSize = 10.5f.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
  }
}

@RemoteComposable
@Composable
private fun BalanceSmallContent(state: BalanceWidgetUiState, openApp: RemoteAction) {
  val accentColor = state.tone.accentColor()
  val badgeBgColor = state.tone.badgeContainerColor()

  RemoteRow(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    verticalAlignment = RemoteAlignment.CenterVertically,
  ) {
    RemoteBox(
      modifier =
        RemoteModifier.size(32.rdp)
          .clip(RemoteCircleShape)
          .background(badgeBgColor.rc, RemoteCircleShape)
          .border(1.rdp, accentColor.rc, RemoteCircleShape),
      contentAlignment = RemoteAlignment.Center,
    ) {
      RemoteText(
        text = state.initials.rs,
        color = accentColor.rc,
        fontSize = 11.rsp,
        fontWeight = RemoteFontWeight.Bold,
        maxLines = 1,
      )
    }

    RemoteBox(modifier = RemoteModifier.size(8.rdp))

    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      RemoteText(
        text = state.amountText.rs,
        color = accentColor.rc,
        fontSize = (if (state.hasLiveAmount) 17.5f else 12f).rsp,
        fontWeight = RemoteFontWeight.Bold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
      RemoteText(
        text = state.detailText.rs,
        color = (if (state.isStale) WidgetAmber else WidgetTextSecondary).rc,
        fontSize = 10.rsp,
        fontWeight = RemoteFontWeight.Normal,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
  }
}

@RemoteComposable
@Composable
private fun RecentExpensesFullRoundContent(
  state: RecentExpensesWidgetUiState,
  widthDp: Float,
  heightDp: Float,
  density: Float,
  openApp: RemoteAction,
) {
  val receiptIcon = remember { createReceiptVector() }
  val swapIcon = remember { createSwapVector() }
  val arrowIcon = remember { createArrowForwardVector() }

  val diameterDp = min(widthDp, heightDp)
  val scale = diameterDp / 227f
  val centerXPx = (widthDp * density) / 2f
  val centerYPx = (heightDp * density) / 2f
  val radiusPx = (diameterDp * density) / 2f
  val headerRadiusPx = radiusPx - (22f * scale * density)

  RemoteBox(modifier = RemoteModifier.fillMaxSize().clickable(openApp)) {
    // Curved header along top bezel (constant pixel floats for DrawTextOnCircle).
    RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
      val headerPaint = RemotePaint {
        textSize = (10.5f * scale * density).rf
        style = RemotePaintingStyle.Fill
        color = WidgetHeaderText.rc
        typeface = RemoteTypeface.Named("sans-serif", weight = 500)
      }
      drawTextOnCircle(
        text = state.headerLabel.rs,
        center = RemoteOffset(centerXPx.rf, centerYPx.rf),
        radius = headerRadiusPx.rf,
        startAngle = 270f.rf,
        warpRadiusOffset = 0f.rf,
        paint = headerPaint,
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )
    }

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
        RemoteColumn(
          modifier = RemoteModifier.fillMaxWidth().padding(top = (18f * scale).rdp),
          horizontalAlignment = RemoteAlignment.CenterHorizontally,
          verticalArrangement = RemoteArrangement.spacedBy(4.rdp),
        ) {
          RemoteText(
            text = state.groupName.rs,
            color = WidgetTextPrimary.rc,
            fontSize = (14f * scale).rsp,
            fontWeight = RemoteFontWeight.SemiBold,
            textAlign = RemoteTextAlign.Center,
            overflow = RemoteTextOverflow.Ellipsis,
            maxLines = 1,
          )
          RemoteText(
            text = (state.statusMessage ?: "").rs,
            color = WidgetTextSecondary.rc,
            fontSize = (11.5f * scale).rsp,
            fontWeight = RemoteFontWeight.Normal,
            textAlign = RemoteTextAlign.Center,
            overflow = RemoteTextOverflow.Ellipsis,
            maxLines = 2,
          )
        }
      } else {
        RemoteColumn(
          modifier = RemoteModifier.fillMaxWidth(),
          verticalArrangement = RemoteArrangement.spacedBy((7f * scale).rdp),
        ) {
          state.rows.take(2).forEach { row ->
            ExpensePillRow(
              row = row,
              iconVector = if (row.isReimbursement) swapIcon else receiptIcon,
              rowHeightDp = 48f * scale,
              badgeSizeDp = 34f * scale,
              iconSizeDp = 17f * scale,
              titleSp = 12.5f * scale,
              subtitleSp = 10.5f * scale,
              amountSp = 12f * scale,
              onClick = openApp,
            )
          }
          if (state.staleBanner != null) {
            RemoteText(
              text = state.staleBanner.rs,
              color = WidgetAmber.rc,
              fontSize = (9.5f * scale).rsp,
              fontWeight = RemoteFontWeight.Medium,
              textAlign = RemoteTextAlign.Center,
              overflow = RemoteTextOverflow.Ellipsis,
              maxLines = 1,
              modifier = RemoteModifier.fillMaxWidth(),
            )
          }
        }
      }

      RemoteRow(
        modifier =
          RemoteModifier.height((35f * scale).rdp)
            .clip(RemoteRoundedCornerShape(50))
            .background(WidgetSurface.rc, RemoteRoundedCornerShape(50))
            .border(0.75f.rdp, WidgetBorder.rc, RemoteRoundedCornerShape(50))
            .clickable(openApp)
            .padding(start = (15f * scale).rdp, end = (12f * scale).rdp),
        verticalAlignment = RemoteAlignment.CenterVertically,
        horizontalArrangement = RemoteArrangement.spacedBy((6f * scale).rdp),
      ) {
        RemoteText(
          text = state.fullActionLabel.rs,
          color = WidgetTextPrimary.rc,
          fontSize = (11.5f * scale).rsp,
          fontWeight = RemoteFontWeight.Medium,
          overflow = RemoteTextOverflow.Ellipsis,
          maxLines = 1,
        )
        RemoteIcon(
          imageVector = arrowIcon,
          contentDescription = null,
          tint = WidgetTextPrimary.rc,
          modifier = RemoteModifier.size((13f * scale).rdp),
        )
      }
    }
  }
}

@RemoteComposable
@Composable
private fun RecentExpensesLargeContent(
  state: RecentExpensesWidgetUiState,
  isTallCard: Boolean,
  isNarrowCard: Boolean,
  openApp: RemoteAction,
) {
  val receiptIcon = remember { createReceiptVector() }
  val swapIcon = remember { createSwapVector() }
  val rowHeight = if (isTallCard) 42f else 38f
  val badgeSize =
    when {
      isNarrowCard -> 24f
      isTallCard -> 28f
      else -> 26f
    }

  RemoteColumn(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    horizontalAlignment = RemoteAlignment.CenterHorizontally,
    verticalArrangement = RemoteArrangement.SpaceBetween,
  ) {
    // Eyebrow header + subtle stale dot if outdated
    RemoteRow(
      modifier = RemoteModifier.fillMaxWidth().padding(horizontal = 4.rdp),
      verticalAlignment = RemoteAlignment.CenterVertically,
      horizontalArrangement = RemoteArrangement.SpaceBetween,
    ) {
      RemoteText(
        text = state.headerLabel.rs,
        color = WidgetMint.rc,
        fontSize = 9.5f.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
      if (state.staleBanner != null) {
        RemoteBox(
          modifier =
            RemoteModifier.size(6.rdp)
              .clip(RemoteCircleShape)
              .background(WidgetAmber.rc, RemoteCircleShape)
        )
      }
    }

    if (state.rows.isEmpty()) {
      RemoteColumn(
        modifier = RemoteModifier.fillMaxWidth().padding(horizontal = 4.rdp),
        horizontalAlignment = RemoteAlignment.Start,
        verticalArrangement = RemoteArrangement.spacedBy(2.rdp),
      ) {
        RemoteText(
          text = state.groupName.rs,
          color = WidgetTextPrimary.rc,
          fontSize = 13.rsp,
          fontWeight = RemoteFontWeight.SemiBold,
          overflow = RemoteTextOverflow.Ellipsis,
          maxLines = 1,
        )
        RemoteText(
          text = (state.statusMessage ?: "").rs,
          color = WidgetTextSecondary.rc,
          fontSize = 11.rsp,
          fontWeight = RemoteFontWeight.Normal,
          overflow = RemoteTextOverflow.Ellipsis,
          maxLines = 2,
        )
      }
      RemoteBox(modifier = RemoteModifier.size(4.rdp))
    } else {
      RemoteColumn(
        modifier = RemoteModifier.fillMaxWidth(),
        verticalArrangement = RemoteArrangement.spacedBy((if (isTallCard) 6f else 5f).rdp),
      ) {
        state.rows.take(2).forEach { row ->
          ExpensePillRow(
            row = row,
            iconVector = if (row.isReimbursement) swapIcon else receiptIcon,
            rowHeightDp = rowHeight,
            badgeSizeDp = badgeSize,
            iconSizeDp = if (isNarrowCard) 12.5f else 14f,
            titleSp = if (isNarrowCard) 10.5f else 11.5f,
            subtitleSp = if (isNarrowCard) 9f else 9.5f,
            amountSp = if (isNarrowCard) 10.2f else 11f,
            horizontalPadStartDp = if (isNarrowCard) 5f else 6f,
            horizontalPadEndDp = if (isNarrowCard) 8f else 11f,
            gapDp = if (isNarrowCard) 5f else 7f,
            onClick = openApp,
          )
        }
      }
    }
  }
}

@RemoteComposable
@Composable
private fun RecentExpensesSmallContent(state: RecentExpensesWidgetUiState, openApp: RemoteAction) {
  val receiptIcon = remember { createReceiptVector() }
  val swapIcon = remember { createSwapVector() }
  val topRow = state.rows.firstOrNull()

  if (topRow == null) {
    RemoteColumn(
      modifier = RemoteModifier.fillMaxSize().clickable(openApp),
      verticalArrangement = RemoteArrangement.Center,
      horizontalAlignment = RemoteAlignment.Start,
    ) {
      RemoteText(
        text = state.headerLabel.rs,
        color = WidgetMint.rc,
        fontSize = 9.5f.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
      RemoteText(
        text = (state.statusMessage ?: state.groupName).rs,
        color = WidgetTextPrimary.rc,
        fontSize = 11.5f.rsp,
        fontWeight = RemoteFontWeight.Medium,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
    return
  }

  val accent = if (topRow.isPositiveHighlight) WidgetMint else WidgetCoral
  val badgeBg = if (topRow.isPositiveHighlight) WidgetMintContainer else WidgetCoralContainer

  RemoteRow(
    modifier = RemoteModifier.fillMaxSize().clickable(openApp),
    verticalAlignment = RemoteAlignment.CenterVertically,
  ) {
    RemoteBox(
      modifier =
        RemoteModifier.size(30.rdp)
          .clip(RemoteCircleShape)
          .background(badgeBg.rc, RemoteCircleShape),
      contentAlignment = RemoteAlignment.Center,
    ) {
      RemoteIcon(
        imageVector = if (topRow.isReimbursement) swapIcon else receiptIcon,
        contentDescription = null,
        tint = accent.rc,
        modifier = RemoteModifier.size(15.rdp),
      )
    }

    RemoteBox(modifier = RemoteModifier.size(7.rdp))

    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      RemoteText(
        text = topRow.title.rs,
        color = WidgetTextPrimary.rc,
        fontSize = 12.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
      RemoteText(
        text = topRow.subtitle.rs,
        color = (if (state.staleBanner != null) WidgetAmber else WidgetTextSecondary).rc,
        fontSize = 9.5f.rsp,
        fontWeight = RemoteFontWeight.Normal,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }

    RemoteBox(modifier = RemoteModifier.size(4.rdp))

    RemoteText(
      text = topRow.amountText.rs,
      color = accent.rc,
      fontSize = 11.5f.rsp,
      fontWeight = RemoteFontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

@RemoteComposable
@Composable
private fun ExpensePillRow(
  row: ExpenseRowUiModel,
  iconVector: RemoteImageVector,
  rowHeightDp: Float,
  badgeSizeDp: Float,
  iconSizeDp: Float,
  titleSp: Float,
  subtitleSp: Float,
  amountSp: Float,
  onClick: RemoteAction,
  horizontalPadStartDp: Float = 6f,
  horizontalPadEndDp: Float = 11f,
  gapDp: Float = 7f,
) {
  val accent = if (row.isPositiveHighlight) WidgetMint else WidgetCoral
  val badgeBg = if (row.isPositiveHighlight) WidgetMintContainer else WidgetCoralContainer

  RemoteRow(
    modifier =
      RemoteModifier.fillMaxWidth()
        .height(rowHeightDp.rdp)
        .clip(RemoteRoundedCornerShape(50))
        .background(WidgetRowSurface.rc, RemoteRoundedCornerShape(50))
        .border(0.75f.rdp, WidgetRowBorder.rc, RemoteRoundedCornerShape(50))
        .clickable(onClick)
        .padding(start = horizontalPadStartDp.rdp, end = horizontalPadEndDp.rdp),
    verticalAlignment = RemoteAlignment.CenterVertically,
  ) {
    RemoteBox(
      modifier =
        RemoteModifier.size(badgeSizeDp.rdp)
          .clip(RemoteCircleShape)
          .background(badgeBg.rc, RemoteCircleShape),
      contentAlignment = RemoteAlignment.Center,
    ) {
      RemoteIcon(
        imageVector = iconVector,
        contentDescription = null,
        tint = accent.rc,
        modifier = RemoteModifier.size(iconSizeDp.rdp),
      )
    }

    RemoteBox(modifier = RemoteModifier.size(gapDp.rdp))

    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      RemoteText(
        text = row.title.rs,
        color = WidgetTextPrimary.rc,
        fontSize = titleSp.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
      RemoteText(
        text = row.subtitle.rs,
        color = WidgetTextSecondary.rc,
        fontSize = subtitleSp.rsp,
        fontWeight = RemoteFontWeight.Normal,
        overflow = RemoteTextOverflow.Ellipsis,
        maxLines = 1,
      )
    }

    RemoteBox(modifier = RemoteModifier.size(4.rdp))

    RemoteText(
      text = row.amountText.rs,
      color = accent.rc,
      fontSize = amountSp.rsp,
      fontWeight = RemoteFontWeight.SemiBold,
      maxLines = 1,
    )
  }
}

private fun createHandshakeVector(): RemoteImageVector =
  RemoteImageVector.Builder(
      name = "Handshake",
      defaultWidth = 24.rdp,
      defaultHeight = 24.rdp,
      viewportWidth = 24f.rf,
      viewportHeight = 24f.rf,
      tintColor = RemoteColor.White,
    )
    .path(
      fill = null,
      stroke = RemoteBrush.solidColor(RemoteColor.White),
      strokeLineWidth = 1.75f.rf,
      strokeLineCap = RemoteStrokeCap.Round,
      strokeLineJoin = RemoteStrokeJoin.Round,
    ) {
      moveTo(2.5f.rf, 10.5f.rf)
      lineTo(6.2f.rf, 7.2f.rf)
      lineTo(9.8f.rf, 7.2f.rf)
      moveTo(21.5f.rf, 10.5f.rf)
      lineTo(17.8f.rf, 7.2f.rf)
      lineTo(13.8f.rf, 7.2f.rf)
      lineTo(10.2f.rf, 10.4f.rf)
      quadTo(9.2f.rf, 11.4f.rf, 10.4f.rf, 12.3f.rf)
      quadTo(11.3f.rf, 12.9f.rf, 12.4f.rf, 11.9f.rf)
      lineTo(14.5f.rf, 10.0f.rf)
      moveTo(14.5f.rf, 10.0f.rf)
      lineTo(18.0f.rf, 13.5f.rf)
      quadTo(18.8f.rf, 14.3f.rf, 17.8f.rf, 15.2f.rf)
      quadTo(16.9f.rf, 15.9f.rf, 16.0f.rf, 15.1f.rf)
      lineTo(14.3f.rf, 13.5f.rf)
      moveTo(16.0f.rf, 15.1f.rf)
      quadTo(16.6f.rf, 16.1f.rf, 15.7f.rf, 16.9f.rf)
      quadTo(14.8f.rf, 17.6f.rf, 13.9f.rf, 16.8f.rf)
      lineTo(12.2f.rf, 15.2f.rf)
      moveTo(13.9f.rf, 16.8f.rf)
      quadTo(14.2f.rf, 17.8f.rf, 13.2f.rf, 18.4f.rf)
      quadTo(12.2f.rf, 18.9f.rf, 11.3f.rf, 18.1f.rf)
      lineTo(6.2f.rf, 13.6f.rf)
      lineTo(2.5f.rf, 10.5f.rf)
      moveTo(21.5f.rf, 10.5f.rf)
      lineTo(18.0f.rf, 13.5f.rf)
    }
    .build()

private fun createReceiptVector(): RemoteImageVector =
  RemoteImageVector.Builder(
      name = "Receipt",
      defaultWidth = 24.rdp,
      defaultHeight = 24.rdp,
      viewportWidth = 24f.rf,
      viewportHeight = 24f.rf,
      tintColor = RemoteColor.White,
    )
    .path(
      fill = null,
      stroke = RemoteBrush.solidColor(RemoteColor.White),
      strokeLineWidth = 1.9f.rf,
      strokeLineCap = RemoteStrokeCap.Round,
      strokeLineJoin = RemoteStrokeJoin.Round,
    ) {
      moveTo(6f.rf, 3.5f.rf)
      lineTo(18f.rf, 3.5f.rf)
      lineTo(18f.rf, 20.5f.rf)
      lineTo(15.5f.rf, 18.5f.rf)
      lineTo(13.5f.rf, 20.5f.rf)
      lineTo(12f.rf, 18.5f.rf)
      lineTo(10.5f.rf, 20.5f.rf)
      lineTo(8.5f.rf, 18.5f.rf)
      lineTo(6f.rf, 20.5f.rf)
      close()
      moveTo(9f.rf, 8.5f.rf)
      lineTo(15f.rf, 8.5f.rf)
      moveTo(9f.rf, 12.5f.rf)
      lineTo(13.5f.rf, 12.5f.rf)
    }
    .build()

private fun createSwapVector(): RemoteImageVector =
  RemoteImageVector.Builder(
      name = "Swap",
      defaultWidth = 24.rdp,
      defaultHeight = 24.rdp,
      viewportWidth = 24f.rf,
      viewportHeight = 24f.rf,
      tintColor = RemoteColor.White,
    )
    .path(
      fill = null,
      stroke = RemoteBrush.solidColor(RemoteColor.White),
      strokeLineWidth = 2f.rf,
      strokeLineCap = RemoteStrokeCap.Round,
      strokeLineJoin = RemoteStrokeJoin.Round,
    ) {
      moveTo(5f.rf, 9f.rf)
      lineTo(19f.rf, 9f.rf)
      moveTo(15f.rf, 5f.rf)
      lineTo(19f.rf, 9f.rf)
      lineTo(15f.rf, 13f.rf)
      moveTo(19f.rf, 15f.rf)
      lineTo(5f.rf, 15f.rf)
      moveTo(9f.rf, 11f.rf)
      lineTo(5f.rf, 15f.rf)
      lineTo(9f.rf, 19f.rf)
    }
    .build()

private fun createPlusVector(): RemoteImageVector =
  RemoteImageVector.Builder(
      name = "Add",
      defaultWidth = 24.rdp,
      defaultHeight = 24.rdp,
      viewportWidth = 24f.rf,
      viewportHeight = 24f.rf,
      tintColor = RemoteColor.White,
    )
    .path(
      fill = null,
      stroke = RemoteBrush.solidColor(RemoteColor.White),
      strokeLineWidth = 2.4f.rf,
      strokeLineCap = RemoteStrokeCap.Round,
    ) {
      moveTo(12f.rf, 5.5f.rf)
      lineTo(12f.rf, 18.5f.rf)
      moveTo(5.5f.rf, 12f.rf)
      lineTo(18.5f.rf, 12f.rf)
    }
    .build()

private fun createArrowForwardVector(): RemoteImageVector =
  RemoteImageVector.Builder(
      name = "ArrowForward",
      defaultWidth = 24.rdp,
      defaultHeight = 24.rdp,
      viewportWidth = 24f.rf,
      viewportHeight = 24f.rf,
      tintColor = RemoteColor.White,
    )
    .path(
      fill = null,
      stroke = RemoteBrush.solidColor(RemoteColor.White),
      strokeLineWidth = 2.1f.rf,
      strokeLineCap = RemoteStrokeCap.Round,
      strokeLineJoin = RemoteStrokeJoin.Round,
    ) {
      moveTo(5f.rf, 12f.rf)
      lineTo(19f.rf, 12f.rf)
      moveTo(13f.rf, 6f.rf)
      lineTo(19f.rf, 12f.rf)
      lineTo(13f.rf, 18f.rf)
    }
    .build()

private val PreviewSampleSnapshot =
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
private val PreviewTile400Params =
  WearWidgetParams(
    instanceId = WidgetInstanceId(namespace = "preview", id = 102),
    containerType = ContainerInfo.CONTAINER_TYPE_LARGE,
    widthDp = 200f,
    heightDp = 200f,
    horizontalPaddingDp = 0f,
    verticalPaddingDp = 0f,
    cornerRadiusDp = 100f,
  )

@Preview(name = "Recent expenses • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) {
      buildRecentExpensesDocument(context, params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = params)
}

@Preview(name = "Recent expenses • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) {
      buildRecentExpensesDocument(context, params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = params)
}

@Preview(name = "Recent expenses • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesPickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) {
      buildRecentExpensesDocument(context, params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = params)
}

@Preview(
  name = "Recent expenses • 45mm full",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun RecentExpensesFullRoundPreview() {
  val context = LocalContext.current
  val document =
    remember(context) {
      buildRecentExpensesDocument(context, Preview45mmRoundParams, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = Preview45mmRoundParams)
}

@Preview(
  name = "Recent expenses • tile asset",
  device = "spec:width=200dp,height=200dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun RecentExpensesTilePreviewAsset() {
  val context = LocalContext.current
  val document =
    remember(context) {
      buildRecentExpensesDocument(context, PreviewTile400Params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = PreviewTile400Params)
}

@Preview(name = "Balance • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) { buildBalanceDocument(context, params, PreviewSampleSnapshot) }
  WearWidgetPreview(document = document, params = params)
}

@Preview(name = "Balance • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) { buildBalanceDocument(context, params, PreviewSampleSnapshot) }
  WearWidgetPreview(document = document, params = params)
}

@Preview(name = "Balance • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalancePickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) {
  val context = LocalContext.current
  val document =
    remember(context, params) { buildBalanceDocument(context, params, PreviewSampleSnapshot) }
  WearWidgetPreview(document = document, params = params)
}

@Preview(
  name = "Balance • 45mm full",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun BalanceFullRoundPreview() {
  val context = LocalContext.current
  val document =
    remember(context) {
      buildBalanceDocument(context, Preview45mmRoundParams, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = Preview45mmRoundParams)
}

@Preview(
  name = "Balance • tile asset",
  device = "spec:width=200dp,height=200dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun BalanceTilePreviewAsset() {
  val context = LocalContext.current
  val document =
    remember(context) {
      buildBalanceDocument(context, PreviewTile400Params, PreviewSampleSnapshot)
    }
  WearWidgetPreview(document = document, params = PreviewTile400Params)
}
