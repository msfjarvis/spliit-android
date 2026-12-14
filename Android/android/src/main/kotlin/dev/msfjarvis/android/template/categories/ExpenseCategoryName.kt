/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.categories

import android.content.res.Resources
import androidx.annotation.StringRes
import dev.msfjarvis.android.template.R

/** Client translations for the server-owned category vocabulary. */
object ExpenseCategoryName {
  /**
   * Returns a localized heading, retaining the server's text for categories added in the future.
   */
  fun heading(resources: Resources, grouping: String): String =
    headingResource(grouping)?.let(resources::getString) ?: grouping

  /** Returns a localized category name, retaining the server's text for unknown categories. */
  fun name(resources: Resources, grouping: String, name: String): String =
    nameResource(grouping, name)?.let(resources::getString) ?: name

  @StringRes
  fun headingResource(grouping: String): Int? =
    when (grouping) {
      "Uncategorized" -> R.string.category_group_uncategorized
      "Entertainment" -> R.string.category_group_entertainment
      "Food and Drink" -> R.string.category_group_food_and_drink
      "Home" -> R.string.category_group_home
      "Life" -> R.string.category_group_life
      "Transportation" -> R.string.category_group_transportation
      "Utilities" -> R.string.category_group_utilities
      else -> null
    }

  /** The grouping remains part of the key because category names can contain slashes. */
  @StringRes
  fun nameResource(grouping: String, name: String): Int? =
    when ("$grouping/$name") {
      "Uncategorized/General" -> R.string.category_name_general
      "Uncategorized/Payment" -> R.string.category_name_payment
      "Entertainment/Entertainment" -> R.string.category_name_entertainment
      "Entertainment/Games" -> R.string.category_name_games
      "Entertainment/Movies" -> R.string.category_name_movies
      "Entertainment/Music" -> R.string.category_name_music
      "Entertainment/Sports" -> R.string.category_name_sports
      "Food and Drink/Food and Drink" -> R.string.category_name_food_and_drink
      "Food and Drink/Dining Out" -> R.string.category_name_dining_out
      "Food and Drink/Groceries" -> R.string.category_name_groceries
      "Food and Drink/Liquor" -> R.string.category_name_liquor
      "Home/Home" -> R.string.category_name_home
      "Home/Electronics" -> R.string.category_name_electronics
      "Home/Furniture" -> R.string.category_name_furniture
      "Home/Household Supplies" -> R.string.category_name_household_supplies
      "Home/Maintenance" -> R.string.category_name_maintenance
      "Home/Mortgage" -> R.string.category_name_mortgage
      "Home/Pets" -> R.string.category_name_pets
      "Home/Rent" -> R.string.category_name_rent
      "Home/Services" -> R.string.category_name_services
      "Life/Childcare" -> R.string.category_name_childcare
      "Life/Clothing" -> R.string.category_name_clothing
      "Life/Donation" -> R.string.category_name_donation
      "Life/Education" -> R.string.category_name_education
      "Life/Gifts" -> R.string.category_name_gifts
      "Life/Insurance" -> R.string.category_name_insurance
      "Life/Medical Expenses" -> R.string.category_name_medical_expenses
      "Life/Taxes" -> R.string.category_name_taxes
      "Transportation/Transportation" -> R.string.category_name_transportation
      "Transportation/Bicycle" -> R.string.category_name_bicycle
      "Transportation/Bus/Train" -> R.string.category_name_bus_train
      "Transportation/Car" -> R.string.category_name_car
      "Transportation/Gas/Fuel" -> R.string.category_name_gas_fuel
      "Transportation/Hotel" -> R.string.category_name_hotel
      "Transportation/Parking" -> R.string.category_name_parking
      "Transportation/Plane" -> R.string.category_name_plane
      "Transportation/Taxi" -> R.string.category_name_taxi
      "Utilities/Utilities" -> R.string.category_name_utilities
      "Utilities/Cleaning" -> R.string.category_name_cleaning
      "Utilities/Electricity" -> R.string.category_name_electricity
      "Utilities/Heat/Gas" -> R.string.category_name_heat_gas
      "Utilities/Trash" -> R.string.category_name_trash
      "Utilities/TV/Phone/Internet" -> R.string.category_name_tv_phone_internet
      "Utilities/Water" -> R.string.category_name_water
      else -> null
    }
}
