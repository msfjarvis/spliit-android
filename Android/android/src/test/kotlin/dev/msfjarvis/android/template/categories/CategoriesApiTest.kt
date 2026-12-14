/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.categories

import dev.msfjarvis.android.template.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class CategoriesApiTest {
  private val api = HttpsCategoriesApi()

  @Test
  fun decodesRecordedCategoriesFixture() {
    val body = checkNotNull(javaClass.getResource("/fixtures/categories-list.json")).readText()
    val categories = api.decodeCategoriesResponse(body)

    assertEquals(44, categories.size)
    assertEquals(ExpenseCategory(0, "Uncategorized", "General"), categories.first())
    assertEquals(ExpenseCategory(43, "Life", "Donation"), categories.last())
    assertEquals("Bus/Train", categories[29].name)
    assertEquals("Heat/Gas", categories[39].name)
  }

  @Test
  fun rejectsMalformedCategoryResponseAsDecodingFailure() {
    val error =
      assertThrows(CategoriesApiException.Decoding::class.java) {
        api.decodeCategoriesResponse("{}")
      }

    assertEquals(true, error.cause != null)
  }

  @Test
  fun mapsKnownHeadingsAndNamesAndLeavesUnknownValuesUnmapped() {
    assertEquals(
      R.string.category_group_food_and_drink,
      ExpenseCategoryName.headingResource("Food and Drink"),
    )
    assertEquals(
      R.string.category_name_bus_train,
      ExpenseCategoryName.nameResource("Transportation", "Bus/Train"),
    )
    assertEquals(
      R.string.category_name_heat_gas,
      ExpenseCategoryName.nameResource("Utilities", "Heat/Gas"),
    )
    assertNull(ExpenseCategoryName.headingResource("Future grouping"))
    assertNull(ExpenseCategoryName.nameResource("Future grouping", "Future category"))
  }
}
