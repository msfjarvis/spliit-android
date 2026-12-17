/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.decision.ChoiceQuestion
import com.google.mlkit.genai.decision.DecisionMaking
import java.util.Locale
import kotlinx.coroutines.CancellationException

private const val TAG = "SpliitCategoryInference"

/** Suggests a server category for an expense title, or null when the model cannot decide. */
fun interface ExpenseCategoryInference {
  suspend fun suggest(title: String, categories: List<ExpenseCategory>): Int?
}

/** On-device category inference backed by Gemini Nano through ML Kit Decisions. */
class MlKitExpenseCategoryInference : ExpenseCategoryInference, AutoCloseable {
  private val decisionMaker = DecisionMaking.getClient()

  override suspend fun suggest(title: String, categories: List<ExpenseCategory>): Int? {
    val started = System.nanoTime()
    val cleanTitle = title.trim()
    Log.i(TAG, "suggest start titleLength=${cleanTitle.length} categories=${categories.size}")
    if (cleanTitle.isEmpty()) {
      Log.i(TAG, "suggest skip reason=empty_title")
      return null
    }
    if (categories.isEmpty()) {
      Log.i(TAG, "suggest skip reason=no_categories")
      return null
    }

    return try {
      val status = decisionMaker.checkStatus()
      when (status) {
        FeatureStatus.AVAILABLE -> Log.i(TAG, "feature status=available")
        FeatureStatus.DOWNLOADABLE,
        FeatureStatus.DOWNLOADING -> {
          val downloadStarted = System.nanoTime()
          Log.i(TAG, "model download start status=$status")
          decisionMaker.download().collect { downloadStatus ->
            if (downloadStatus is DownloadStatus.DownloadFailed) {
              Log.e(
                TAG,
                "model download failed elapsedMs=${elapsedMs(downloadStarted)}",
                downloadStatus.e,
              )
              throw downloadStatus.e
            }
            Log.d(TAG, "model download status=$downloadStatus")
          }
          Log.i(TAG, "model download complete elapsedMs=${elapsedMs(downloadStarted)}")
          decisionMaker.warmup()
          Log.i(TAG, "model warmup complete elapsedMs=${elapsedMs(downloadStarted)}")
        }
        FeatureStatus.UNAVAILABLE -> {
          Log.i(TAG, "suggest skip reason=feature_unavailable elapsedMs=${elapsedMs(started)}")
          return null
        }
      }

      val groups = categories.groupBy(ExpenseCategory::grouping)
      Log.i(TAG, "category groups=${groups.size}")
      if (groups.size < 2 || groups.size > 25) {
        Log.i(TAG, "suggest skip reason=group_count groups=${groups.size}")
        return null
      }
      val groupChoices =
        groups.keys.mapIndexed { index, name ->
          CategoryChoice("group:$index", name, "Expense in the $name group")
        }
      val groupResult =
        decisionMaker.decide(
          state = cleanTitle,
          question =
            ChoiceQuestion(
              id = "expense_group",
              question = "Which expense category group best describes this expense title?",
              options =
                groupChoices.toMlKitOptions() +
                  ChoiceQuestion.Option("none", "None of these groups fits"),
            ),
        )
      val groupConfident = isConfidentChoice(groupResult.selectedLabel, groupResult.probabilities)
      Log.i(
        TAG,
        "group decision selected=${groupResult.selectedLabel} confident=$groupConfident probabilities=${groupResult.probabilities.toLogString()} elapsedMs=${elapsedMs(started)}",
      )
      if (!groupConfident) {
        Log.i(TAG, "suggest skip reason=group_low_confidence")
        return null
      }

      val selectedGroup = groupChoices.firstOrNull { it.label == groupResult.selectedLabel }
      if (selectedGroup == null) {
        Log.w(TAG, "suggest skip reason=unknown_group_label selected=${groupResult.selectedLabel}")
        return null
      }
      val groupCategories = groups[selectedGroup.value].orEmpty()
      Log.i(
        TAG,
        "category options group=${selectedGroup.value} options=${groupCategories.joinToString { "${it.id}:${it.grouping}/${it.name}" }}",
      )
      if (groupCategories.size == 1) {
        val categoryId = groupCategories.single().id
        Log.i(
          TAG,
          "suggest result categoryId=$categoryId reason=single_category_in_group elapsedMs=${elapsedMs(started)}",
        )
        return categoryId
      }
      if (groupCategories.size > 25) {
        Log.i(TAG, "suggest skip reason=category_count categories=${groupCategories.size}")
        return null
      }
      val categoryResult =
        decisionMaker.decide(
          state = cleanTitle,
          question =
            ChoiceQuestion(
              id = "expense_category",
              question = "Which specific expense category best describes this expense title?",
              options =
                groupCategories
                  .map {
                    CategoryChoice(
                      "category:${it.id}",
                      it.id.toString(),
                      "${it.name} expense in the ${it.grouping} group",
                    )
                  }
                  .toMlKitOptions() + ChoiceQuestion.Option("none", "No specific category fits"),
            ),
        )
      val categoryConfident =
        isConfidentChoice(categoryResult.selectedLabel, categoryResult.probabilities)
      Log.i(
        TAG,
        "category decision selected=${categoryResult.selectedLabel} confident=$categoryConfident probabilities=${categoryResult.probabilities.toLogString()} elapsedMs=${elapsedMs(started)}",
      )
      if (!categoryConfident) {
        Log.i(TAG, "suggest skip reason=category_low_confidence")
        return null
      }
      val selectedCategory = groupCategories.firstOrNull {
        "category:${it.id}" == categoryResult.selectedLabel
      }
      if (selectedCategory == null) {
        Log.w(
          TAG,
          "suggest skip reason=unknown_category_label selected=${categoryResult.selectedLabel}",
        )
        return null
      }
      Log.i(
        TAG,
        "suggest result categoryId=${selectedCategory.id} category=${selectedCategory.grouping}/${selectedCategory.name} elapsedMs=${elapsedMs(started)}",
      )
      selectedCategory.id
    } catch (cancelled: CancellationException) {
      Log.i(TAG, "suggest cancelled elapsedMs=${elapsedMs(started)}")
      throw cancelled
    } catch (error: Exception) {
      Log.e(TAG, "suggest error elapsedMs=${elapsedMs(started)}", error)
      null
    }
  }

  override fun close() = decisionMaker.close()
}

internal data class CategoryChoice(val label: String, val value: String, val description: String)

internal fun List<CategoryChoice>.toMlKitOptions() = map {
  ChoiceQuestion.Option(it.label, it.description)
}

internal fun isConfidentChoice(selected: String, probabilities: Map<String, Float>): Boolean =
  selected != "none" && (probabilities[selected] ?: 0f) >= 0.55f

private fun elapsedMs(started: Long): Long = (System.nanoTime() - started) / 1_000_000

private fun Map<String, Float>.toLogString(): String =
  entries
    .sortedByDescending { it.value }
    .joinToString(prefix = "[", postfix = "]") {
      "${it.key}=${String.format(Locale.ROOT, "%.3f", it.value)}"
    }
