/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.instances

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.net.URI
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Persistence and normalization for the server used when creating the next group. */
class DefaultInstanceSettings(private val dataStore: DataStore<Preferences>) {
  /** Emits the saved HTTPS instance, or the official instance when no usable value is stored. */
  val defaultInstanceUrl: Flow<String> =
    dataStore.data.map { preferences ->
      preferences[DEFAULT_INSTANCE_KEY]?.let(InstanceUrl::normalize) ?: InstanceUrl.OFFICIAL
    }

  /** Stores a normalized instance URL. Invalid input is rejected without changing saved data. */
  suspend fun setDefaultInstanceUrl(input: String): Boolean {
    val normalized = InstanceUrl.normalize(input) ?: return false
    dataStore.edit { preferences -> preferences[DEFAULT_INSTANCE_KEY] = normalized }
    return true
  }

  companion object {
    private val DEFAULT_INSTANCE_KEY = stringPreferencesKey("baseURL")

    /** Creates settings backed by this app's persistent preferences DataStore. */
    fun from(context: Context): DefaultInstanceSettings =
      DefaultInstanceSettings(context.defaultInstanceSettingsDataStore)
  }
}

private val Context.defaultInstanceSettingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "default_instance_settings")

/** Pure URL rules shared by the settings store and its JVM tests. */
internal object InstanceUrl {
  const val OFFICIAL = "https://spliit.app/"

  /** Accepts a host or HTTPS URL, retaining its path and discarding query/fragment components. */
  fun normalize(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"

    return runCatching {
      val uri = URI(candidate)
      val host = uri.host ?: return null
      if (host.isBlank() || !uri.scheme.equals("https", ignoreCase = true)) return null
      if (uri.rawUserInfo != null || uri.port !in -1..65535) return null

      val authority = buildString {
        append(host.lowercase())
        if (uri.port != -1 && uri.port != 443) append(":${uri.port}")
      }
      val path = uri.rawPath.orEmpty().let { if (it.endsWith('/')) it else "$it/" }
      URI.create("https://$authority$path").toASCIIString()
    }
      .getOrNull()
  }
}
