/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER
import androidx.wear.protolayout.LayoutElementBuilders.HORIZONTAL_ALIGN_START
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Row
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.TEXT_ALIGN_CENTER
import androidx.wear.protolayout.LayoutElementBuilders.TEXT_ALIGN_END
import androidx.wear.protolayout.LayoutElementBuilders.TEXT_ALIGN_START
import androidx.wear.protolayout.LayoutElementBuilders.VERTICAL_ALIGN_CENTER
import androidx.wear.protolayout.ModifiersBuilders.Clickable
import androidx.wear.protolayout.ResourceBuilders.AndroidImageResourceByResId
import androidx.wear.protolayout.ResourceBuilders.ImageResource
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.TimelineBuilders.TimelineEntry
import androidx.wear.protolayout.material3.ButtonDefaults.filledButtonColors
import androidx.wear.protolayout.material3.ColorScheme
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.PrimaryLayoutMargins.Companion.MIN_PRIMARY_LAYOUT_MARGIN
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.icon
import androidx.wear.protolayout.material3.materialScopeWithResources
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.LayoutModifier
import androidx.wear.protolayout.modifiers.background
import androidx.wear.protolayout.modifiers.border
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.modifiers.clip
import androidx.wear.protolayout.modifiers.padding
import androidx.wear.protolayout.modifiers.toProtoLayoutModifiers
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.argb
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tiles.tooling.preview.TilePreviewHelper
import androidx.wear.tooling.preview.devices.WearDevices

private fun Color.toLayoutColor(): LayoutColor = toArgb().argb

private val SpliitTileColorScheme =
  ColorScheme(
    primary = WidgetColors.Mint.toLayoutColor(),
    primaryDim = Color(0xFF63C992).toLayoutColor(),
    primaryContainer = WidgetColors.MintContainer.toLayoutColor(),
    onPrimary = Color(0xFF072417).toLayoutColor(),
    onPrimaryContainer = WidgetColors.MintBright.toLayoutColor(),
    secondary = Color(0xFFA7D8BE).toLayoutColor(),
    secondaryDim = Color(0xFF84B89D).toLayoutColor(),
    secondaryContainer = Color(0xFF24332C).toLayoutColor(),
    onSecondary = Color(0xFF102A1D).toLayoutColor(),
    onSecondaryContainer = Color(0xFFD5EFE0).toLayoutColor(),
    tertiary = WidgetColors.Amber.toLayoutColor(),
    tertiaryDim = Color(0xFFD9AE62).toLayoutColor(),
    tertiaryContainer = Color(0xFF3A2E1A).toLayoutColor(),
    onTertiary = Color(0xFF2B1F08).toLayoutColor(),
    onTertiaryContainer = Color(0xFFFFE4B5).toLayoutColor(),
    surfaceContainerLow = WidgetColors.CardBackground.toLayoutColor(),
    surfaceContainer = WidgetColors.RowSurface.toLayoutColor(),
    surfaceContainerHigh = Color(0xFF2B3137).toLayoutColor(),
    onSurface = WidgetColors.TextPrimary.toLayoutColor(),
    onSurfaceVariant = WidgetColors.TextSecondary.toLayoutColor(),
    outline = Color(0xFF566069).toLayoutColor(),
    outlineVariant = WidgetColors.Border.toLayoutColor(),
    background = WidgetColors.OledBlack.toLayoutColor(),
    onBackground = WidgetColors.TextPrimary.toLayoutColor(),
    error = WidgetColors.Coral.toLayoutColor(),
    errorDim = Color(0xFFC75B40).toLayoutColor(),
    errorContainer = WidgetColors.CoralContainer.toLayoutColor(),
    onError = Color(0xFF2D0E07).toLayoutColor(),
    onErrorContainer = Color(0xFFFFB5A0).toLayoutColor(),
  )

internal object WearTileUpdater {
  private const val TAG = "WearTileUpdater"

  fun requestAll(context: Context) {
    val appContext = context.applicationContext
    val updater = TileService.getUpdater(appContext)
    requestSafely(updater, RecentExpensesTileService::class.java, "RecentExpensesTileService")
    requestSafely(
      updater,
      ParticipantBalanceTileService::class.java,
      "ParticipantBalanceTileService",
    )
  }

