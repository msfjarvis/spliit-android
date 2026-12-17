/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.wear

import android.annotation.SuppressLint
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal val Context.wearDataStore by preferencesDataStore("wear_group")

internal data class WearGroup(
  val instance: String,
  val id: String,
  val name: String,
  val currencyCode: String?,
  val currencySymbol: String,
  val participants: List<WearParticipant>,
)

internal data class WearParticipant(val id: String, val name: String)

internal fun normalizeInstanceBaseUrl(value: String): String {
  val instance = value.trim().trimEnd('/')
  val parsed = URI(instance)
  require(
    parsed.scheme.equals("https", true) &&
      !parsed.host.isNullOrBlank() &&
      parsed.rawUserInfo == null &&
      parsed.rawQuery == null &&
      parsed.rawFragment == null
  ) {
    "Use an HTTPS instance base URL without credentials, query, or fragment."
  }
  return instance
}

internal data class RecentExpense(
  val id: String,
  val title: String,
  val amount: Long,
  val expenseDate: String,
  val createdAt: String,
  val payer: String,
  val isReimbursement: Boolean,
)

internal fun recentExpenses(expenses: List<RecentExpense>, limit: Int = 4): List<RecentExpense> =
  expenses
    .sortedWith(
      compareByDescending<RecentExpense> { it.expenseDate }
        .thenByDescending { it.createdAt }
        .thenBy { it.id }
    )
    .take(limit)

internal fun decodeRecentExpenses(
  expenses: kotlinx.serialization.json.JsonArray
): List<RecentExpense> = expenses.map { value ->
  val expense = value.jsonObject
  RecentExpense(
    id = expense.getValue("id").jsonPrimitive.content,
    title = expense.getValue("title").jsonPrimitive.content,
    amount = expense.getValue("amount").jsonPrimitive.content.toLong(),
    expenseDate = expense.getValue("expenseDate").jsonPrimitive.content,
    createdAt = expense.getValue("createdAt").jsonPrimitive.content,
    payer = expense.getValue("paidBy").jsonObject.getValue("name").jsonPrimitive.content,
    isReimbursement = expense.getValue("isReimbursement").jsonPrimitive.content.toBoolean(),
  )
}

internal enum class RefreshOutcome {
  UPDATED,
  TRANSIENT_FAILURE,
  PERMANENT_FAILURE,
}

internal data class WearSnapshot(
  val instance: String = "",
  val groupId: String = "",
  val groupName: String = "",
  val currencyCode: String = "",
  val currencySymbol: String = "",
  val participantId: String = "",
  val participantName: String = "",
  val participantBalance: Long? = null,
  val recentExpenses: List<RecentExpense> = emptyList(),
  val updatedAt: Long? = null,
  val isFresh: Boolean = false,
  val error: String? = null,
  val selectionVersion: Long = 0,
)

internal class WearRepository(private val context: Context) {
  val snapshots: Flow<WearSnapshot> =
    context.wearDataStore.data.map { p ->
      WearSnapshot(
        instance = p[INSTANCE].orEmpty(),
        groupId = p[GROUP_ID].orEmpty(),
        groupName = p[GROUP_NAME].orEmpty(),
        currencyCode = p[CURRENCY_CODE].orEmpty(),
        currencySymbol = p[CURRENCY_SYMBOL].orEmpty(),
        participantId = p[PARTICIPANT_ID].orEmpty(),
        participantName = p[PARTICIPANT_NAME].orEmpty(),
        participantBalance = p[PARTICIPANT_BALANCE],
        recentExpenses = decodeExpenses(p[RECENT_EXPENSES]),
        updatedAt = p[UPDATED_AT],
        isFresh = p[IS_FRESH] ?: false,
        error = p[ERROR],
        selectionVersion = p[SELECTION_VERSION] ?: 0,
      )
    }

  suspend fun snapshot(): WearSnapshot = snapshots.first()

