/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import android.util.Log
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.msfjarvis.spliit.android.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "SpliitCategories"

@Composable
fun CategoryPickerRoute(
  instanceUrl: String,
  selected: Int,
  onSelected: (Int) -> Unit,
  onCategoriesLoaded: (List<ExpenseCategory>) -> Unit = {},
) {
  val categories by
    produceState<Result<List<ExpenseCategory>>?>(initialValue = null, instanceUrl) {
      value =
        try {
          Result.success(withContext(Dispatchers.IO) { HttpsCategoriesApi().list(instanceUrl) })
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (error: Exception) {
          Log.e(TAG, "categories load failed instance=$instanceUrl", error)
          Result.failure(error)
        }
    }
  val loadedCategories = categories?.getOrNull().orEmpty()
  LaunchedEffect(loadedCategories) {
    if (loadedCategories.isNotEmpty()) {
      Log.i(TAG, "categories loaded count=${loadedCategories.size} instance=$instanceUrl")
      onCategoriesLoaded(loadedCategories)
    }
  }
  if (categories?.isFailure == true) Text(stringResource(R.string.categories_load_error))
  else CategoryPicker(loadedCategories, selected, onSelected)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPicker(categories: List<ExpenseCategory>, selected: Int, onSelected: (Int) -> Unit) {
  val resources = LocalContext.current.resources
  var expanded by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf("") }
  val searchFocusRequester = remember { FocusRequester() }
  val ordered = categories.sortedWith { a, b ->
    val left = ExpenseCategoryName.name(resources, a.grouping, a.name)
    val right = ExpenseCategoryName.name(resources, b.grouping, b.name)
    java.text.Collator.getInstance().compare(left, right)
  }
  val chosen = categories.firstOrNull { it.id == selected }
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
    OutlinedTextField(
      value =
        chosen?.let { ExpenseCategoryName.name(resources, it.grouping, it.name) }
          ?: stringResource(R.string.category_choose),
      onValueChange = {},
      readOnly = true,
      enabled = categories.isNotEmpty(),
      label = { Text(stringResource(R.string.expense_category)) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
      singleLine = true,
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = {
        expanded = false
        query = ""
      },
    ) {
      LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(stringResource(R.string.category_search)) },
        modifier = Modifier.focusRequester(searchFocusRequester),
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
