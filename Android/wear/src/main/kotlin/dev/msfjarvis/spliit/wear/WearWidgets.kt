/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.remote.creation.compose.action.rememberPendingIntentAction
import androidx.compose.remote.creation.compose.capture.RemoteImageVector
import androidx.compose.remote.creation.compose.capture.path
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.layout.RemoteContentScale
import androidx.compose.remote.creation.compose.layout.RemoteDrawScope
import androidx.compose.remote.creation.compose.layout.RemoteImage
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
import androidx.compose.remote.creation.compose.state.RemoteImageBitmap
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
import androidx.compose.remote.creation.compose.text.RemoteFontFamily
import androidx.compose.remote.creation.compose.text.RemoteFontWeight
import androidx.compose.remote.creation.compose.text.RemoteTextStyle
import androidx.compose.remote.creation.compose.text.RemoteTypeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.cos
import kotlin.math.sin

class RecentExpensesWidget : GlanceWearWidget() {
  override suspend fun provideWidgetData(
    context: Context,
    params: WearWidgetParams,
  ): WearWidgetData {
    val state = WearRepository(context).snapshot()
    val large = params.containerType == ContainerInfo.CONTAINER_TYPE_LARGE
    return WearWidgetDocument(
      background = { RemoteBox(RemoteModifier.fillMaxSize().background(Color(0xFF123C39).rc)) }
    ) {
      val openApp = rememberPendingIntentAction { ctx ->
        val intent = Intent(ctx, WearHomeActivity::class.java)
        PendingIntent.getActivity(
          ctx,
          0,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      }
      RemoteColumn(
        modifier =
          RemoteModifier.fillMaxSize().padding(if (large) 12.rdp else 8.rdp).clickable(openApp),
        verticalArrangement = RemoteArrangement.Center,
        horizontalAlignment = RemoteAlignment.Start,
      ) {
        RemoteText(
          context.getString(R.string.widget_recent_expenses).uppercase().rs,
          color = Color(0xFF9CE5D4).rc,
        )
        RemoteText(
          state.groupName.ifBlank { context.getString(R.string.choose_group) }.rs,
          color = Color.White.rc,
        )
        when {
          state.recentExpenses.isEmpty() && state.error != null ->
            RemoteText(
              context.getString(R.string.refresh_expenses_failed).rs,
              color = Color.White.rc,
            )
          state.recentExpenses.isEmpty() ->
            RemoteText(
              (if (state.groupId.isBlank()) context.getString(R.string.setup_to_see_expenses)
                else context.getString(R.string.no_expenses_yet))
                .rs,
              color = Color.White.rc,
            )
          else -> {
            if (!state.isFresh)
              RemoteText(
                context
                  .getString(
                    if (state.error != null) R.string.refresh_failed_saved_data
                    else R.string.saved_data_out_of_date
                  )
                  .rs,
                color = Color(0xFFFFD180).rc,
              )
            state.recentExpenses.take(if (large) 4 else 2).forEach { expense ->
              RemoteText(
                context
                  .getString(
                    R.string.widget_expense_summary,
                    expense.title,
                    formatMoney(expense.amount, state.currencyCode, state.currencySymbol),
                  )
                  .rs,
                color = Color.White.rc,
              )
            }
          }
        }
      }
    }
  }
}

class ParticipantBalanceWidget : GlanceWearWidget() {
  override suspend fun provideWidgetData(
    context: Context,
    params: WearWidgetParams,
  ): WearWidgetData {
    val state = WearRepository(context).snapshot()
    val amount =
      if (state.isFresh) {
        state.participantBalance?.let {
          formatMoney(kotlin.math.abs(it), state.currencyCode, state.currencySymbol)
        } ?: context.getString(R.string.open_spliit_to_sync)
      } else context.getString(R.string.open_spliit_to_sync)
    val detail =
      when {
        !state.isFresh && state.error != null -> context.getString(R.string.sync_issue_short)
        !state.isFresh -> context.getString(R.string.saved_data_out_of_date)
        state.participantBalance == null -> context.getString(R.string.choose_group_person)
        state.participantBalance > 0 ->
          context.getString(R.string.balance_is_owed, state.participantName)
        state.participantBalance < 0 ->
          context.getString(R.string.balance_owes, state.participantName)
        else -> context.getString(R.string.balance_settled, state.participantName)
      }
    return widgetDocument(
      context,
      params,
      context.getString(R.string.widget_balance).uppercase(),
      state.groupName.ifBlank { context.getString(R.string.choose_group) },
      amount,
      detail,
      Color(0xFF30244C),
      Color(0xFFD8C7FF),
    )
  }
}

@AssociateWithGlanceWearWidget(RecentExpensesWidget::class)
class RecentExpensesWidgetService : GlanceWearWidgetService() {
  override val widget: GlanceWearWidget = RecentExpensesWidget()
}

@AssociateWithGlanceWearWidget(ParticipantBalanceWidget::class)
class ParticipantBalanceWidgetService : GlanceWearWidgetService() {
  override val widget: GlanceWearWidget = ParticipantBalanceWidget()
}

private suspend fun widgetDocument(
  context: Context,
  params: WearWidgetParams,
  eyebrow: String,
  groupName: String,
  amount: String,
  caption: String,
  background: Color,
  accent: Color,
): WearWidgetData {
  val isLarge = params.containerType == ContainerInfo.CONTAINER_TYPE_LARGE
  return WearWidgetDocument(
    background = {
      RemoteBox(RemoteModifier.fillMaxSize().background(background.rc))
    }
  ) {
    val openApp = rememberPendingIntentAction { ctx ->
      val intent = Intent(ctx, WearHomeActivity::class.java)
      PendingIntent.getActivity(
        ctx,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }
    RemoteColumn(
      modifier =
        RemoteModifier.fillMaxSize().padding(if (isLarge) 14.rdp else 8.rdp).clickable(openApp),
      verticalArrangement = RemoteArrangement.Center,
      horizontalAlignment = RemoteAlignment.Start,
    ) {
      RemoteText(eyebrow.rs, color = accent.rc)
      RemoteText(groupName.rs, color = Color.White.rc)
      RemoteText(amount.rs, color = Color.White.rc)
      RemoteText(caption.rs, color = accent.rc)
    }
  }
}

@Preview(name = "Recent expenses • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(RecentExpensesWidget(), params)

@Preview(name = "Recent expenses • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(RecentExpensesWidget(), params)

@Preview(name = "Recent expenses • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun RecentExpensesPickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(RecentExpensesWidget(), params)

@Preview(name = "Balance • squircle", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceSquirclePreview(
  @PreviewParameter(SquircleAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(ParticipantBalanceWidget(), params)

@Preview(name = "Balance • round", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalanceRoundPreview(
  @PreviewParameter(RoundAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(ParticipantBalanceWidget(), params)

@Preview(name = "Balance • picker", device = "spec:width=1000dp,height=1000dp,dpi=320")
@Composable
private fun BalancePickerPreview(
  @PreviewParameter(RectangularAllWidgetPreviewParams::class) params: WearWidgetParams
) = WearWidgetPreview(ParticipantBalanceWidget(), params)

private val MockupBlack = Color(0xFF000000)
private val MockupSurface = Color(0xFF282C30)
private val MockupRowSurface = Color(0xFF23272A)
private val MockupBorder = Color(0xFF3A4046)
private val MockupRowBorder = Color(0xFF33383E)
private val MockupBadgeCircle = Color(0xFF3B3F44)
private val MockupMint = Color(0xFF84E8B2)
private val MockupMintBright = Color(0xFF8CEEB8)
private val MockupCoral = Color(0xFFE97254)
private val MockupTrack = Color(0xFF24292B)
private val MockupTextPrimary = Color(0xFFF3F5F7)
private val MockupTextSecondary = Color(0xFFB4BCC2)
private val MockupPlusSurface = Color(0xFF2B2F34)

private val Mockup45mmWatchParams =
  WearWidgetParams(
    instanceId = WidgetInstanceId(namespace = "mockup", id = 1),
    containerType = ContainerInfo.CONTAINER_TYPE_LARGE,
    widthDp = 227f,
    heightDp = 227f,
    horizontalPaddingDp = 0f,
    verticalPaddingDp = 0f,
    cornerRadiusDp = 113.5f,
  )

@Preview(
  name = "Mockup • Balance Status (45mm)",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun MockupBalanceStatusPreview() {
  val density = LocalDensity.current.density
  val sarahAvatar = remember { createSarahAvatarBitmap(96) }
  val document =
    remember(sarahAvatar, density) {
      WearWidgetDocument(
        edgeToEdge = true,
        background = { RemoteBox(RemoteModifier.fillMaxSize().background(MockupBlack.rc)) },
      ) {
        BalanceStatusMockupContent(avatar = sarahAvatar, density = density)
      }
    }
  WearWidgetPreview(document = document, params = Mockup45mmWatchParams)
}

@Preview(
  name = "Mockup • Recent Splits (45mm)",
  device = "spec:width=227dp,height=227dp,dpi=320",
  backgroundColor = 0xFF000000,
)
@Composable
private fun MockupRecentSplitsPreview() {
  val density = LocalDensity.current.density
  val coffeeIcon = remember { createCoffeeCupBitmap(96) }
  val pizzaIcon = remember { createPizzaSliceBitmap(96) }
  val document =
    remember(coffeeIcon, pizzaIcon, density) {
      WearWidgetDocument(
        edgeToEdge = true,
        background = { RemoteBox(RemoteModifier.fillMaxSize().background(MockupBlack.rc)) },
      ) {
        RecentSplitsMockupContent(coffeeIcon = coffeeIcon, pizzaIcon = pizzaIcon, density = density)
      }
    }
  WearWidgetPreview(document = document, params = Mockup45mmWatchParams)
}

@Composable
private fun BalanceStatusMockupContent(avatar: Bitmap, density: Float) {
  val avatarRemote = remember(avatar) { RemoteImageBitmap(avatar.asImageBitmap()) }
  val handshakeIcon = remember { createHandshakeVector() }
  val addIcon = remember { createPlusVector() }

  val sizePx = Mockup45mmWatchParams.widthDp * density
  val centerPx = sizePx / 2f
  val headerRadiusPx = centerPx - 19.5f * density

  RemoteBox(modifier = RemoteModifier.fillMaxSize()) {
    // Outer dual progress arc and top curved header (avatar + "SARAH K.")
    RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
      val diameter = min(width, height)
      val cx = width / 2f.rf
      val cy = height / 2f.rf

      val strokePx = 5.5f.rdp.toPx()
      val arcInsetPx = 11.rdp.toPx()
      val arcRadius = (diameter / 2f.rf) - arcInsetPx - (strokePx / 2f.rf)
      val arcDimen = arcRadius * 2f.rf
      val arcTopLeft = RemoteOffset(cx - arcRadius, cy - arcRadius)
      val arcSize = RemoteSize(arcDimen, arcDimen)

      val trackPaint = RemotePaint {
        color = MockupTrack.rc
        style = RemotePaintingStyle.Stroke
        strokeWidth = strokePx
        strokeCap = RemoteStrokeCap.Round
      }
      val mintPaint = RemotePaint {
        color = MockupMint.rc
        style = RemotePaintingStyle.Stroke
        strokeWidth = strokePx
        strokeCap = RemoteStrokeCap.Round
      }

      // Left arc: full mint segment from ~8 o'clock to ~10:45
      drawArc(
        paint = mintPaint,
        startAngle = 152f.rf,
        sweepAngle = 82f.rf,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
      )

      // Right arc: dark track background mirrored cleanly, with partial mint progress fill
      drawArc(
        paint = trackPaint,
        startAngle = 306f.rf,
        sweepAngle = 82f.rf,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
      )
      drawArc(
        paint = mintPaint,
        startAngle = 306f.rf,
        sweepAngle = 56f.rf,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
      )

      // Curved header: small circular avatar + "SARAH K." centered near 12 o'clock.
      // DrawTextOnCircle does not resolve variable IDs on the player, so use constant pixel floats.
      val avatarSizePx = 14f * density
      val avatarAngleRad = (255.0 * PI / 180.0)
      val avatarCx = centerPx + (headerRadiusPx + 2f * density) * cos(avatarAngleRad).toFloat()
      val avatarCy = centerPx + (headerRadiusPx + 2f * density) * sin(avatarAngleRad).toFloat()

      drawCircle(
        paint =
          RemotePaint {
            color = MockupTextPrimary.rc
            style = RemotePaintingStyle.Fill
          },
        radius = (avatarSizePx / 2f + 0.75f * density).rf,
        center = RemoteOffset(avatarCx.rf, avatarCy.rf),
      )
      drawScaledBitmap(
        image = avatarRemote,
        dstOffset =
          RemoteOffset((avatarCx - avatarSizePx / 2f).rf, (avatarCy - avatarSizePx / 2f).rf),
        dstSize = RemoteSize(avatarSizePx.rf, avatarSizePx.rf),
        scaleType = RemoteContentScale.Crop,
      )

      val labelPaint = RemotePaint {
        textSize = (10.2f * density).rf
        style = RemotePaintingStyle.Fill
        color = MockupTextPrimary.rc
        typeface = RemoteTypeface.Named("sans-serif", weight = 600)
      }
      drawTextOnCircle(
        text = "SARAH K.".rs,
        center = RemoteOffset(centerPx.rf, centerPx.rf),
        radius = (headerRadiusPx - 1.5f * density).rf,
        startAngle = 274.5f.rf,
        warpRadiusOffset = 0f.rf,
        paint = labelPaint,
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )
    }

    // Center balance readout, subtitle, Settle up pill, and bottom '+' button
    RemoteColumn(
      modifier = RemoteModifier.fillMaxSize().padding(top = 64.rdp, bottom = 14.rdp),
      horizontalAlignment = RemoteAlignment.CenterHorizontally,
      verticalArrangement = RemoteArrangement.SpaceBetween,
    ) {
      RemoteColumn(horizontalAlignment = RemoteAlignment.CenterHorizontally) {
        RemoteText(
          text = "+$42.50".rs,
          color = MockupMintBright.rc,
          fontSize = 36.rsp,
          fontWeight = RemoteFontWeight.Bold,
          fontFamily = RemoteFontFamily.SansSerif,
          style = RemoteTextStyle(letterSpacing = (-0.8f).rsp),
          maxLines = 1,
        )
        RemoteText(
          text = "Sarah owes you".rs,
          color = MockupTextSecondary.rc,
          fontSize = 12.5f.rsp,
          fontWeight = RemoteFontWeight.Normal,
          fontFamily = RemoteFontFamily.SansSerif,
          maxLines = 1,
          modifier = RemoteModifier.padding(top = 1.rdp),
        )
      }

      RemoteColumn(
        horizontalAlignment = RemoteAlignment.CenterHorizontally,
        verticalArrangement = RemoteArrangement.spacedBy(10.rdp),
      ) {
        // "Settle up" pill button
        RemoteRow(
          modifier =
            RemoteModifier.height(36.rdp)
              .clip(RemoteRoundedCornerShape(50))
              .background(MockupSurface.rc, RemoteRoundedCornerShape(50))
              .border(0.75f.rdp, MockupBorder.rc, RemoteRoundedCornerShape(50))
              .padding(start = 15.rdp, end = 17.rdp),
          verticalAlignment = RemoteAlignment.CenterVertically,
          horizontalArrangement = RemoteArrangement.spacedBy(7.rdp),
        ) {
          RemoteIcon(
            imageVector = handshakeIcon,
            contentDescription = null,
            tint = MockupTextPrimary.rc,
            modifier = RemoteModifier.size(17.rdp),
          )
          RemoteText(
            text = "Settle up".rs,
            color = MockupTextPrimary.rc,
            fontSize = 13.rsp,
            fontWeight = RemoteFontWeight.SemiBold,
            fontFamily = RemoteFontFamily.SansSerif,
            maxLines = 1,
          )
        }

        // Bottom circular '+' action button
        RemoteBox(
          modifier =
            RemoteModifier.size(22.rdp)
              .clip(RemoteCircleShape)
              .background(MockupPlusSurface.rc, RemoteCircleShape)
              .border(0.5f.rdp, MockupBorder.rc, RemoteCircleShape),
          contentAlignment = RemoteAlignment.Center,
        ) {
          RemoteIcon(
            imageVector = addIcon,
            contentDescription = "Add expense".rs,
            tint = MockupTextSecondary.rc,
            modifier = RemoteModifier.size(12.rdp),
          )
        }
      }
    }
  }
}

@Composable
private fun RecentSplitsMockupContent(coffeeIcon: Bitmap, pizzaIcon: Bitmap, density: Float) {
  val coffeeRemote = remember(coffeeIcon) { RemoteImageBitmap(coffeeIcon.asImageBitmap()) }
  val pizzaRemote = remember(pizzaIcon) { RemoteImageBitmap(pizzaIcon.asImageBitmap()) }
  val arrowIcon = remember { createArrowForwardVector() }

  val sizePx = Mockup45mmWatchParams.widthDp * density
  val centerPx = sizePx / 2f
  val headerRadiusPx = centerPx - 22f * density

  RemoteBox(modifier = RemoteModifier.fillMaxSize()) {
    // Curved "RECENT SPLITS" header along the top bezel.
    // DrawTextOnCircle does not resolve variable IDs on the player, so use constant pixel floats.
    RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
      val headerPaint = RemotePaint {
        textSize = (10.5f * density).rf
        style = RemotePaintingStyle.Fill
        color = Color(0xFFD5DCE1).rc
        typeface = RemoteTypeface.Named("sans-serif", weight = 500)
      }
      drawTextOnCircle(
        text = "RECENT SPLITS".rs,
        center = RemoteOffset(centerPx.rf, centerPx.rf),
        radius = headerRadiusPx.rf,
        startAngle = 270f.rf,
        warpRadiusOffset = 0f.rf,
        paint = headerPaint,
        alignment = RemoteDrawScope.CircularAlignment.Center,
        placement = RemoteDrawScope.CircularPlacement.Outside,
      )
    }

    // Two 48dp stadium rows + bottom pill button
    RemoteColumn(
      modifier =
        RemoteModifier.fillMaxSize()
          .padding(start = 20.rdp, end = 20.rdp, top = 54.rdp, bottom = 28.rdp),
      horizontalAlignment = RemoteAlignment.CenterHorizontally,
      verticalArrangement = RemoteArrangement.SpaceBetween,
    ) {
      RemoteColumn(
        modifier = RemoteModifier.fillMaxWidth(),
        verticalArrangement = RemoteArrangement.spacedBy(7.rdp),
      ) {
        MockupTransactionRow(
          icon = coffeeRemote,
          title = "Blue Bottle",
          subtitle = "You paid",
          amount = "+$12.00",
          amountColor = MockupMint,
        )
        MockupTransactionRow(
          icon = pizzaRemote,
          title = "Group Dinner",
          subtitle = "Owed to Leo",
          amount = "-$28.40",
          amountColor = MockupCoral,
        )
      }

      // "View all transactions →" pill button
      RemoteRow(
        modifier =
          RemoteModifier.height(35.rdp)
            .clip(RemoteRoundedCornerShape(50))
            .background(MockupSurface.rc, RemoteRoundedCornerShape(50))
            .border(0.75f.rdp, MockupBorder.rc, RemoteRoundedCornerShape(50))
            .padding(start = 15.rdp, end = 12.rdp),
        verticalAlignment = RemoteAlignment.CenterVertically,
        horizontalArrangement = RemoteArrangement.spacedBy(6.rdp),
      ) {
        RemoteText(
          text = "View all transactions".rs,
          color = MockupTextPrimary.rc,
          fontSize = 11.5f.rsp,
          fontWeight = RemoteFontWeight.Medium,
          fontFamily = RemoteFontFamily.SansSerif,
          maxLines = 1,
        )
        RemoteIcon(
          imageVector = arrowIcon,
          contentDescription = null,
          tint = MockupTextPrimary.rc,
          modifier = RemoteModifier.size(13.rdp),
        )
      }
    }
  }
}

@Composable
private fun MockupTransactionRow(
  icon: RemoteImageBitmap,
  title: String,
  subtitle: String,
  amount: String,
  amountColor: Color,
) {
  RemoteRow(
    modifier =
      RemoteModifier.fillMaxWidth()
        .height(48.rdp)
        .clip(RemoteRoundedCornerShape(50))
        .background(MockupRowSurface.rc, RemoteRoundedCornerShape(50))
        .border(0.75f.rdp, MockupRowBorder.rc, RemoteRoundedCornerShape(50))
        .padding(start = 6.rdp, end = 13.rdp),
    verticalAlignment = RemoteAlignment.CenterVertically,
  ) {
    RemoteBox(
      modifier =
        RemoteModifier.size(34.rdp)
          .clip(RemoteCircleShape)
          .background(MockupBadgeCircle.rc, RemoteCircleShape),
      contentAlignment = RemoteAlignment.Center,
    ) {
      RemoteImage(
        bitmap = icon,
        contentDescription = null,
        modifier = RemoteModifier.size(22.rdp),
        contentScale = RemoteContentScale.Fit,
      )
    }

    RemoteBox(modifier = RemoteModifier.size(8.rdp))

    RemoteColumn(
      modifier = RemoteModifier.weight(1f.rf),
      verticalArrangement = RemoteArrangement.Center,
    ) {
      RemoteText(
        text = title.rs,
        color = MockupTextPrimary.rc,
        fontSize = 12.5f.rsp,
        fontWeight = RemoteFontWeight.SemiBold,
        fontFamily = RemoteFontFamily.SansSerif,
        maxLines = 1,
      )
      RemoteText(
        text = subtitle.rs,
        color = MockupTextSecondary.rc,
        fontSize = 10.5f.rsp,
        fontWeight = RemoteFontWeight.Normal,
        fontFamily = RemoteFontFamily.SansSerif,
        maxLines = 1,
      )
    }

    RemoteText(
      text = amount.rs,
      color = amountColor.rc,
      fontSize = 12.rsp,
      fontWeight = RemoteFontWeight.SemiBold,
      fontFamily = RemoteFontFamily.SansSerif,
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
      // Left cuff + hand
      moveTo(2.5f.rf, 10.5f.rf)
      lineTo(6.2f.rf, 7.2f.rf)
      lineTo(9.8f.rf, 7.2f.rf)
      // Right cuff + hand
      moveTo(21.5f.rf, 10.5f.rf)
      lineTo(17.8f.rf, 7.2f.rf)
      lineTo(13.8f.rf, 7.2f.rf)
      lineTo(10.2f.rf, 10.4f.rf)
      quadTo(9.2f.rf, 11.4f.rf, 10.4f.rf, 12.3f.rf)
      quadTo(11.3f.rf, 12.9f.rf, 12.4f.rf, 11.9f.rf)
      lineTo(14.5f.rf, 10.0f.rf)
      // Clasped fingers diagonal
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

private fun createSarahAvatarBitmap(sizePx: Int): Bitmap {
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val s = sizePx.toFloat()

  // Clip to circle
  val clipPath = Path().apply { addCircle(s / 2f, s / 2f, s / 2f, Path.Direction.CW) }
  canvas.clipPath(clipPath)

  // Soft cool-slate studio backdrop
  val bgPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        LinearGradient(0f, 0f, 0f, s, 0xFF9EB0C0.toInt(), 0xFF5D6C7A.toInt(), Shader.TileMode.CLAMP)
    }
  canvas.drawRect(0f, 0f, s, s, bgPaint)

  // Soft shoulders / teal sweater
  val shirtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF284252.toInt() }
  canvas.drawOval(RectF(s * 0.12f, s * 0.68f, s * 0.88f, s * 1.18f), shirtPaint)

  // Back hair
  val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3E2920.toInt() }
  canvas.drawOval(RectF(s * 0.22f, s * 0.14f, s * 0.78f, s * 0.72f), hairPaint)

  // Neck
  val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8BE9E.toInt() }
  canvas.drawRect(RectF(s * 0.42f, s * 0.58f, s * 0.58f, s * 0.76f), skinPaint)

  // Face
  val facePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        RadialGradient(
          s * 0.46f,
          s * 0.42f,
          s * 0.26f,
          0xFFF3CEB2.toInt(),
          0xFFD8A482.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  canvas.drawOval(RectF(s * 0.30f, s * 0.24f, s * 0.70f, s * 0.66f), facePaint)

  // Swept front hair
  val bangsPath =
    Path().apply {
      moveTo(s * 0.27f, s * 0.42f)
      quadTo(s * 0.30f, s * 0.16f, s * 0.54f, s * 0.18f)
      quadTo(s * 0.73f, s * 0.20f, s * 0.72f, s * 0.44f)
      quadTo(s * 0.62f, s * 0.28f, s * 0.48f, s * 0.30f)
      quadTo(s * 0.34f, s * 0.31f, s * 0.27f, s * 0.42f)
      close()
    }
  canvas.drawPath(bangsPath, hairPaint)

  // Eyes & warm smile
  val featurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B1D17.toInt() }
  canvas.drawCircle(s * 0.42f, s * 0.43f, s * 0.025f, featurePaint)
  canvas.drawCircle(s * 0.58f, s * 0.43f, s * 0.025f, featurePaint)
  val smilePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFF9E5649.toInt()
      style = Paint.Style.STROKE
      strokeWidth = s * 0.028f
      strokeCap = Paint.Cap.ROUND
    }
  canvas.drawArc(RectF(s * 0.42f, s * 0.47f, s * 0.58f, s * 0.56f), 20f, 140f, false, smilePaint)

  return bitmap
}

private fun createCoffeeCupBitmap(sizePx: Int): Bitmap {
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val s = sizePx.toFloat()

  // Steam wisps
  val steamPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xAAEEF2F5.toInt()
      style = Paint.Style.STROKE
      strokeWidth = s * 0.045f
      strokeCap = Paint.Cap.ROUND
    }
  val steam1 =
    Path().apply {
      moveTo(s * 0.38f, s * 0.36f)
      cubicTo(s * 0.32f, s * 0.27f, s * 0.44f, s * 0.20f, s * 0.37f, s * 0.12f)
    }
  val steam2 =
    Path().apply {
      moveTo(s * 0.53f, s * 0.34f)
      cubicTo(s * 0.47f, s * 0.24f, s * 0.59f, s * 0.18f, s * 0.52f, s * 0.09f)
    }
  canvas.drawPath(steam1, steamPaint)
  canvas.drawPath(steam2, steamPaint)

  // Saucer
  val saucerPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        LinearGradient(
          s * 0.10f,
          s * 0.72f,
          s * 0.84f,
          s * 0.86f,
          0xFFE8ECEF.toInt(),
          0xFF9EA6AC.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  canvas.drawOval(RectF(s * 0.08f, s * 0.67f, s * 0.84f, s * 0.88f), saucerPaint)
  val saucerInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB8BFC4.toInt() }
  canvas.drawOval(RectF(s * 0.18f, s * 0.70f, s * 0.74f, s * 0.81f), saucerInnerPaint)

  // Handle
  val handlePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFD9DFE3.toInt()
      style = Paint.Style.STROKE
      strokeWidth = s * 0.07f
      strokeCap = Paint.Cap.ROUND
    }
  canvas.drawArc(RectF(s * 0.58f, s * 0.44f, s * 0.84f, s * 0.68f), -75f, 185f, false, handlePaint)

  // Cup body
  val cupPath =
    Path().apply {
      moveTo(s * 0.19f, s * 0.42f)
      lineTo(s * 0.73f, s * 0.42f)
      cubicTo(s * 0.72f, s * 0.72f, s * 0.62f, s * 0.78f, s * 0.46f, s * 0.78f)
      cubicTo(s * 0.30f, s * 0.78f, s * 0.20f, s * 0.72f, s * 0.19f, s * 0.42f)
      close()
    }
  val cupPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        LinearGradient(
          s * 0.19f,
          0f,
          s * 0.73f,
          0f,
          0xFFF5F7F9.toInt(),
          0xFFB6BFC5.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  canvas.drawPath(cupPath, cupPaint)

  // Rim & espresso liquid
  val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F9FA.toInt() }
  canvas.drawOval(RectF(s * 0.19f, s * 0.36f, s * 0.73f, s * 0.49f), rimPaint)
  val coffeePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        RadialGradient(
          s * 0.44f,
          s * 0.41f,
          s * 0.22f,
          0xFF6B4229.toInt(),
          0xFF331C10.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  canvas.drawOval(RectF(s * 0.23f, s * 0.385f, s * 0.69f, s * 0.465f), coffeePaint)

  return bitmap
}

private fun createPizzaSliceBitmap(sizePx: Int): Bitmap {
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val s = sizePx.toFloat()

  // Melted cheese triangle pointing down-right
  val slicePath =
    Path().apply {
      moveTo(s * 0.17f, s * 0.28f)
      lineTo(s * 0.56f, s * 0.12f)
      lineTo(s * 0.84f, s * 0.83f)
      close()
    }
  val cheesePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        LinearGradient(
          s * 0.20f,
          s * 0.20f,
          s * 0.80f,
          s * 0.80f,
          0xFFFFC94A.toInt(),
          0xFFE89828.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  canvas.drawPath(slicePath, cheesePaint)

  // Subtle sauce border under crust
  val saucePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFC73D24.toInt()
      style = Paint.Style.STROKE
      strokeWidth = s * 0.055f
      strokeCap = Paint.Cap.ROUND
    }
  canvas.drawLine(s * 0.20f, s * 0.30f, s * 0.56f, s * 0.15f, saucePaint)

  // Golden baked crust
  val crustPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader =
        LinearGradient(
          s * 0.14f,
          s * 0.26f,
          s * 0.58f,
          s * 0.10f,
          0xFFC67A37.toInt(),
          0xFFDF9B52.toInt(),
          Shader.TileMode.CLAMP,
        )
      style = Paint.Style.STROKE
      strokeWidth = s * 0.135f
      strokeCap = Paint.Cap.ROUND
    }
  canvas.drawLine(s * 0.16f, s * 0.27f, s * 0.56f, s * 0.12f, crustPaint)

  // Pepperoni slices
  val pepperoniPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB82B21.toInt() }
  val pepHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD94B38.toInt() }
  val pepperonis =
    listOf(Triple(0.38f, 0.36f, 0.085f), Triple(0.56f, 0.42f, 0.075f), Triple(0.63f, 0.62f, 0.07f))
  for ((px, py, r) in pepperonis) {
    canvas.drawCircle(s * px, s * py, s * r, pepperoniPaint)
    canvas.drawCircle(s * (px - 0.015f), s * (py - 0.015f), s * r * 0.55f, pepHighlight)
  }

  return bitmap
}
