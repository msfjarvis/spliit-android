/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.groupedit

import dev.msfjarvis.android.template.create.GroupFormValues
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class GroupUpdateRequestTest {
  @Test
  fun updateUsesExistingGroupAndParticipantIdsAndAttributesOptionalActor() {
    val request =
      GroupUpdateRequest.from(
        groupId = "group-id",
        values =
          GroupFormValues(
            name = "Updated home",
            information = "House notes",
            currency = "CHF",
            currencyCode = "CHF",
            participants =
              listOf(
                GroupFormValues.ParticipantValue(id = "existing-participant", name = "Ari"),
                GroupFormValues.ParticipantValue(name = "New person"),
              ),
          ),
        actorId = "actor-id",
      )
    val input = Json.parseToJsonElement(request.body).jsonObject.getValue("json").jsonObject

    assertEquals("groups.update", request.procedure)
    assertEquals("group-id", input.getValue("groupId").jsonPrimitive.content)
    assertEquals("actor-id", input.getValue("participantId").jsonPrimitive.content)
    val participants =
      input.getValue("groupFormValues").jsonObject.getValue("participants").jsonArray
    assertEquals(
      "existing-participant",
      participants[0].jsonObject.getValue("id").jsonPrimitive.content,
    )
    assertFalse(participants[1].jsonObject.containsKey("id"))
  }

  @Test
  fun customCurrencySendsEmptyCodeAndEmptyInformationRetainsDraftOmissionSemantics() {
    val input =
      Json.parseToJsonElement(
          GroupUpdateRequest.from(
              "group-id",
              GroupFormValues(
                name = "Home",
                information = null,
                currency = "€",
                currencyCode = "",
                participants =
                  listOf(GroupFormValues.ParticipantValue(id = "person", name = "Ari")),
              ),
            )
            .body
        )
        .jsonObject
        .getValue("json")
        .jsonObject
    val form = input.getValue("groupFormValues").jsonObject

    assertEquals("", form.getValue("currencyCode").jsonPrimitive.content)
    assertFalse(form.containsKey("information"))
  }

  @Test
  fun actorIsOmittedWhenNotKnownAndNullMutationResponseIsValidated() {
    val input =
      Json.parseToJsonElement(
          GroupUpdateRequest.from(
              "group-id",
              GroupFormValues("Home", currency = "$", participants = emptyList()),
            )
            .body
        )
        .jsonObject
        .getValue("json")
        .jsonObject

    assertFalse(input.containsKey("participantId"))
    GroupUpdateRequest.validateResponse("""{"result":{"data":{"json":null}}}""")
    assertThrows(IllegalArgumentException::class.java) {
      GroupUpdateRequest.validateResponse("""{"result":{"data":{"json":{}}}}""")
    }
  }
}