  private fun requestSafely(
    updater: androidx.wear.tiles.TileUpdateRequester,
    serviceClass: Class<out TileService>,
    name: String,
  ) {
    try {
      updater.requestUpdate(serviceClass)
    } catch (error: Exception) {
      Log.w(TAG, "Failed to request tile update for $name", error)
    }
  }
}

class ParticipantBalanceTileService :
  Material3TileService(allowDynamicTheme = false, defaultColorScheme = SpliitTileColorScheme) {
  override suspend fun MaterialScope.tileResponse(requestParams: TileRequest): Tile {
    val snapshot = WearRepository(this@ParticipantBalanceTileService).snapshot()
    return buildSingleEntryTile(buildBalanceTileLayout(snapshot))
  }
}

class RecentExpensesTileService :
  Material3TileService(allowDynamicTheme = false, defaultColorScheme = SpliitTileColorScheme) {
  override suspend fun MaterialScope.tileResponse(requestParams: TileRequest): Tile {
    val snapshot = WearRepository(this@RecentExpensesTileService).snapshot()
    return buildSingleEntryTile(buildRecentExpensesTileLayout(snapshot))
  }
}

internal fun MaterialScope.buildSingleEntryTile(root: LayoutElement): Tile =
  Tile.Builder()
    .setResourcesVersion("1")
    .setFreshnessIntervalMillis(60 * 60 * 1000L)
    .setTileTimeline(
      Timeline.Builder()
        .addTimelineEntry(
          TimelineEntry.Builder()
            .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(root).build())
            .build()
        )
        .build()
    )
    .build()

private fun openWearHomeAction(context: Context): ActionBuilders.Action =
  ActionBuilders.LaunchAction.Builder()
    .setAndroidActivity(
      ActionBuilders.AndroidActivity.Builder()
        .setPackageName(context.packageName)
        .setClassName(WearHomeActivity::class.java.name)
        .build()
    )
    .build()

private fun openWearHomeClickable(context: Context, id: String): Clickable =
  Clickable.Builder().setId(id).setOnClick(openWearHomeAction(context)).build()

internal fun MaterialScope.buildBalanceTileLayout(snapshot: WearSnapshot): LayoutElement {
  val state = toBalanceWidgetUiState(context, snapshot)
  val openApp = openWearHomeClickable(context, id = "open_app_balance")
  val accentColor = state.tone.accent.toLayoutColor()
  val containerColor = state.tone.badgeContainer.toLayoutColor()
  val amountTypography =
    when {
      !state.hasLiveAmount -> Typography.TITLE_MEDIUM
      state.amountText.length >= 10 -> Typography.NUMERAL_SMALL
      state.amountText.length >= 8 -> Typography.NUMERAL_MEDIUM
      else -> Typography.NUMERAL_LARGE
    }
  val shrinkIncrements = if (state.hasLiveAmount) listOf(-2f, -4f, -6f, -8f) else listOf(-1f, -2f)

  return primaryLayout(
    onClick = openApp,
    margins = MIN_PRIMARY_LAYOUT_MARGIN,
    titleSlot = {
      text(
        text = context.getString(R.string.widget_balance).layoutString,
        maxLines = 1,
      )
    },
    mainSlot = {
      Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
        .addContent(
          Column.Builder()
            .setWidth(expand())
            .setHeight(wrap())
            .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
            .addContent(
              text(
                text = state.amountText.layoutString,
                typography = amountTypography,
                color = accentColor,
                maxLines = if (state.hasLiveAmount) 1 else 2,
                alignment = TEXT_ALIGN_CENTER,
                incrementsForTypographySize = shrinkIncrements,
              )
            )
            .addContent(Spacer.Builder().setWidth(dp(1f)).setHeight(dp(8f)).build())
            .addContent(
              Row.Builder()
                .setWidth(wrap())
                .setHeight(wrap())
                .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
                .addContent(
                  Box.Builder()
                    .setWidth(dp(22f))
                    .setHeight(dp(22f))
                    .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
                    .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
                    .setModifiers(
                      LayoutModifier.background(containerColor)
                        .border(0.75f, accentColor)
                        .clip(shapes.full)
                        .toProtoLayoutModifiers()
                    )
                    .addContent(
                      text(
                        text = state.initials.layoutString,
                        typography = Typography.BODY_EXTRA_SMALL,
                        color = accentColor,
                        maxLines = 1,
                        scalable = false,
                      )
                    )
                    .build()
                )
                .addContent(Spacer.Builder().setWidth(dp(6f)).setHeight(dp(1f)).build())
                .addContent(
                  text(
                    text = state.detailText.layoutString,
                    typography = Typography.BODY_SMALL,
                    color =
                      if (state.isStale) WidgetColors.Amber.toLayoutColor()
                      else colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    alignment = TEXT_ALIGN_START,
                  )
                )
                .build()
            )
            .build()
        )
        .build()
    },
    bottomSlot = {
      textEdgeButton(onClick = openApp, colors = filledButtonColors()) {
        text(text = state.actionLabel.layoutString)
      }
    },
  )
}

