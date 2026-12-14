/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GroupLinkTest {
  @Test
  fun `accepts bare IDs and links with instance paths`() {
    assertEquals("https://spliit.app" to "abc", parseLink("abc"))
    assertEquals(
      "https://example.com/spliit" to "abc",
      parseLink("abc", "https://example.com/spliit/"),
    )
    assertEquals(
      "https://example.com/spliit" to "abc",
      parseLink("https://example.com/spliit/groups/abc/expenses?ref=share"),
    )
    assertEquals("https://example.com" to "abc", parseLink("example.com/groups/abc"))
  }

  @Test
  fun `rejects invalid and unsafe links`() {
    assertNull(parseLink(""))
    assertNull(parseLink("https://example.com/groups/"))
    assertNull(parseLink("https://user@example.com/groups/abc"))
    assertNull(parseLink("file://example.com/groups/abc"))
    assertNull(parseLink("http://example.com/groups/abc"))
  }
}
