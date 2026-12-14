/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.activity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Activity kinds recognized by this client; future server values are retained as [UNKNOWN]. */
enum class ActivityType {
  UPDATE_GROUP,
  CREATE_EXPENSE,
  UPDATE_EXPENSE,
  DELETE_EXPENSE,
  UNKNOWN,
}

data class GroupActivity(
  val id: String,
  val groupId: String,
  val time: Instant,
  val type: ActivityType,
  val participantId: String?,
  val expenseId: String?,
  /** Historical title recorded in the activity's `data`, not the expense's current title. */
  val title: String?,
  /** True only when the server included a non-null expense reference. */
  val expenseStillExists: Boolean,
)

data class ActivitiesPage(
  val activities: List<GroupActivity>,
  val hasMore: Boolean,
  val nextCursor: Int,
)

/** Builds the input for `groups.activities.list`, which uses offset pagination. */
object ActivityEndpoints {
  const val ACTIVITIES_LIST = "groups.activities.list"
  const val DEFAULT_PAGE_SIZE = 20

  fun activitiesInput(groupId: String, cursor: Int = 0, limit: Int = DEFAULT_PAGE_SIZE): String {
    require(cursor >= 0) { "cursor must not be negative" }
    require(limit > 0) { "limit must be positive" }
    return buildJsonObject {
      put(
        "json",
        buildJsonObject {
          put("groupId", JsonPrimitive(groupId))
          put("cursor", JsonPrimitive(cursor))
          put("limit", JsonPrimitive(limit))
        },
      )
    }
      .toString()
  }
}

/** A direct, synchronous read of the Spliit tRPC activity procedure. Call off the main thread. */
class ActivityLogRepository(private val baseUrl: String) {
  fun page(
    groupId: String,
    cursor: Int = 0,
    limit: Int = ActivityEndpoints.DEFAULT_PAGE_SIZE,
  ): ActivitiesPage {
    val input = ActivityEndpoints.activitiesInput(groupId, cursor, limit)
    val url =
      URL(
        "${baseUrl.trimEnd('/')}/api/trpc/${ActivityEndpoints.ACTIVITIES_LIST}?input=${percentEncode(input)}"
      )
    val connection =
      (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 20_000
        readTimeout = 30_000
        setRequestProperty("Accept", "application/json")
        useCaches = false
      }
    try {
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
      check(status in 200..299) { "Activity request failed (HTTP $status)" }
      return decodeActivitiesPage(body)
    } finally {
      connection.disconnect()
    }
  }

  private fun percentEncode(value: String): String = buildString {
    val hex = "0123456789ABCDEF"
    value.toByteArray(StandardCharsets.UTF_8).forEach { byte ->
      val char = byte.toInt() and 0xff
      if (
        char in 'a'.code..'z'.code ||
          char in 'A'.code..'Z'.code ||
          char in '0'.code..'9'.code ||
          char in listOf('-'.code, '.'.code, '_'.code, '~'.code)
      ) {
        append(char.toChar())
      } else {
        append('%').append(hex[char ushr 4]).append(hex[char and 15])
      }
    }
  }
}

fun decodeActivitiesPage(body: String): ActivitiesPage {
  val data =
    Json.parseToJsonElement(body)
      .jsonObject
      .getValue("result")
      .jsonObject
      .getValue("data")
      .jsonObject
      .getValue("json")
      .jsonObject
  return ActivitiesPage(
    activities = data.getValue("activities").jsonArray.map { it.jsonObject.toActivity() },
    hasMore = data.getValue("hasMore").jsonPrimitive.content.toBooleanStrict(),
    nextCursor = data.getValue("nextCursor").jsonPrimitive.int,
  )
}

