/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.entry

import dev.msfjarvis.spliit.android.categories.ExpenseCategory
import dev.msfjarvis.spliit.android.categories.ExpenseCategoryInference
import dev.msfjarvis.spliit.android.detail.GroupParticipant
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.domain.expense.ParticipantShareDraft
import dev.msfjarvis.spliit.android.domain.receipt.ReceiptScan
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ExpenseEntryViewModelTest {
  @Test
  fun `receipt title change triggers category inference`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val requested = mutableListOf<String>()
      val viewModel = viewModelWithInference { title, _ ->
        requested += title
        42
      }
      viewModel.updateCategories(sampleCategories)
      viewModel.applyReceipt(ReceiptScan(title = "Cafe lunch"))

      advanceTimeBy(500)
      advanceUntilIdle()

      assertEquals(listOf("Cafe lunch"), requested)
      assertEquals(42, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `receipt category is applied and skips title inference`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val requested = mutableListOf<String>()
      val viewModel = viewModelWithInference { title, _ ->
        requested += title
        42
      }
      viewModel.updateCategories(sampleCategories)
      viewModel.applyReceipt(ReceiptScan(title = "Cafe lunch", categoryId = 12))
      advanceUntilIdle()

      assertEquals(12, viewModel.state.value.categoryId)
      assertTrue(requested.isEmpty())

      viewModel.updateCategories(sampleCategories)
      advanceUntilIdle()
      assertEquals(12, viewModel.state.value.categoryId)
      assertTrue(requested.isEmpty())
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `title change clears an inferred category and blank titles cancel inference`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val viewModel = viewModelWithInference { _, _ -> 42 }
      viewModel.updateCategories(sampleCategories)
      viewModel.updateDraft(viewModel.state.value.draft.copy(title = "Dinner"))
      advanceTimeBy(500)
      runCurrent()
      assertEquals(42, viewModel.state.value.categoryId)

      viewModel.updateDraft(viewModel.state.value.draft.copy(title = ""))
      advanceUntilIdle()

      assertEquals(0, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `manual category choice is preserved when title changes`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val viewModel = viewModelWithInference { _, _ -> 42 }
      viewModel.updateCategories(sampleCategories)
      viewModel.updateCategory(7)
      viewModel.updateDraft(viewModel.state.value.draft.copy(title = "Dinner"))
      advanceUntilIdle()

      assertEquals(7, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `manual category selection prevents a pending suggestion`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      var inferenceCalls = 0
      val viewModel = viewModelWithInference { _, _ ->
        inferenceCalls++
        42
      }
      viewModel.updateCategories(sampleCategories)
      viewModel.updateDraft(viewModel.state.value.draft.copy(title = "Dinner"))
      advanceTimeBy(250)
      viewModel.updateCategory(7)
      advanceTimeBy(500)
      advanceUntilIdle()

      assertEquals(0, inferenceCalls)
      assertEquals(7, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `latest title cancels previous inference debounce`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val requested = mutableListOf<String>()
      val viewModel = viewModelWithInference { title, _ ->
        requested += title
        42
      }
      viewModel.updateCategories(sampleCategories)
      viewModel.updateDraft(viewModel.state.value.draft.copy(title = "Old title"))
      advanceTimeBy(250)
      viewModel.applyReceipt(ReceiptScan(title = "New title"))
      advanceTimeBy(500)
      advanceUntilIdle()

      assertEquals(listOf("New title"), requested)
      assertEquals(42, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun `late result from an old title cannot replace the latest suggestion`() = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
      val oldResult = CompletableDeferred<Unit>()
      val viewModel = viewModelWithInference { title, _ ->
        if (title == "Old title") {
          kotlinx.coroutines.withContext(NonCancellable) { oldResult.await() }
          11
        } else 22
      }
      viewModel.updateCategories(sampleCategories)
      viewModel.updateDraft(viewModel.state.value.draft.copy(title = "Old title"))
      advanceTimeBy(500)
      runCurrent()
      viewModel.applyReceipt(ReceiptScan(title = "New title"))
      advanceTimeBy(500)
      runCurrent()
      assertEquals(22, viewModel.state.value.categoryId)

      oldResult.complete(Unit)
      advanceUntilIdle()

      assertEquals(22, viewModel.state.value.categoryId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  private fun viewModelWithInference(suggest: suspend (String, List<ExpenseCategory>) -> Int?) =
    ExpenseEntryViewModel(
      instanceUrl = "https://example.com",
      groupId = "group",
      participants = listOf(GroupParticipant("a", "Ada")),
      groupCurrencyCode = "USD",
      categoryInferenceFactory = { ExpenseCategoryInference(suggest) },
    )

  private companion object {
    val sampleCategories =
      listOf(ExpenseCategory(1, "Food", "Restaurant"), ExpenseCategory(2, "Travel", "Taxi"))
  }

  @Test
  fun `new expense exposes its stable ID for split allocation previews`() {
    val viewModel =
      ExpenseEntryViewModel(
        instanceUrl = "https://example.com",
        groupId = "group",
        participants = listOf(GroupParticipant("a", "Ada"), GroupParticipant("b", "Bea")),
        groupCurrencyCode = "USD",
        idGenerator = { "expense-id" },
      )

    assertEquals("expense-id", viewModel.state.value.expenseId)
    val amountSplit =
      viewModel.state.value.draft
        .copy(amountText = "10.01")
        .withSplitMode(SplitMode.BY_AMOUNT, viewModel.state.value.expenseId)
    assertEquals(setOf("5", "5.01"), amountSplit.participants.map { it.valueText }.toSet())
  }

  @Test
  fun `new expense starts with the remembered paid currency without changing group currency`() {
    val viewModel =
      ExpenseEntryViewModel(
        instanceUrl = "https://example.com",
        groupId = "group",
        participants = listOf(GroupParticipant("a", "Ada")),
        groupCurrencyCode = "EUR",
        lastPaidCurrencyCode = "USD",
      )

    assertEquals("EUR", viewModel.state.value.draft.groupCurrencyCode)
    assertEquals("USD", viewModel.state.value.draft.originalCurrencyCode)
    assertTrue(viewModel.state.value.draft.conversionRequired)
  }

  @Test
  fun `receipt total remains available after toggling conversion currency`() {
    val viewModel =
      ExpenseEntryViewModel(
        instanceUrl = "https://example.com",
        groupId = "group",
        participants = listOf(GroupParticipant("a", "Ada")),
        groupCurrencyCode = "EUR",
      )
    viewModel.updateDraft(
      viewModel.state.value.draft.copy(originalCurrencyCode = "USD", locale = Locale.US)
    )

    viewModel.applyReceipt(ReceiptScan(total = BigDecimal("15.95")))
    val scanned = viewModel.state.value.draft

    assertEquals("15.95", scanned.originalAmountText)
    assertEquals("15.95", scanned.amountText)
    assertEquals("15.95", scanned.copy(originalCurrencyCode = "EUR").amountText)

    val values =
      state(
          draft =
            scanned.copy(originalCurrencyCode = null, amountText = "15.95", locale = Locale.US)
        )
        .toExpenseFormValues()
    assertEquals(null, values.originalAmount)
    assertEquals(null, values.originalCurrency)
    assertEquals(null, values.conversionRate)
  }

  @Test
  fun `converted expense serializes original amount and conversion fields together`() {
    val draft =
      ExpenseFormDraft(
        title = "Lunch",
        amountText = "9.00",
        paidById = "a",
        participants = listOf(ParticipantShareDraft("a", "Ada", isIncluded = true)),
        groupCurrencyCode = "EUR",
        originalCurrencyCode = "USD",
        originalAmountText = "10.00",
        conversionRateText = "0.9",
      )

    val values = state(draft = draft).toExpenseFormValues()

    assertEquals(1_000L, values.originalAmount)
    assertEquals("USD", values.originalCurrency)
    assertEquals("0.9", values.conversionRate)
  }

  @Test
  fun `post-success persistence completes if its route owner is cancelled`() = runBlocking {
    val started = CompletableDeferred<Unit>()
    val finishPersistence = CompletableDeferred<Unit>()
    var persisted = false
    val job = launch {
      persistPostSuccess {
        started.complete(Unit)
        finishPersistence.await()
        persisted = true
      }
    }

    started.await()
    job.cancel()
    assertFalse(persisted)
    finishPersistence.complete(Unit)
    job.join()

    assertEquals(true, persisted)
  }

  @Test
  fun `invalid remembered currency is ignored`() {
    val viewModel =
      ExpenseEntryViewModel(
        instanceUrl = "https://example.com",
        groupId = "group",
        participants = listOf(GroupParticipant("a", "Ada")),
        groupCurrencyCode = "EUR",
        lastPaidCurrencyCode = "ZZZ",
      )

    assertEquals(null, viewModel.state.value.draft.originalCurrencyCode)
    assertEquals(false, viewModel.state.value.draft.conversionRequired)
  }

  @Test
  fun `BY_AMOUNT sends raw minor units using group currency precision`() {
    val form =
      state(
          draft =
            ExpenseFormDraft(
              title = "Utilities",
              amountText = "1234",
              paidById = "p1",
              splitMode = SplitMode.BY_AMOUNT,
              participants =
                listOf(
                  ParticipantShareDraft("p1", "A", isIncluded = true, valueText = "500"),
                  ParticipantShareDraft("p2", "B", isIncluded = true, valueText = "734"),
                ),
              minorUnitDigits = 0,
              groupCurrencyCode = "JPY",
              locale = Locale.US,
            )
        )
        .toExpenseFormValues()

    assertEquals(1234L, form.amount)
    assertEquals(listOf(500L, 734L), form.paidFor.map { it.shares })
  }

  @Test
  fun `share and percentage modes encode hundredths independent of currency`() {
    val values =
      state(
          draft =
            ExpenseFormDraft(
              title = "Dinner",
              amountText = "12",
              paidById = "p1",
              splitMode = SplitMode.BY_SHARES,
              participants =
                listOf(ParticipantShareDraft("p1", "A", isIncluded = true, valueText = "1.25")),
              minorUnitDigits = 0,
              groupCurrencyCode = "JPY",
              locale = Locale.US,
            )
        )
        .toExpenseFormValues()

    assertEquals(12L, values.amount)
    assertEquals(125L, values.paidFor.single().shares)
  }

  @Test
  fun `converted expense uses each currency precision and ISO instant date`() {
    val form =
      state(
          draft =
            ExpenseFormDraft(
              title = "Lunch",
              paidById = "p1",
              participants = listOf(ParticipantShareDraft("p1", "A", isIncluded = true)),
              groupCurrencyCode = "EUR",
              originalCurrencyCode = "USD",
              originalAmountText = "10.00",
              conversionRateText = "0.9",
              minorUnitDigits = 2,
              locale = Locale.US,
            ),
          expenseDate = LocalDate.parse("2026-04-18"),
        )
        .toExpenseFormValues()

    assertEquals(900L, form.amount)
    assertEquals(1000L, form.originalAmount)
    assertEquals("USD", form.originalCurrency)
    assertEquals("0.9", form.conversionRate)
    assertEquals("2026-04-18T00:00:00.000Z", form.expenseDate)
  }

  @Test
  fun `an ambiguous create that reached the server is not written twice`() =
    kotlinx.coroutines.runBlocking {
      assertEquals(
        CreateRecovery.Committed,
        recoverAmbiguousCreate({ id -> id == "submitted" }, "submitted"),
      )
      assertEquals(
        CreateRecovery.RetryWithFreshId,
        recoverAmbiguousCreate({ false }, "submitted"),
      )
    }

  @Test
  fun `an unanswerable probe is uncertain rather than a blind retry`() =
    kotlinx.coroutines.runBlocking {
      assertEquals(
        CreateRecovery.Uncertain,
        recoverAmbiguousCreate({ throw java.io.IOException("offline") }, "submitted"),
      )
      assertEquals(
        CreateRecovery.RetryWithFreshId,
        recoverAmbiguousCreate(null, "submitted"),
      )
    }

  @Test
  fun `a failed ambiguous create advances to a fresh ID before retry`() {
    val generated = ArrayDeque(listOf("first-expense-id", "retry-expense-id"))
    val ids = ExpenseAttemptIds { generated.removeFirst() }
    val possiblyCommittedId = ids.currentId

    ids.advanceAfterFailure()

    assertEquals("first-expense-id", possiblyCommittedId)
    assertEquals("retry-expense-id", ids.currentId)
    assertNotEquals(possiblyCommittedId, ids.currentId)
  }

  @Test
  fun `generated retry ids are nanoid length and URL safe`() {
    val first = NanoExpenseId.generate()
    val second = NanoExpenseId.generate()

    assertEquals(21, first.length)
    assertTrue(first.matches(Regex("[-_0-9a-zA-Z]{21}")))
    assertNotEquals(first, second)
  }

  private fun state(
    draft: ExpenseFormDraft,
    expenseDate: LocalDate = LocalDate.parse("2026-04-18"),
  ) = ExpenseEntryUiState(draft = draft, expenseDate = expenseDate)
}
