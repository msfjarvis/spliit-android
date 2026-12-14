/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.instances

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DefaultInstanceSettingsTest {
  @TempDir lateinit var directory: File

  @Test
  fun `normalizes host and retains path with trailing slash`() {
    assertEquals("https://spliit.example/", InstanceUrl.normalize("  spliit.example  "))
    assertEquals(
      "https://spliit.example:8443/house/",
      InstanceUrl.normalize("HTTPS://Spliit.Example:8443/house"),
    )
  }

  @Test
  fun `canonicalizes default HTTPS port and host casing`() {
    assertEquals("https://example.com/", InstanceUrl.normalize("https://example.com:443"))
    assertEquals("https://example.com/", InstanceUrl.normalize("https://EXAMPLE.com"))
    assertEquals(
      "https://example.com/spliit/",
      InstanceUrl.normalize("https://EXAMPLE.com:443/spliit"),
    )
  }

  @Test
  fun `removes query and fragment without losing path`() {
    assertEquals(
      "https://example.test/a/b/",
      InstanceUrl.normalize("https://example.test/a/b?token=secret#section"),
    )
  }

  @Test
  fun `accepts only valid HTTPS URLs`() {
    listOf(
        "",
        "   ",
        "http://example.test",
        "ftp://example.test",
        "https://",
        "https://user@example.test",
      )
      .forEach { assertNull(InstanceUrl.normalize(it), it) }
  }

  @Test
  fun `reads official default and persists last explicitly selected server`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val store = DefaultInstanceSettings(preferences(scope))
      assertEquals(InstanceUrl.OFFICIAL, store.defaultInstanceUrl.first())
      assertTrue(store.setDefaultInstanceUrl("selfhosted.test/spliit"))
      assertEquals("https://selfhosted.test/spliit/", store.defaultInstanceUrl.first())
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `invalid writes leave prior value intact`() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    try {
      val store = DefaultInstanceSettings(preferences(scope))
      assertTrue(store.setDefaultInstanceUrl("https://custom.test"))
      assertFalse(store.setDefaultInstanceUrl("http://insecure.test"))
      assertEquals("https://custom.test/", store.defaultInstanceUrl.first())
    } finally {
      scope.cancel()
    }
  }

  @Test
  fun `IO read failure is reported without silently switching instances or writing`() =
    runBlocking {
      var writes = 0
      val brokenStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences>
            get() = kotlinx.coroutines.flow.flow { throw IOException("unavailable") }

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
          ): Preferences {
            writes++
            error("Read recovery must not write preferences")
          }
        }

      val result = runCatching { DefaultInstanceSettings(brokenStore).defaultInstanceUrl.first() }
      assertTrue(result.exceptionOrNull() is IOException)
      assertEquals(0, writes)
    }

  private fun preferences(scope: CoroutineScope): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
      scope = scope,
      produceFile = { File(directory, "settings.preferences_pb") },
    )
}
