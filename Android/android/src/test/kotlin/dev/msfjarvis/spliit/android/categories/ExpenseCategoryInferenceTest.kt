/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExpenseCategoryInferenceTest {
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
