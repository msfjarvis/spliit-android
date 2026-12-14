/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.links

import java.net.URI
import java.util.Locale

/** A group link opened by the operating system, before any user confirmation in the app. */
data class IncomingLink(val instanceUrl: String?, val groupId: String) {
  companion object {
    const val OFFICIAL_ORIGIN = "https://spliit.app"
    const val OFFICIAL_SCHEME = "app.spliit.spliitmobile"

    /**
     * Parses an unsolicited link only when its HTTPS origin is explicitly trusted. The official
     * Spliit origin is trusted by default; self-hosted origins must be supplied by the caller.
     * Custom-scheme links are accepted only for the legacy Spliit scheme and name no instance.
     */
    fun parse(
      value: String,
      trustedOrigins: Set<String> = setOf(OFFICIAL_ORIGIN),
    ): IncomingLink? {
      val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
      return when (uri.scheme?.lowercase(Locale.ROOT)) {
        OFFICIAL_SCHEME -> parseCustomScheme(uri)
        "https" -> parseHttps(uri, trustedOrigins)
        else -> null
      }
    }

    private fun parseCustomScheme(uri: URI): IncomingLink? {
      if (uri.rawUserInfo != null || uri.port != -1) return null
      val host = uri.host?.lowercase(Locale.ROOT)
      val pathSegments = pathSegments(uri) ?: return null
      val groupId =
        if (host == "groups") {
          pathSegments.firstOrNull()
        } else if (host == null && pathSegments.firstOrNull() == "groups") {
          pathSegments.getOrNull(1)
        } else {
          null
        }
      return groupId?.takeIf(String::isNotEmpty)?.let { IncomingLink(null, it) }
    }

    private fun parseHttps(uri: URI, trustedOrigins: Set<String>): IncomingLink? {
      val host = uri.host?.lowercase(Locale.ROOT) ?: return null
      if (uri.rawUserInfo != null) return null
      val origin = buildString {
        append("https://")
        append(host)
        if (uri.port != -1) append(":${uri.port}")
      }
      val trusted = trustedOrigins.mapNotNull(::normalizeOrigin).toSet()
      if (origin !in trusted) return null

      val segments = pathSegments(uri) ?: return null
      val groupsIndex = segments.indexOf("groups")
      if (groupsIndex < 0) return null
      val groupId = segments.getOrNull(groupsIndex + 1)?.takeIf(String::isNotEmpty) ?: return null
      val prefix = segments.take(groupsIndex)
      val instance = buildString {
        append(origin)
        if (prefix.isNotEmpty()) append("/${prefix.joinToString("/")}")
      }
      return IncomingLink(instance, groupId)
    }

    private fun pathSegments(uri: URI): List<String>? {
      val path = uri.path ?: return emptyList()
      return path.split('/').filter(String::isNotEmpty)
    }

    private fun normalizeOrigin(value: String): String? {
      val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
      if (uri.scheme?.lowercase(Locale.ROOT) != "https" || uri.rawUserInfo != null) return null
      val host = uri.host?.lowercase(Locale.ROOT) ?: return null
      if (uri.rawPath.orEmpty().isNotEmpty() && uri.rawPath != "/") return null
      if (uri.rawQuery != null || uri.rawFragment != null) return null
      return buildString {
        append("https://")
        append(host)
        if (uri.port != -1) append(":${uri.port}")
      }
    }
  }
}