  suspend fun saveSelection(group: WearGroup, participant: WearParticipant) {
    context.wearDataStore.edit { p ->
      p[INSTANCE] = group.instance
      p[GROUP_ID] = group.id
      p[GROUP_NAME] = group.name
      p[CURRENCY_CODE] = group.currencyCode.orEmpty()
      p[CURRENCY_SYMBOL] = group.currencySymbol
      p[SELECTION_VERSION] = (p[SELECTION_VERSION] ?: 0) + 1
      p[PARTICIPANT_ID] = participant.id
      p[PARTICIPANT_NAME] = participant.name
      p.remove(RECENT_EXPENSES)
      p.remove(PARTICIPANT_BALANCE)
      p.remove(UPDATED_AT)
      p[IS_FRESH] = false
      p.remove(ERROR)
    }
    RecentExpensesWidget().triggerUpdateAll(context)
    ParticipantBalanceWidget().triggerUpdateAll(context)
    WidgetRefresh.schedule(context)
  }

  @SuppressLint("RawDispatchersUse")
  suspend fun inspect(instanceUrl: String, groupId: String): WearGroup =
    withContext(Dispatchers.IO) {
      require(groupId.isNotBlank()) { "Group ID must not be blank." }
      val instance = normalizeInstanceBaseUrl(instanceUrl)
      val data = request(instance, "groups.getDetails", input("groupId" to groupId))
      val group = data.getValue("group").jsonObject
      val participants =
        group.getValue("participants").jsonArray.map { value ->
          val person = value.jsonObject
          WearParticipant(
            person.getValue("id").jsonPrimitive.content,
            person.getValue("name").jsonPrimitive.content,
          )
        }
      WearGroup(
        instance = instance,
        id = groupId,
        name = group.getValue("name").jsonPrimitive.content,
        currencyCode = decodeCurrencyCode(group["currencyCode"]),
        currencySymbol = group["currency"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        participants = participants,
      )
    }

  @SuppressLint("RawDispatchersUse")
  suspend fun refresh(): RefreshOutcome = refreshMutex.withLock {
    withContext(Dispatchers.IO) {
      val current = snapshot()
      if (
        current.instance.isBlank() || current.groupId.isBlank() || current.participantId.isBlank()
      ) {
        return@withContext RefreshOutcome.PERMANENT_FAILURE
      }
      context.wearDataStore.edit { p ->
        if (p[SELECTION_VERSION] == current.selectionVersion) p[IS_FRESH] = false
      }
      try {
        val details =
          request(current.instance, "groups.getDetails", input("groupId" to current.groupId))
            .getValue("group")
            .jsonObject
        val participant =
          details
            .getValue("participants")
            .jsonArray
            .map { it.jsonObject }
            .firstOrNull { it.getValue("id").jsonPrimitive.content == current.participantId }
            ?: throw InvalidParticipantException()
        val balances =
          request(current.instance, "groups.balances.list", input("groupId" to current.groupId))
        val expenses =
          decodeRecentExpenses(
            request(
                current.instance,
                "groups.expenses.list",
                buildJsonObject {
                  put("groupId", JsonPrimitive(current.groupId))
                  put("cursor", JsonPrimitive(0))
                  put("limit", JsonPrimitive(20))
                },
              )
              .getValue("expenses")
              .jsonArray
          )
        val recent = recentExpenses(expenses)
        val balance =
          decodeParticipantBalance(
            balances.getValue("balances").jsonObject,
            current.participantId,
          )
        var selectionChanged = false
        context.wearDataStore.edit { p ->
          if (
            !selectionMatches(
              current,
              p[INSTANCE],
              p[GROUP_ID],
              p[PARTICIPANT_ID],
              p[SELECTION_VERSION] ?: 0,
            )
          ) {
            selectionChanged = true
            return@edit
          }
          p[GROUP_NAME] = details.getValue("name").jsonPrimitive.content
          p[CURRENCY_CODE] = decodeCurrencyCode(details["currencyCode"]).orEmpty()
          p[CURRENCY_SYMBOL] = details["currency"]?.jsonPrimitive?.contentOrNull.orEmpty()
          p[PARTICIPANT_NAME] = participant.getValue("name").jsonPrimitive.content
          p[RECENT_EXPENSES] = encodeExpenses(recent)
          p[PARTICIPANT_BALANCE] = balance
          p[UPDATED_AT] = System.currentTimeMillis()
          p[IS_FRESH] = true
          p.remove(ERROR)
        }
        if (selectionChanged) RefreshOutcome.PERMANENT_FAILURE else RefreshOutcome.UPDATED
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Exception) {
        context.wearDataStore.edit { p ->
          if (
            selectionMatches(
              current,
              p[INSTANCE],
              p[GROUP_ID],
              p[PARTICIPANT_ID],
              p[SELECTION_VERSION] ?: 0,
            )
          ) {
            if (error is InvalidParticipantException) {
              p.remove(RECENT_EXPENSES)
              p.remove(PARTICIPANT_BALANCE)
              p.remove(PARTICIPANT_ID)
              p.remove(PARTICIPANT_NAME)
              p.remove(UPDATED_AT)
            }
            p[IS_FRESH] = false
            p[ERROR] =
              context.getString(
                if (error is InvalidParticipantException) R.string.invalid_participant
                else R.string.sync_failed_detail
              )
          }
        }
        if (error is InvalidParticipantException || !isTransientRefreshError(error)) {
          RefreshOutcome.PERMANENT_FAILURE
        } else {
          RefreshOutcome.TRANSIENT_FAILURE
        }
      }
    }
  }

  private fun input(vararg values: Pair<String, String>) = buildJsonObject {
    values.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
  }

  private fun request(baseUrl: String, procedure: String, fields: JsonObject): JsonObject {
    val payload = buildJsonObject { put("json", fields) }.toString()
    val encoded = URLEncoder.encode(payload, StandardCharsets.UTF_8.name())
    val connection =
      (URL("${baseUrl.trimEnd('/')}/api/trpc/$procedure?input=$encoded").openConnection()
          as HttpURLConnection)
        .apply {
          requestMethod = "GET"
          connectTimeout = 15_000
          readTimeout = 20_000
          setRequestProperty("Accept", "application/json")
          useCaches = false
        }
    try {
      val status = connection.responseCode
      val body =
        (if (status in 200..299) connection.inputStream else connection.errorStream)
          ?.bufferedReader(StandardCharsets.UTF_8)
          ?.use { it.readText() }
          .orEmpty()
      if (status !in 200..299) throw HttpResponseException(status, body.take(300))
      val root = Json.parseToJsonElement(body).jsonObject
      return root
        .getValue("result")
        .jsonObject
        .getValue("data")
        .jsonObject
        .getValue("json")
        .jsonObject
    } finally {
      connection.disconnect()
    }
  }

  private fun parseGroupLink(value: String): Pair<String, String> {
    val uri = URI(value.trim())
    require(uri.scheme.equals("https", true) && uri.host != null && uri.rawUserInfo == null) {
      "Use an HTTPS Spliit group link."
    }
    val parts = uri.path.split('/').filter(String::isNotBlank)
    val groupIndex = parts.indexOf("groups")
    require(groupIndex >= 0 && groupIndex + 1 < parts.size) {
      "Link must include /groups/{groupId}."
    }
    val prefix = parts.take(groupIndex).joinToString("/", prefix = if (groupIndex > 0) "/" else "")
    return "https://${uri.rawAuthority.lowercase()}$prefix" to parts[groupIndex + 1]
  }

  companion object {
    private val INSTANCE = stringPreferencesKey("instance")
    private val GROUP_ID = stringPreferencesKey("group_id")
    private val GROUP_NAME = stringPreferencesKey("group_name")
    private val CURRENCY_CODE = stringPreferencesKey("currency_code")
    private val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
    private val PARTICIPANT_ID = stringPreferencesKey("participant_id")
    private val PARTICIPANT_NAME = stringPreferencesKey("participant_name")
    private val RECENT_EXPENSES = stringPreferencesKey("recent_expenses")
    private val PARTICIPANT_BALANCE = longPreferencesKey("participant_balance")
    private val UPDATED_AT = longPreferencesKey("updated_at")
    private val IS_FRESH = booleanPreferencesKey("is_fresh")
    private val SELECTION_VERSION = longPreferencesKey("selection_version")
    private val ERROR = stringPreferencesKey("error")
    private val refreshMutex = Mutex()

    internal fun encodeExpenses(expenses: List<RecentExpense>): String = buildJsonArray {
      expenses.forEach { expense ->
        add(
          buildJsonObject {
            put("id", JsonPrimitive(expense.id))
            put("title", JsonPrimitive(expense.title))
            put("amount", JsonPrimitive(expense.amount))
            put("expenseDate", JsonPrimitive(expense.expenseDate))
            put("createdAt", JsonPrimitive(expense.createdAt))
            put("payer", JsonPrimitive(expense.payer))
            put("isReimbursement", JsonPrimitive(expense.isReimbursement))
          }
        )
      }
    }
      .toString()

    internal fun decodeExpenses(value: String?): List<RecentExpense> =
      try {
        Json.parseToJsonElement(value ?: "[]").jsonArray.map { item ->
          val expense = item.jsonObject
          RecentExpense(
            id = expense.getValue("id").jsonPrimitive.content,
            title = expense.getValue("title").jsonPrimitive.content,
            amount = expense.getValue("amount").jsonPrimitive.content.toLong(),
            expenseDate = expense.getValue("expenseDate").jsonPrimitive.content,
            createdAt = expense.getValue("createdAt").jsonPrimitive.content,
            payer = expense.getValue("payer").jsonPrimitive.content,
            isReimbursement = expense.getValue("isReimbursement").jsonPrimitive.content.toBoolean(),
          )
        }
      } catch (_: IllegalArgumentException) {
        emptyList()
      } catch (_: IllegalStateException) {
        emptyList()
      } catch (_: NoSuchElementException) {
        emptyList()
      }
  }
}

internal class RefreshWearDataWorker(context: Context, params: WorkerParameters) :
  CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val outcome = WearRepository(applicationContext).refresh()
    RecentExpensesWidget().triggerUpdateAll(applicationContext)
    ParticipantBalanceWidget().triggerUpdateAll(applicationContext)
    return if (outcome == RefreshOutcome.TRANSIENT_FAILURE) Result.retry() else Result.success()
  }
}

