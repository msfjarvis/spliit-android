/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.msfjarvis.spliit.android.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CategoryPickerRoute(instanceUrl: String, selected: Int, onSelected: (Int) -> Unit) {
  val categories by
    produceState<Result<List<ExpenseCategory>>?>(initialValue = null, instanceUrl) {
      value =
        try {
          Result.success(withContext(Dispatchers.IO) { HttpsCategoriesApi().list(instanceUrl) })
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (error: Exception) {
          Result.failure(error)
        }
    }
  if (categories?.isFailure == true) Text(stringResource(R.string.categories_load_error))
  else CategoryPicker(categories?.getOrNull().orEmpty(), selected, onSelected)
}

@Composable
fun CategoryPicker(categories: List<ExpenseCategory>, selected: Int, onSelected: (Int) -> Unit) {
  val resources = LocalContext.current.resources
  var expanded by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf("") }
  val ordered = categories.sortedWith { a, b ->
    val left = ExpenseCategoryName.name(resources, a.grouping, a.name)
    val right = ExpenseCategoryName.name(resources, b.grouping, b.name)
    java.text.Collator.getInstance().compare(left, right)
  }
  val chosen = categories.firstOrNull { it.id == selected }
  Box {
    TextButton(onClick = { expanded = true }, enabled = categories.isNotEmpty()) {
      Text(
        "${stringResource(R.string.expense_category)}: " +
          (chosen?.let { ExpenseCategoryName.name(resources, it.grouping, it.name) }
            ?: "Tap to choose"),
        maxLines = 1,
      )
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search categories") },
        singleLine = true,
      )
      ordered
        .filter { category ->
          ExpenseCategoryName.name(resources, category.grouping, category.name)
            .contains(query, ignoreCase = true)
        }
        .forEach { category ->
          DropdownMenuItem(
            text = { Text(ExpenseCategoryName.name(resources, category.grouping, category.name)) },
            onClick = {
              expanded = false
              query = ""
              onSelected(category.id)
            },
          )
        }
    }
  }
}
