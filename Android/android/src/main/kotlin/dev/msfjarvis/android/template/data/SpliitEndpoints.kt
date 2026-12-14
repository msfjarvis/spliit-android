/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.data

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

object SpliitEndpoints {
  const val GROUPS_LIST = "groups.list"

  fun groupsListInput(groupIds: List<String>): String = buildJsonObject {
    put(
      "json",
      buildJsonObject {
        put("groupIds", buildJsonArray { groupIds.forEach { add(JsonPrimitive(it)) } })
      },
    )
  }
    .toString()
}