internal object WidgetRefresh {
  fun schedule(context: Context) {
    val work = WorkManager.getInstance(context)
    work.enqueueUniqueWork(
      "wear-data-refresh",
      ExistingWorkPolicy.REPLACE,
      OneTimeWorkRequestBuilder<RefreshWearDataWorker>().build(),
    )
    work.enqueueUniquePeriodicWork(
      "wear-data-periodic",
      ExistingPeriodicWorkPolicy.UPDATE,
      PeriodicWorkRequestBuilder<RefreshWearDataWorker>(6, TimeUnit.HOURS).build(),
    )
  }
}

internal fun decodeParticipantBalance(balances: JsonObject, participantId: String): Long {
  val entry = balances[participantId] ?: return 0L
  return entry.jsonObject.getValue("total").jsonPrimitive.content.toLong()
}

internal fun isTransientRefreshError(error: Exception): Boolean =
  when (error) {
    is HttpResponseException -> error.status == 408 || error.status == 429 || error.status >= 500
    is IOException -> true
    else -> false
  }

internal fun selectionMatches(
  snapshot: WearSnapshot,
  instance: String?,
  groupId: String?,
  participantId: String?,
  selectionVersion: Long,
): Boolean =
  snapshot.instance == instance &&
    snapshot.groupId == groupId &&
    snapshot.participantId == participantId &&
    snapshot.selectionVersion == selectionVersion

internal fun decodeCurrencyCode(value: kotlinx.serialization.json.JsonElement?): String? =
  value?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)

internal fun formatMoney(minor: Long, currencyCode: String?, currencySymbol: String): String {
  val code =
    currencyCode
      ?.trim()
      ?.takeIf { it.isNotEmpty() }
      ?.let { value ->
        try {
          Currency.getInstance(value)
        } catch (_: IllegalArgumentException) {
          null
        }
      }
  val digits = code?.defaultFractionDigits?.coerceAtLeast(0) ?: 2
  val format = NumberFormat.getCurrencyInstance(Locale.getDefault()) as DecimalFormat
  format.minimumFractionDigits = digits
  format.maximumFractionDigits = digits
  if (code != null) {
    format.currency = code
  } else {
    format.decimalFormatSymbols =
      format.decimalFormatSymbols.apply {
        setCurrencySymbol(
          currencySymbol.ifBlank { currencyCode?.takeIf(String::isNotBlank).orEmpty() }
        )
      }
  }
  return format.format(java.math.BigDecimal.valueOf(minor, digits))
}

private class HttpResponseException(val status: Int, message: String) : IOException(message)

private class InvalidParticipantException :
  IOException("Selected participant is no longer in this group. Choose a participant again.")
