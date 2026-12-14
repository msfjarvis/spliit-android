/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CreateGroupRequestTest {
  @Test
  fun buildsMutationEnvelopeAndOmitsAbsentOptionalsAndNewParticipantIds() {
    val request =
      CreateGroupRequest.from(
        GroupFormValues(
          name = "Flat 3B",
          currency = "$",
          currencyCode = "",
          participants =
            listOf(
              GroupFormValues.ParticipantValue(name = "Dana"),
              GroupFormValues.ParticipantValue(id = "existing", name = "Eli"),
            ),
        )
      )

    assertEquals("groups.create", request.procedure)
    assertEquals(
      """{"json":{"groupFormValues":{"name":"Flat 3B","currency":"$","currencyCode":"","participants":[{"name":"Dana"},{"id":"existing","name":"Eli"}]}}}""",
      request.body,
    )
  }

  @Test
  fun decodesGroupIdFromTRPCResponse() {
    assertEquals(
      "assigned-id",
      CreateGroupRequest.decodeGroupId(
        """{"result":{"data":{"json":{"groupId":"assigned-id"}}}}"""
      ),
    )
  }
}
