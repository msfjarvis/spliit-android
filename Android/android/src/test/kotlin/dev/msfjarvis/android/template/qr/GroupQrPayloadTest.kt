/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.qr

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GroupQrPayloadTest {
  @Test
  fun `parses share URLs including self hosted subpaths`() {
    assertEquals(
      GroupQrPayload("https://example.com/spliit", "abc"),
      parseGroupQrPayload("https://example.com/spliit/groups/abc/expenses?ref=share"),
    )
  }

  @Test
  fun `rejects bare IDs and URLs that cannot safely name a group`() {
    assertNull(parseGroupQrPayload("abc"))
    assertNull(parseGroupQrPayload("https://example.com/"))
    assertNull(parseGroupQrPayload("https://user@example.com/groups/abc"))
    assertNull(parseGroupQrPayload("http://example.com/groups/abc"))
    assertNull(parseGroupQrPayload("not a group URL"))
  }
}
