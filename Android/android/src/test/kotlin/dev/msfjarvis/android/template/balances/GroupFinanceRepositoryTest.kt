/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.balances

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupFinanceRepositoryTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun decodesRealRecordedFixtures() {
    fun fixture(name: String) = checkNotNull(javaClass.getResource("/fixtures/$name")).readText()
    val balances = decodePayload(json, fixture("balances-list.json"), BalancesResponse.serializer())
    val overview =
      decodePayload(json, fixture("groups-stats-overview.json"), GroupStats.serializer())
    val legacy = decodePayload(json, fixture("groups-stats-get.json"), GroupStats.serializer())
    assertTrue(balances.balances.isNotEmpty())
    assertEquals(overview.totalGroupSpendings, legacy.totalGroupSpendings)
  }

  @Test
  fun decodesRecordedBalancesFixtureWithoutRescalingMinorUnits() {
    val fixture =
      """{"result":{"data":{"json":{"balances":{"sOBga6AKvLOrgybBUpa1h":{"paid":0,"paidFor":7796,"total":-7796},"g1QtClsYIWLdmscDtTEKG":{"paid":19373,"paidFor":0,"total":19373}},"reimbursements":[{"from":"sOBga6AKvLOrgybBUpa1h","to":"g1QtClsYIWLdmscDtTEKG","amount":7796}]}}}}"""

    val response = decodePayload(json, fixture, BalancesResponse.serializer())

    assertEquals(-7796L, response.balances.getValue("sOBga6AKvLOrgybBUpa1h").total)
    assertEquals(7796L, response.reimbursements.single().amount)
  }

  @Test
  fun decodesOverviewStatsFixtureAndIgnoresAdditionalOverviewFields() {
    val fixture =
      """{"result":{"data":{"json":{"totalGroupSpendings":63680,"totalParticipantSpendings":6050,"totalParticipantShare":17627,"summary":{"expenseCount":4}}}}}"""

    val response = decodePayload(json, fixture, GroupStats.serializer())

    assertEquals(63680L, response.totalGroupSpendings)
    assertEquals(6050L, response.totalParticipantSpendings)
    assertEquals(17627.0, response.totalParticipantShare)
    assertEquals(17627L, response.participantShareMinorUnits())
  }

  @Test
  fun decodesLegacyFractionalParticipantShareAndAnonymousStats() {
    val fixture =
      """{"result":{"data":{"json":{"totalGroupSpendings":4250,"totalParticipantSpendings":null,"totalParticipantShare":null}}}}"""
    val response = decodePayload(json, fixture, GroupStats.serializer())
    assertEquals(4250L, response.totalGroupSpendings)
    assertEquals(null, response.totalParticipantSpendings)
    assertEquals(null, response.participantShareMinorUnits())

    val olderServer =
      """{"result":{"data":{"json":{"totalGroupSpendings":4250,"totalParticipantSpendings":1416,"totalParticipantShare":1416.67}}}}"""
    val fractional = decodePayload(json, olderServer, GroupStats.serializer())
    assertEquals(1416.67, fractional.totalParticipantShare)
    assertEquals(1417L, fractional.participantShareMinorUnits())
  }

  @Test
  fun statsInputIncludesParticipantOnlyWhenIdentified() {
    val repository = GroupFinanceRepository("https://example.com")

    assertEquals(
      """{"groupId":"group-1","participantId":"person-2"}""",
      repository.statsInput("group-1", "person-2").toString(),
    )
    assertEquals("""{"groupId":"group-1"}""", repository.statsInput("group-1", null).toString())
  }

  @Test
  fun onlyUnknownProcedureNotFoundTriggersStatsFallback() {
    assertTrue(
      GroupFinanceServerException(
          serverCode = "NOT_FOUND",
          message = "No procedure found on path groups.stats.overview",
          httpStatus = 404,
          procedure = "groups.stats.overview",
        )
        .isUnknownProcedure
    )
    assertFalse(
      GroupFinanceServerException(
          serverCode = "NOT_FOUND",
          message = "Group not found",
          httpStatus = 404,
          procedure = "groups.stats.overview",
        )
        .isUnknownProcedure
    )
    assertFalse(
      GroupFinanceServerException(
          serverCode = "BAD_REQUEST",
          message = "No procedure found",
          httpStatus = 400,
          procedure = "groups.stats.overview",
        )
        .isUnknownProcedure
    )
  }
}
