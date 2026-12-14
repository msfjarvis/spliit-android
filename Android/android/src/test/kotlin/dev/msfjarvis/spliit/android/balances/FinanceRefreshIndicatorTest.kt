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
  fun `initial loading shows pull refresh indicator for both tabs`() {
    val state = GroupFinanceUiState(isLoadingBalances = true, isLoadingStats = true)

    assertTrue(shouldShowFinanceRefreshIndicator(totals = false, state))
    assertTrue(shouldShowFinanceRefreshIndicator(totals = true, state))
  }

  @Test
  fun `refresh indicator follows only the active tab loading state`() {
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

    val statsRefreshing = state.copy(isLoadingBalances = false, isLoadingStats = true)
    assertFalse(shouldShowFinanceRefreshIndicator(totals = false, statsRefreshing))
    assertTrue(shouldShowFinanceRefreshIndicator(totals = true, statsRefreshing))
  }
}
