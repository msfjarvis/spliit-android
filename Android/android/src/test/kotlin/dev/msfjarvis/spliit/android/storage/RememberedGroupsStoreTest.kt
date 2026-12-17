/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.storage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.defaultsplit.DefaultSplit
import dev.msfjarvis.spliit.android.identity.ActiveParticipant
import dev.msfjarvis.spliit.android.identity.decodeSelectionOrUnanswered
import dev.msfjarvis.spliit.android.identity.encodeSelection
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class RememberedGroupsStoreTest {
  @TempDir lateinit var directory: File

  @Test
  fun `wear revisions remain increasing across store recreation`() = runBlocking {
    val file = File(directory, "wear-revisions.preferences_pb")
    val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val first =
      try {
        RememberedGroupsStore(
            PreferenceDataStoreFactory.create(
              scope = firstScope,
              produceFile = { file },
            )
          )
          .nextWearRevision()
      } finally {
        firstScope.cancel()
      }
    val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val secondStore =
        RememberedGroupsStore(
          PreferenceDataStoreFactory.create(
            scope = secondScope,
            produceFile = { file },
          )
        )
      assertEquals(1L, first)
      assertEquals(2L, secondStore.nextWearRevision())
      val epoch = secondStore.wearPublisherEpoch()
      assertTrue(epoch.isNotBlank())
      assertEquals(3L, secondStore.nextWearRevision())
      assertEquals(epoch, secondStore.wearPublisherEpoch())
    } finally {
      secondScope.cancel()
    }
  }

  @Test
  fun `revision-only writes do not emit from observed groups`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val store =
        RememberedGroupsStore(
          PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(directory, "observe-revisions.preferences_pb") },
          )
        )
      val observed =
        async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
          store.observe().take(2).toList()
        }
      assertEquals(1L, store.nextWearRevision())
      val group = RememberedGroup("https://spliit.app/", "group", "Group")
      store.add(group)

      assertEquals(listOf(emptyList(), listOf(group)), observed.await())
    } finally {
      scope.cancel()
    }
  }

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
        val first = RememberedGroup("https://one.example/", "group", "First")
        val second = RememberedGroup("https://two.example/", "group", "Second")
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
  fun `last paid currency persists per group and survives unrelated updates`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(directory, "currency.preferences_pb") },
        )
      val store = RememberedGroupsStore(dataStore)
      val group = RememberedGroup("https://spliit.app", "home", "Home")
      store.add(group)
      store.setLastPaidCurrencyCode(group.instanceUrl, group.groupId, "EUR")
      store.setStarred(group.instanceUrl, group.groupId, true)

      assertEquals("EUR", store.list().single().lastPaidCurrencyCode)
      assertEquals(true, store.list().single().isStarred)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `renaming a group atomically preserves currency and default split`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(directory, "rename.preferences_pb") },
        )
      val store = RememberedGroupsStore(dataStore)
      val group =
        RememberedGroup(
          "https://spliit.app/",
          "home",
          "Home",
          activeParticipant = "p1",
          defaultSplit = DefaultSplit(SplitMode.BY_SHARES, mapOf("p1" to 100L)),
          lastPaidCurrencyCode = "EUR",
        )
      store.add(group)

      store.setName(group.instanceUrl, group.groupId, "Flat")

      assertEquals(group.copy(name = "Flat"), store.list().single())
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `legacy group rows have no remembered paid currency`() {
    assertEquals(
      null,
      RememberedGroupsCodec.decode(
          """[{"instanceUrl":"https://spliit.app","groupId":"abc","name":"Home"}]"""
        )
        .single()
        .lastPaidCurrencyCode,
    )
  }

  @Test
  fun `active participant identity persists across unrelated group updates`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(directory, "identity.preferences_pb") },
        )
      val store = RememberedGroupsStore(dataStore)
      val group = RememberedGroup("https://spliit.app", "home", "Home")
      store.add(group)
      store.setActiveParticipant(
        group.instanceUrl,
        group.groupId,
        ActiveParticipant.Participant("ana").encodeSelection(),
      )

      assertEquals(
        ActiveParticipant.Participant("ana"),
        decodeSelectionOrUnanswered(store.list().single().activeParticipant),
      )

      store.update(store.list().single().copy(name = "Flat"))

      val saved = store.list().single()
      assertEquals("Flat", saved.name)
      assertEquals(
        ActiveParticipant.Participant("ana"),
        decodeSelectionOrUnanswered(saved.activeParticipant),
      )
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `canonical instance identity prevents duplicates and powers all mutations`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(directory, "canonical.preferences_pb") },
        )
      val store = RememberedGroupsStore(dataStore)
      val original = RememberedGroup("https://EXAMPLE.com:443/house", "abc", "Home")
      assertTrue(store.add(original))
      assertFalse(store.add(original.copy(instanceUrl = "https://example.com/house/")))
      store.setDefaultSplit(
        "https://EXAMPLE.com:443/house",
        "abc",
        DefaultSplit(SplitMode.BY_SHARES, mapOf("p1" to 100L)),
      )
      store.setStarred("https://example.com/house/", "abc", true)
      assertEquals(
        listOf(
          original.copy(
            instanceUrl = "https://example.com/house/",
            isStarred = true,
            defaultSplit = DefaultSplit(SplitMode.BY_SHARES, mapOf("p1" to 100L)),
          )
        ),
        store.list(),
      )
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `listing migrates duplicates and merges non-conflicting saved data`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val dataStore =
        PreferenceDataStoreFactory.create(
          scope = scope,
          produceFile = { File(directory, "migration.preferences_pb") },
        )
      val store = RememberedGroupsStore(dataStore)
      val rawKey = stringPreferencesKey("groups_json")
      dataStore.edit { preferences ->
        preferences[rawKey] =
          RememberedGroupsCodec.encode(
            listOf(
              RememberedGroup(
                "https://EXAMPLE.com:443/flat",
                "abc",
                "Home",
                activeParticipant = "p1",
              ),
              RememberedGroup(
                "https://example.com/flat/",
                "abc",
                "Renamed",
                isArchived = true,
                defaultSplit = DefaultSplit(SplitMode.EVENLY, null),
              ),
            )
          )
      }

      assertEquals(
        listOf(
          RememberedGroup(
            "https://example.com/flat/",
            "abc",
            "Home",
            isArchived = true,
            activeParticipant = "p1",
            defaultSplit = DefaultSplit(SplitMode.EVENLY, null),
          )
        ),
        store.list(),
      )
      assertFalse(store.add(RememberedGroup("https://EXAMPLE.com:443/flat", "abc", "Again")))
      assertEquals(1, RememberedGroupsCodec.decode(dataStore.data.first()[rawKey]!!).size)
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `an unknown future split does not discard the group`() {
    val decoded =
      RememberedGroupsCodec.decode(
        """[{"instanceUrl":"https://spliit.app","groupId":"abc","name":"Home","defaultSplit":{"splitMode":"FUTURE"}}]"""
      )
    assertEquals(listOf(RememberedGroup("https://spliit.app", "abc", "Home")), decoded)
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
  fun `codec round trips default split and legacy rows stay compatible`() {
    val group =
      RememberedGroup(
        instanceUrl = "https://spliit.app",
        groupId = "abc",
        name = "Home",
        defaultSplit = DefaultSplit(SplitMode.BY_SHARES, mapOf("p1" to 125L, "p2" to 275L)),
      )

    assertEquals(
      group,
      RememberedGroupsCodec.decode(RememberedGroupsCodec.encode(listOf(group))).single(),
    )
    assertEquals(
      null,
      RememberedGroupsCodec.decode(
          """[{"instanceUrl":"https://spliit.app","groupId":"abc","name":"Home"}]"""
        )
        .single()
        .defaultSplit,
    )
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
