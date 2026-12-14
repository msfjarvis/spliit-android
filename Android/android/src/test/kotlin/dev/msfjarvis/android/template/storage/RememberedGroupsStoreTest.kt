/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.storage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class RememberedGroupsStoreTest {
  @TempDir lateinit var directory: File

  @Test
  fun `updates affect only the selected instance and never star and archive together`() =
    runBlocking {
      val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
      try {
        val dataStore =
          PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(directory, "groups.preferences_pb") },
          )
        val store = RememberedGroupsStore(dataStore)
        val first = RememberedGroup("https://one.example", "group", "First")
        val second = RememberedGroup("https://two.example", "group", "Second")
        store.add(first)
        store.add(second)
        store.setStarred(first.instanceUrl, first.groupId, true)
        assertEquals(listOf(first.copy(isStarred = true), second), store.list())
        store.setActiveParticipant(first.instanceUrl, first.groupId, "person")
        assertEquals("person", store.list().first().activeParticipant)
        store.setArchived(first.instanceUrl, first.groupId, true)
        assertEquals(
          listOf(first.copy(isArchived = true, activeParticipant = "person"), second),
          store.list(),
        )
        store.forget(first.instanceUrl, first.groupId)
        assertEquals(listOf(second), store.list())
      } finally {
        scope.cancel()
      }
    }

  @Test
  fun `old saved rows without flags remain readable`() {
    val decoded =
      RememberedGroupsCodec.decode(
        """[{"instanceUrl":"https://spliit.app","groupId":"abc","name":"Home"}]"""
      )
    assertEquals(listOf(RememberedGroup("https://spliit.app", "abc", "Home")), decoded)
  }

  @Test
  fun `codec preserves instance URL group ID and saved name`() {
    val groups =
      listOf(
        RememberedGroup(
          instanceUrl = "https://spliit.example/a?x=1",
          groupId = "group-1",
          name = "Roommates \"2025\"",
        ),
        RememberedGroup(
          instanceUrl = "https://self-hosted.example",
          groupId = "group-1",
          name = "Household",
        ),
      )

    assertEquals(groups, RememberedGroupsCodec.decode(RememberedGroupsCodec.encode(groups)))
  }

  @Test
  fun `codec rejects malformed stored data instead of treating it as empty`() {
    assertThrows(IllegalArgumentException::class.java) {
      RememberedGroupsCodec.decode("not-json")
    }
  }
}
