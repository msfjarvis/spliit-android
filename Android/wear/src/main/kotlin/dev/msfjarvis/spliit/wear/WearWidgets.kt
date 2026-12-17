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
import androidx.compose.remote.creation.compose.action.rememberPendingIntentAction
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteArrangement
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteColumn
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.background
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.modifier.padding
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.glance.wear.AssociateWithGlanceWearWidget
import androidx.glance.wear.GlanceWearWidget
import androidx.glance.wear.GlanceWearWidgetService
import androidx.glance.wear.WearWidgetData
import androidx.glance.wear.WearWidgetDocument
import androidx.glance.wear.core.ContainerInfo
import androidx.glance.wear.core.WearWidgetParams
import androidx.glance.wear.tooling.preview.RectangularAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.RoundAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.SquircleAllWidgetPreviewParams
import androidx.glance.wear.tooling.preview.WearWidgetPreview
import androidx.wear.compose.remote.material3.RemoteText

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
