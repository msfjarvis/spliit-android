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
  fun `decodes a recorded group list response without superjson annotations`() {
    val body = checkNotNull(javaClass.getResource("/fixtures/groups-list.json")).readText()
    val groups = decodeGroupSummaries(body)
    assertEquals(3, groups.size)
    val lisbon = groups.single { it.name == "Weekend in Lisbon" }
    assertEquals(3, lisbon.participantCount)
    assertEquals("€", lisbon.currency)
  }

  @Test
  fun groupsListUsesTRPCSuperJsonEnvelope() {
    assertEquals(
      """{"json":{"groupIds":["abc","two\"ids"]}}""",
      SpliitEndpoints.groupsListInput(listOf("abc", "two\"ids")),
    )
  }
}
