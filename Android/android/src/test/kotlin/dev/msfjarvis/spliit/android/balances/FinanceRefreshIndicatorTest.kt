/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.balances

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FinanceRefreshIndicatorTest {
  @Test
  fun `initial loading stays in content instead of duplicating pull refresh indicator`() {
    val state = GroupFinanceUiState(isLoadingBalances = true, isLoadingStats = true)

    assertFalse(shouldShowFinanceRefreshIndicator(totals = false, state))
    assertFalse(shouldShowFinanceRefreshIndicator(totals = true, state))
  }

  @Test
  fun `refresh indicator follows loaded data for the visible finance tab`() {
    val balances = BalancesResponse(emptyMap(), emptyList())
    val stats = GroupStats(totalGroupSpendings = 100)
    val state =
      GroupFinanceUiState(
        balances = balances,
        stats = stats,
        isLoadingBalances = true,
        isLoadingStats = false,
      )

    assertTrue(shouldShowFinanceRefreshIndicator(totals = false, state))
    assertFalse(shouldShowFinanceRefreshIndicator(totals = true, state))
  }
}
