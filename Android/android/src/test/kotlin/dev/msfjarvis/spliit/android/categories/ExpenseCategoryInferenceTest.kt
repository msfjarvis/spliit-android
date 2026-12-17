/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseCategoryInferenceTest {
  @Test
  fun `category choice labels remain unique for duplicate names and none`() {
    val choices =
      listOf(
        CategoryChoice("category:1", "1", "Cafe expense"),
        CategoryChoice("category:2", "2", "Cafe expense"),
      )
    val options =
      choices.toMlKitOptions() +
        com.google.mlkit.genai.decision.ChoiceQuestion.Option("none", "No specific category fits")

    assertEquals(listOf("category:1", "category:2", "none"), options.map { it.label })
    assertEquals(
      listOf("Cafe expense", "Cafe expense", "No specific category fits"),
      options.map { it.description },
    )
  }

  @Test
  fun `accepts a confident non-none decision`() {
    assertTrue(isConfidentChoice("Dining Out", mapOf("Dining Out" to 0.8f, "none" to 0.2f)))
  }

  @Test
  fun `rejects low confidence and none decisions`() {
    assertFalse(isConfidentChoice("Dining Out", mapOf("Dining Out" to 0.54f)))
    assertFalse(isConfidentChoice("none", mapOf("none" to 0.9f)))
    assertFalse(isConfidentChoice("missing", emptyMap()))
  }
}
