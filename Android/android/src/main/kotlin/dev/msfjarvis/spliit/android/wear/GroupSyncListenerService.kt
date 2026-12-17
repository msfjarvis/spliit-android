/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dev.msfjarvis.spliit.android.SpliitApplication
import kotlinx.coroutines.CancellationException

/** Responds to a watch's fresh-install or recovery request with the full current snapshot. */
class GroupSyncListenerService : WearableListenerService() {
  override fun onMessageReceived(messageEvent: MessageEvent) {
    if (messageEvent.path == REQUEST_GROUPS_PATH) {
      val requestId = messageEvent.data.toString(Charsets.UTF_8)
      val work =
        OneTimeWorkRequestBuilder<GroupSyncRequestWorker>()
          .setInputData(workDataOf(REQUEST_ID_INPUT to requestId))
          .build()
      // Distinct requests must each get their own response; replacing pending work drops IDs.
      WorkManager.getInstance(applicationContext)
        .enqueueUniqueWork("$REQUEST_WORK_NAME-$requestId", ExistingWorkPolicy.KEEP, work)
    }
  }
}

/** WorkManager owns the request beyond the short-lived listener callback. */
class GroupSyncRequestWorker(context: Context, params: WorkerParameters) :
  CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val app = applicationContext as? SpliitApplication ?: return Result.failure()
    return try {
      app.synchronizeGroups(inputData.getString(REQUEST_ID_INPUT).orEmpty())
      Result.success()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (error: Exception) {
      app.logSyncFailure(error)
      Result.retry()
    }
  }
}

private const val REQUEST_WORK_NAME = "wear-group-sync-request"
private const val REQUEST_ID_INPUT = "requestId"
