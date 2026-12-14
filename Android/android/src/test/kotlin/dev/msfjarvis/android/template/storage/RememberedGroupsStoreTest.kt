/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.storage

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class RememberedGroupsStoreTest {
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
