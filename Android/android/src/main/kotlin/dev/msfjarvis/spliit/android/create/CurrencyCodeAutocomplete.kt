/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.create

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Currency
import java.util.Locale

/** A currency suitable for the group currency picker. */
data class CurrencyOption(val code: String, val symbol: String, val name: String)

/** Currency choices offered by the platform, ordered for the active locale. */
fun currencyOptions(locale: Locale = Locale.getDefault()): List<CurrencyOption> =
  Currency.getAvailableCurrencies()
    .map { currency ->
      CurrencyOption(
        code = currency.currencyCode,
        symbol = currency.getSymbol(locale),
        name = currency.getDisplayName(locale),
      )
    }
    .distinctBy(CurrencyOption::code)
    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/** Filters by ISO code or localized currency name. */
fun filterCurrencyOptions(options: List<CurrencyOption>, query: String): List<CurrencyOption> {
  val normalized = query.trim()
  if (normalized.isEmpty()) return options
  return options.filter {
    it.code.contains(normalized, ignoreCase = true) ||
      it.name.contains(normalized, ignoreCase = true) ||
      it.symbol.contains(normalized, ignoreCase = true)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyCodeAutocomplete(
  value: String,
  label: String,
  onValueChange: (String) -> Unit,
  onCurrencySelected: (CurrencyOption) -> Unit,
  isError: Boolean = false,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val options = remember { currencyOptions() }
  val matches = remember(value, options) { filterCurrencyOptions(options, value).take(8) }
  ExposedDropdownMenuBox(
    expanded = expanded && matches.isNotEmpty(),
    onExpandedChange = { expanded = it },
  ) {
    OutlinedTextField(
      value = value,
      onValueChange = {
        onValueChange(if (it.length <= 3) it.uppercase(Locale.ROOT) else it)
        expanded = true
      },
      label = { Text(label) },
      modifier = modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
      singleLine = true,
      isError = isError,
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
    )
    ExposedDropdownMenu(
      expanded = expanded && matches.isNotEmpty(),
      onDismissRequest = { expanded = false },
    ) {
      matches.forEach { option ->
        DropdownMenuItem(
          text = {
            Column {
              Text(option.code)
              Text("${option.name} · ${option.symbol}", modifier = Modifier.padding(top = 2.dp))
            }
          },
          onClick = {
            onCurrencySelected(option)
            expanded = false
          },
        )
      }
    }
  }
}