internal fun MaterialScope.buildRecentExpensesTileLayout(snapshot: WearSnapshot): LayoutElement {
  val state = toRecentExpensesWidgetUiState(context, snapshot)
  val openApp = openWearHomeClickable(context, id = "open_app_expenses")

  return primaryLayout(
    onClick = openApp,
    margins = MIN_PRIMARY_LAYOUT_MARGIN,
    titleSlot = {
      text(
        text = context.getString(R.string.widget_recent_expenses).layoutString,
        maxLines = 1,
      )
    },
    mainSlot = {
      Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
        .addContent(
          if (state.rows.isEmpty()) {
            Column.Builder()
              .setWidth(expand())
              .setHeight(wrap())
              .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
              .setModifiers(LayoutModifier.padding(start = 12f, end = 12f).toProtoLayoutModifiers())
              .addContent(
                text(
                  text = state.groupName.layoutString,
                  typography = Typography.TITLE_SMALL,
                  color = colorScheme.onSurface,
                  maxLines = 1,
                  alignment = TEXT_ALIGN_CENTER,
                )
              )
              .addContent(Spacer.Builder().setWidth(dp(1f)).setHeight(dp(4f)).build())
              .addContent(
                text(
                  text = state.statusMessage.orEmpty().layoutString,
                  typography = Typography.BODY_SMALL,
                  color = colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  alignment = TEXT_ALIGN_CENTER,
                )
              )
              .build()
          } else {
            val rowsColumn =
              Column.Builder()
                .setWidth(expand())
                .setHeight(wrap())
                .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
            state.rows.take(2).forEachIndexed { index, row ->
              if (index > 0) {
                rowsColumn.addContent(Spacer.Builder().setWidth(dp(1f)).setHeight(dp(6f)).build())
              }
              rowsColumn.addContent(buildExpensePillRow(row, id = "open_expense_row_$index"))
            }
            state.staleBanner?.let { banner ->
              rowsColumn.addContent(Spacer.Builder().setWidth(dp(1f)).setHeight(dp(4f)).build())
              rowsColumn.addContent(
                text(
                  text = banner.layoutString,
                  typography = Typography.BODY_EXTRA_SMALL,
                  color = WidgetColors.Amber.toLayoutColor(),
                  maxLines = 1,
                  alignment = TEXT_ALIGN_CENTER,
                )
              )
            }
            rowsColumn.build()
          }
        )
        .build()
    },
    bottomSlot = {
      textEdgeButton(onClick = openApp, colors = filledButtonColors()) {
        text(text = context.getString(R.string.tile_view_all).layoutString)
      }
    },
  )
}

