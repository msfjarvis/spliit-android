/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.groupedit

import dev.msfjarvis.android.template.detail.GroupDetail
import dev.msfjarvis.android.template.detail.GroupParticipant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GroupEditViewModelTest {
  @Test
  fun initializesFromServerKeepingParticipantIdsAndBlocksRemovalWithExpenses() {
    val viewModel = viewModel(participantsWithExpenses = setOf("used"))
    val existing = viewModel.state.value.draft.participants.first()

    assertEquals("used", existing.serverId)
    viewModel.removeParticipant(existing.id)
    assertEquals("Ari", viewModel.state.value.blockedParticipantName)
    assertEquals(2, viewModel.state.value.draft.participants.size)
    viewModel.dismissBlockedParticipant()
    assertNull(viewModel.state.value.blockedParticipantName)
  }

  @Test
  fun editedDraftKeepsExistingParticipantIdsAndCustomCurrencyClearsCodeExplicitly() {
    val viewModel = viewModel()
    val firstParticipantId = viewModel.state.value.draft.participants.first().id
    viewModel.updateName("  Updated home ")
    viewModel.updateParticipantName(firstParticipantId, " Ari ")
    viewModel.useCustomSymbol()

    val values = viewModel.state.value.draft.formValues()

    assertEquals("Updated home", values.name)
    assertEquals("", values.currencyCode)
    assertEquals("used", values.participants.first().id)
    assertEquals("Ari", values.participants.first().name)
  }

  @Test
  fun saveShowsValidationAndDoesNotSaveInvalidDraft() {
    val viewModel = viewModel()
    viewModel.updateName("x")
    viewModel.save()

    assertTrue(viewModel.state.value.showValidation)
    assertTrue(viewModel.state.value.problems.isNotEmpty())
    assertNull(viewModel.state.value.savedName)
  }

  private fun viewModel(participantsWithExpenses: Set<String> = emptySet()) =
    GroupEditViewModel(
      instanceUrl = "https://spliit.example",
      group =
        GroupDetail(
          id = "group-id",
          name = "Home",
          information = null,
          currency = "CHF",
          currencyCode = "CHF",
          createdAt = "2025-01-01T00:00:00.000Z",
          participants =
            listOf(
              GroupParticipant("used", "Ari"),
              GroupParticipant("other", "Bea"),
            ),
        ),
      participantsWithExpenses = participantsWithExpenses,
    )
}
