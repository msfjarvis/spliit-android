/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SpliitEndpointsTest {
  @Test
  fun groupsListUsesTRPCSuperJsonEnvelope() {
    assertEquals(
      """{"json":{"groupIds":["abc","two\"ids"]}}""",
      SpliitEndpoints.groupsListInput(listOf("abc", "two\"ids")),
    )
  }
}