private fun MaterialScope.buildExpensePillRow(row: ExpenseRowUiModel, id: String): LayoutElement {
  val accent =
    (if (row.isPositiveHighlight) WidgetColors.Mint else WidgetColors.Coral).toLayoutColor()
  val badgeBg =
    (if (row.isPositiveHighlight) WidgetColors.MintContainer else WidgetColors.CoralContainer)
      .toLayoutColor()
  val iconRes = if (row.isReimbursement) R.drawable.ic_widget_swap else R.drawable.ic_widget_receipt

  return Row.Builder()
    .setWidth(expand())
    .setHeight(dp(48f))
    .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
    .setModifiers(
      LayoutModifier.clickable(openWearHomeAction(context), id = id)
        .background(WidgetColors.RowSurface.toLayoutColor())
        .border(0.75f, WidgetColors.RowBorder.toLayoutColor())
        .clip(shapes.full)
        .padding(start = 7f, end = 12f)
        .toProtoLayoutModifiers()
    )
    .addContent(
      Box.Builder()
        .setWidth(dp(30f))
        .setHeight(dp(30f))
        .setHorizontalAlignment(HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(VERTICAL_ALIGN_CENTER)
        .setModifiers(LayoutModifier.background(badgeBg).clip(shapes.full).toProtoLayoutModifiers())
        .addContent(
          icon(
            resource =
              ImageResource.Builder()
                .setAndroidResourceByResId(
                  AndroidImageResourceByResId.Builder().setResourceId(iconRes).build()
                )
                .build(),
            width = dp(15f),
            height = dp(15f),
            tintColor = accent,
          )
        )
        .build()
    )
    .addContent(Spacer.Builder().setWidth(dp(7f)).setHeight(dp(1f)).build())
    .addContent(
      Column.Builder()
        .setWidth(expand())
        .setHeight(wrap())
        .setHorizontalAlignment(HORIZONTAL_ALIGN_START)
        .addContent(
          text(
            text = row.title.layoutString,
            typography = Typography.LABEL_MEDIUM,
            color = colorScheme.onSurface,
            maxLines = 1,
            alignment = TEXT_ALIGN_START,
          )
        )
        .addContent(
          text(
            text = row.subtitle.layoutString,
            typography = Typography.BODY_EXTRA_SMALL,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            alignment = TEXT_ALIGN_START,
          )
        )
        .build()
    )
    .addContent(Spacer.Builder().setWidth(dp(6f)).setHeight(dp(1f)).build())
    .addContent(
      text(
        text = row.amountText.layoutString,
        typography = Typography.LABEL_SMALL,
        color = accent,
        maxLines = 1,
        alignment = TEXT_ALIGN_END,
      )
    )
    .build()
}

// --- Tile previews ---

@Preview(device = WearDevices.LARGE_ROUND, name = "Balance Tile • Large Round")
fun balanceTilePreview(context: Context): TilePreviewData = TilePreviewData { request ->
  TilePreviewHelper.singleTimelineEntryTileBuilder(
      materialScopeWithResources(
        context = context,
        protoLayoutScope = request.scope,
        deviceConfiguration = request.deviceConfiguration,
        allowDynamicTheme = false,
        defaultColorScheme = SpliitTileColorScheme,
      ) {
        buildBalanceTileLayout(PreviewRealWatchSnapshot)
      }
    )
    .build()
}

@Preview(device = WearDevices.LARGE_ROUND, name = "Balance Tile • Positive")
fun balanceTilePositivePreview(context: Context): TilePreviewData = TilePreviewData { request ->
  TilePreviewHelper.singleTimelineEntryTileBuilder(
      materialScopeWithResources(
        context = context,
        protoLayoutScope = request.scope,
        deviceConfiguration = request.deviceConfiguration,
        allowDynamicTheme = false,
        defaultColorScheme = SpliitTileColorScheme,
      ) {
        buildBalanceTileLayout(PreviewSampleSnapshot)
      }
    )
    .build()
}

@Preview(device = WearDevices.LARGE_ROUND, name = "Recent Expenses Tile • Large Round")
fun recentExpensesTilePreview(context: Context): TilePreviewData = TilePreviewData { request ->
  TilePreviewHelper.singleTimelineEntryTileBuilder(
      materialScopeWithResources(
        context = context,
        protoLayoutScope = request.scope,
        deviceConfiguration = request.deviceConfiguration,
        allowDynamicTheme = false,
        defaultColorScheme = SpliitTileColorScheme,
      ) {
        buildRecentExpensesTileLayout(PreviewRealWatchSnapshot)
      }
    )
    .build()
}