private fun JsonObject.toActivity(): GroupActivity {
  val typeName = getValue("activityType").jsonPrimitive.content
  return GroupActivity(
    id = getValue("id").jsonPrimitive.content,
    groupId = getValue("groupId").jsonPrimitive.content,
    time = Instant.parse(getValue("time").jsonPrimitive.content),
    type = ActivityType.entries.firstOrNull { it.name == typeName } ?: ActivityType.UNKNOWN,
    participantId = nullableString("participantId"),
    expenseId = nullableString("expenseId"),
    title = nullableString("data"),
    expenseStillExists = this["expense"] is JsonObject,
  )
}

private fun JsonObject.nullableString(key: String): String? =
  when (val value: JsonElement? = this[key]) {
    null,
    JsonNull -> null
    else -> value.jsonPrimitive.content
  }

enum class ActivityDateBucket {
  TODAY,
  YESTERDAY,
  EARLIER_THIS_WEEK,
  LAST_WEEK,
  EARLIER_THIS_MONTH,
  LAST_MONTH,
  EARLIER_THIS_YEAR,
  LAST_YEAR,
  OLDER,
}

data class ActivitySection(val bucket: ActivityDateBucket, val activities: List<GroupActivity>)

/** Buckets newest-first using the device calendar, matching the iOS/web activity grouping. */
fun activitySections(
  activities: List<GroupActivity>,
  now: Instant = Instant.now(),
  zone: ZoneId = ZoneId.systemDefault(),
  locale: Locale = Locale.getDefault(),
): List<ActivitySection> {
  val today = now.atZone(zone).toLocalDate()
  val weekFields = WeekFields.of(locale)
  val grouped =
    activities
      .filter { it.type != ActivityType.UNKNOWN }
      .groupBy { activity ->
        val date = activity.time.atZone(zone).toLocalDate()
        when {
          date >= today -> ActivityDateBucket.TODAY
          date == today.minusDays(1) -> ActivityDateBucket.YESTERDAY
          date.weekKey(weekFields) == today.weekKey(weekFields) ->
            ActivityDateBucket.EARLIER_THIS_WEEK
          date.weekKey(weekFields) == today.minusWeeks(1).weekKey(weekFields) ->
            ActivityDateBucket.LAST_WEEK
          date.year == today.year && date.month == today.month ->
            ActivityDateBucket.EARLIER_THIS_MONTH
          date.year == today.minusMonths(1).year && date.month == today.minusMonths(1).month ->
            ActivityDateBucket.LAST_MONTH
          date.year == today.year -> ActivityDateBucket.EARLIER_THIS_YEAR
          date.year == today.minusYears(1).year -> ActivityDateBucket.LAST_YEAR
          else -> ActivityDateBucket.OLDER
        }
      }
  return ActivityDateBucket.entries.mapNotNull { bucket ->
    grouped[bucket]?.let { ActivitySection(bucket, it) }
  }
}

private fun LocalDate.weekKey(fields: WeekFields): Pair<Int, Int> =
  get(fields.weekBasedYear()) to get(fields.weekOfWeekBasedYear())

/** Immutable screen state. Network ownership remains with the caller/ViewModel. */
data class ActivityLogUiState(
  val sections: List<ActivitySection> = emptyList(),
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = false,
  val error: ActivityLogError? = null,
)

enum class ActivityLogError {
  GROUP,
  ACTIVITY,
}

data class ActivityLogStrings(
  val activityTitle: String,
  val groupLoadError: String,
  val activityLoadError: String,
  val serverNoResponse: String,
  val tryAgain: String,
  val emptyTitle: String,
  val emptyDescription: String,
  val refresh: String,
  val loadMore: String,
  val loadingMore: String,
  val someone: String,
  val today: String,
  val yesterday: String,
  val earlierThisWeek: String,
  val lastWeek: String,
  val earlierThisMonth: String,
  val lastMonth: String,
  val earlierThisYear: String,
  val lastYear: String,
  val older: String,
  val added: (who: String, title: String) -> String,
  val updated: (who: String, title: String) -> String,
  val deleted: (who: String, title: String) -> String,
  val changedGroup: (who: String) -> String,
  val opensExpense: String,
)

