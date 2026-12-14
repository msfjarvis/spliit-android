/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.create

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Values accepted by the `groups.create` mutation. */
data class GroupFormValues(
  val name: String,
  val information: String? = null,
  val currency: String,
  val currencyCode: String? = null,
  val participants: List<ParticipantValue>,
) {
  data class ParticipantValue(val id: String? = null, val name: String)
}

/** An unbatched tRPC mutation description ready for a POST to `/api/trpc/{procedure}`. */
class CreateGroupRequest private constructor(val procedure: String, val body: String) {
  companion object {
    const val PROCEDURE = "groups.create"

    /** Builds the standard tRPC JSON envelope for a group creation. */
    fun from(values: GroupFormValues): CreateGroupRequest {
      val input = buildJsonObject {
        put(
          "groupFormValues",
          buildJsonObject {
            put("name", JsonPrimitive(values.name))
            values.information?.let { put("information", JsonPrimitive(it)) }
            put("currency", JsonPrimitive(values.currency))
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
          },
        )
      }
      return CreateGroupRequest(PROCEDURE, buildJsonObject { put("json", input) }.toString())
    }

    /** Reads the tRPC success envelope and returns the ID assigned by the server. */
    fun decodeGroupId(responseBody: String): String {
      val root = Json.parseToJsonElement(responseBody).jsonObject
      return root
        .getValue("result")
        .jsonObject
        .getValue("data")
        .jsonObject
        .getValue("json")
        .jsonObject
        .getValue("groupId")
        .jsonPrimitive
        .content
    }
  }
}
