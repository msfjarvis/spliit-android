/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.links

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class IncomingLinkTest {
  @Test
  fun `accepts the official group link by default`() {
    assertEquals(
      IncomingLink("https://spliit.app", "abc123"),
      IncomingLink.parse("https://spliit.app/groups/abc123/expenses?ref=share"),
    )
  }

  @Test
  fun `accepts a trusted self hosted origin and preserves its base path`() {
    assertEquals(
      IncomingLink("https://groups.example/spliit", "abc123"),
      IncomingLink.parse(
        "https://groups.example/spliit/groups/abc123",
        trustedOrigins = setOf("https://groups.example/"),
      ),
    )
  }

  @Test
  fun `does not automatically trust unknown or lookalike hosts`() {
    assertNull(IncomingLink.parse("https://groups.example/groups/abc123"))
    assertNull(IncomingLink.parse("https://spliit.app.evil.example/groups/abc123"))
    assertNull(IncomingLink.parse("https://spliit.app:444/groups/abc123"))
  }

  @Test
  fun `rejects insecure or malformed web links`() {
    listOf(
        "http://spliit.app/groups/abc123",
        "https://user@spliit.app/groups/abc123",
        "https://spliit.app/groups",
        "https://spliit.app/groups/",
        "https://spliit.app/about",
      )
      .forEach { assertNull(IncomingLink.parse(it), it) }
  }

  @Test
  fun `accepts only the legacy app custom scheme for group links`() {
    assertEquals(
      IncomingLink(null, "abc123"),
      IncomingLink.parse("app.spliit.spliitmobile://groups/abc123"),
    )
    assertEquals(
      IncomingLink(null, "abc123"),
      IncomingLink.parse("app.spliit.spliitmobile:///groups/abc123"),
    )
    assertNull(IncomingLink.parse("other.scheme://groups/abc123"))
    assertNull(IncomingLink.parse("app.spliit.spliitmobile://example.com/groups/abc123"))
    assertNull(IncomingLink.parse("app.spliit.spliitmobile://groups/"))
  }
}
