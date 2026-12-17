/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android

import android.app.Application
import android.util.Log
import com.google.android.gms.wearable.Wearable
import dev.msfjarvis.spliit.android.storage.RememberedGroupsStore
import dev.msfjarvis.spliit.android.wear.GroupSyncLane
import dev.msfjarvis.spliit.android.wear.WearGroupDataPublisher
import dev.msfjarvis.spliit.android.wear.publishGroupUpdates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SpliitApplication : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private lateinit var store: RememberedGroupsStore
  private lateinit var syncLane: GroupSyncLane

  override fun onCreate() {
    super.onCreate()
    store = RememberedGroupsStore.from(this)
    val publisher = WearGroupDataPublisher(Wearable.getDataClient(this))
    syncLane =
      GroupSyncLane(store::list, publisher, store::nextWearRevision, store::wearPublisherEpoch)
    appScope.launch {
      publishGroupUpdates(store.observe(), syncLane) { error ->
        Log.w(TAG, "Unable to publish groups to Wear", error)
      }
    }
  }

  /** Explicit requests refresh the snapshot even when the phone UI has not been opened. */
  suspend fun synchronizeGroups(requestId: String) {
    syncLane.publishCurrent(requestId)
  }

  fun logSyncFailure(error: Exception) {
    Log.w(TAG, "Unable to publish groups to Wear", error)
  }

  private companion object {
    const val TAG = "SpliitWearSync"
  }
}