/**
 * State-hoisted activity screen; data, retry, pagination and expense navigation are caller-owned.
 */
@Composable
fun ActivityLogScreen(
  state: ActivityLogUiState,
  strings: ActivityLogStrings,
  participantNames: Map<String, String>,
  onRetry: () -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onExpenseClick: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  PullToRefreshBox(
    isRefreshing = state.isLoading,
    onRefresh = onRefresh,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(Modifier.fillMaxSize()) {
      when {
        state.isLoading ->
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        state.error != null ->
          Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              if (state.error == ActivityLogError.GROUP) strings.groupLoadError
              else strings.activityLoadError
            )
            Text(strings.serverNoResponse, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onRetry) { Text(strings.tryAgain) }
          }
        state.sections.isEmpty() ->
          Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.emptyTitle, style = MaterialTheme.typography.titleMedium)
            Text(strings.emptyDescription, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        else ->
          LazyColumn(Modifier.fillMaxSize()) {
            state.sections.forEach { section ->
              item(key = "bucket-${section.bucket.name}") {
                Text(
                  strings.label(section.bucket),
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                )
              }
              items(section.activities, key = { it.id }) { activity ->
                val who = activity.participantId?.let(participantNames::get) ?: strings.someone
                val summary = strings.summary(activity, who)
                val opens =
                  activity.expenseStillExists &&
                    activity.expenseId != null &&
                    onExpenseClick != null
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .then(
                        if (opens) Modifier.clickableActivity { onExpenseClick(activity.expenseId) }
                        else Modifier
                      )
                      .padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Column(Modifier.weight(1f)) {
                    Text(summary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      formatActivityTime(activity.time, section.bucket),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (opens)
                      Text(
                        strings.opensExpense,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                  }
                }
                HorizontalDivider()
              }
            }
            if (state.isLoadingMore)
              item(key = "activity-loading-more") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator()
                }
              }
            if (state.hasMore && !state.isLoadingMore)
              item(key = "activity-more") {
                TextButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                  Text(strings.loadMore)
                }
              }
          }
      }
    }
  }
}

private fun ActivityLogStrings.label(bucket: ActivityDateBucket): String =
  when (bucket) {
    ActivityDateBucket.TODAY -> today
    ActivityDateBucket.YESTERDAY -> yesterday
    ActivityDateBucket.EARLIER_THIS_WEEK -> earlierThisWeek
    ActivityDateBucket.LAST_WEEK -> lastWeek
    ActivityDateBucket.EARLIER_THIS_MONTH -> earlierThisMonth
    ActivityDateBucket.LAST_MONTH -> lastMonth
    ActivityDateBucket.EARLIER_THIS_YEAR -> earlierThisYear
    ActivityDateBucket.LAST_YEAR -> lastYear
    ActivityDateBucket.OLDER -> older
  }

private fun ActivityLogStrings.summary(activity: GroupActivity, who: String): String {
  val title = activity.title.orEmpty()
  return when (activity.type) {
    ActivityType.CREATE_EXPENSE -> added(who, title)
    ActivityType.UPDATE_EXPENSE -> updated(who, title)
    ActivityType.DELETE_EXPENSE -> deleted(who, title)
    ActivityType.UPDATE_GROUP -> changedGroup(who)
    ActivityType.UNKNOWN -> ""
  }
}

private fun formatActivityTime(time: Instant, bucket: ActivityDateBucket): String {
  val date = Date.from(time)
  val timeText = DateFormat.getTimeInstance(DateFormat.SHORT).format(date)
  return if (bucket == ActivityDateBucket.TODAY || bucket == ActivityDateBucket.YESTERDAY) timeText
  else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date)
}

private fun Modifier.clickableActivity(onClick: () -> Unit): Modifier = clickable(onClick = onClick)
