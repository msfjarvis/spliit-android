/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.groupedit

import dev.msfjarvis.android.template.create.GroupFormValues
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** Concrete request envelope for Spliit's `groups.update` mutation. */
class GroupUpdateRequest private constructor(val procedure: String, val body: String) {
  companion object {
    const val PROCEDURE = "groups.update"

    fun from(
      groupId: String,
      values: GroupFormValues,
      actorId: String? = null,
    ): GroupUpdateRequest {
      require(groupId.isNotBlank()) { "groupId must not be blank" }
      require(actorId == null || actorId.isNotBlank()) { "actorId must not be blank" }
      val formValues = buildJsonObject {
        put("name", JsonPrimitive(values.name))
        values.information?.let { put("information", JsonPrimitive(it)) }
        put("currency", JsonPrimitive(values.currency))
        // Empty string intentionally clears an ISO code; null would omit it and preserve it.
        values.currencyCode?.let { put("currencyCode", JsonPrimitive(it)) }
        put(
          "participants",
          buildJsonArray {
            values.participants.forEach { participant ->
              add(
                buildJsonObject {
                  participant.id?.let { put("id", JsonPrimitive(it)) }
                  put("name", JsonPrimitive(participant.name))
                }
              )
            }
          },
        )
      }
      val input = buildJsonObject {
        put("groupId", JsonPrimitive(groupId))
        put("groupFormValues", formValues)
        actorId?.let { put("participantId", JsonPrimitive(it)) }
      }
      return GroupUpdateRequest(
        PROCEDURE,
        buildJsonObject { put("json", input) }.toString(),
      )
    }

    /** Validates the successful tRPC response, whose `json` result is null. */
    fun validateResponse(responseBody: String) {
      val data =
        Json.parseToJsonElement(responseBody)
          .jsonObject
          .getValue("result")
          .jsonObject
          .getValue("data")
          .jsonObject
          .getValue("json")
      require(data == JsonNull) { "Expected groups.update to return null" }
    }
  }
}
