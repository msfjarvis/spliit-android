/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.activity

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ActivityLogTest {
  @Test
  fun activitiesInputMatchesTRPCInputEnvelopeAndAllowsCursorPaging() {
    assertEquals(
      """{"json":{"groupId":"group-id","cursor":20,"limit":20}}""",
      ActivityEndpoints.activitiesInput("group-id", cursor = 20),
    )
  }

  @Test
  fun decodesRecordedActivityFixtureAndOnlyOpensExistingExpenses() {
    val body =
      javaClass
        .getResourceAsStream("/fixtures/activities-list.json")!!
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }

    val page = decodeActivitiesPage(body)

    assertEquals(20, page.nextCursor)
    assertFalse(page.hasMore)
    assertEquals(8, page.activities.size)
    assertEquals(ActivityType.UPDATE_GROUP, page.activities[0].type)
    assertNull(page.activities[0].expenseId)
    assertEquals("g1QtClsYIWLdmscDtTEKG", page.activities[0].participantId)
    assertEquals("Airport taxi", page.activities[1].title)
    assertTrue(page.activities[1].expenseStillExists)
    assertEquals("Pastéis de Belém", page.activities[2].title)
    assertFalse(page.activities[2].expenseStillExists)
    assertEquals("1Aq1rNiaW8IedWlAbfePk", page.activities[2].expenseId)
    assertFalse(page.activities[3].expenseStillExists)
  }

  @Test
  fun sectionsHideUnknownKindsAndBucketByLocalCalendarDateInNewestOrder() {
    val now = Instant.parse("2026-08-29T12:00:00Z")
    val zone = ZoneId.of("UTC")
    val activities =
      listOf(
        activity("today", "2026-08-29T09:00:00Z"),
        activity("yesterday", "2026-08-28T09:00:00Z"),
        activity("last-year", "2025-08-29T09:00:00Z"),
        activity("unknown", "2026-08-29T10:00:00Z", ActivityType.UNKNOWN),
      )

    val sections = activitySections(activities, now, zone, Locale.US)

    assertEquals(
      listOf(ActivityDateBucket.TODAY, ActivityDateBucket.YESTERDAY, ActivityDateBucket.LAST_YEAR),
      sections.map { it.bucket },
    )
    assertEquals(listOf("today"), sections.first().activities.map { it.id })
  }

  private fun activity(id: String, time: String, type: ActivityType = ActivityType.CREATE_EXPENSE) =
    GroupActivity(
      id = id,
      groupId = "group",
      time = Instant.parse(time),
      type = type,
      participantId = null,
      expenseId = null,
      title = "Dinner",
      expenseStillExists = false,
    )
}
