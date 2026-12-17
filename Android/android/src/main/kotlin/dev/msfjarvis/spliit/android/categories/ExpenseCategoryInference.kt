/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.categories

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.decision.ChoiceQuestion
import com.google.mlkit.genai.decision.DecisionMaking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Suggests a server category for an expense title, or null when the model cannot decide. */
fun interface ExpenseCategoryInference {
  suspend fun suggest(title: String, categories: List<ExpenseCategory>): Int?
}

/** On-device category inference backed by Gemini Nano through ML Kit Decisions. */
class MlKitExpenseCategoryInference : ExpenseCategoryInference, AutoCloseable {
  private val decisionMaker = DecisionMaking.getClient()

  override suspend fun suggest(title: String, categories: List<ExpenseCategory>): Int? {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty() || categories.isEmpty()) return null

    return try {
      when (decisionMaker.checkStatus()) {
        FeatureStatus.AVAILABLE -> Unit
        FeatureStatus.DOWNLOADABLE -> {
          decisionMaker.download().collect { status ->
            if (status is DownloadStatus.DownloadFailed) throw status.e
          }
          decisionMaker.warmup()
        }
        FeatureStatus.DOWNLOADING -> awaitDownloadReady() ?: return null
        FeatureStatus.UNAVAILABLE -> return null
      }

      val groups = categories.groupBy(ExpenseCategory::grouping)
      if (groups.size < 2 || groups.size > 25) return null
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
      if (!isConfidentChoice(groupResult.selectedLabel, groupResult.probabilities)) return null

      val selectedGroup =
        groupChoices.firstOrNull { it.label == groupResult.selectedLabel } ?: return null
      val groupCategories = groups[selectedGroup.value].orEmpty()
      if (groupCategories.size == 1) return groupCategories.single().id
      if (groupCategories.size > 25) return null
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
      if (!isConfidentChoice(categoryResult.selectedLabel, categoryResult.probabilities))
        return null
      groupCategories.firstOrNull { "category:${it.id}" == categoryResult.selectedLabel }?.id
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }
  }

  private suspend fun awaitDownloadReady(): Boolean? {
    repeat(5) {
      delay(1_000)
      when (decisionMaker.checkStatus()) {
        FeatureStatus.AVAILABLE -> return true
        FeatureStatus.DOWNLOADABLE -> {
          decisionMaker.download().collect { status ->
            if (status is DownloadStatus.DownloadFailed) throw status.e
          }
          decisionMaker.warmup()
          return true
        }
        FeatureStatus.UNAVAILABLE -> return null
        FeatureStatus.DOWNLOADING -> Unit
      }
    }
    return null
  }

  override fun close() = decisionMaker.close()
}

internal data class CategoryChoice(val label: String, val value: String, val description: String)

internal fun List<CategoryChoice>.toMlKitOptions() = map {
  ChoiceQuestion.Option(it.label, it.description)
}

internal fun isConfidentChoice(selected: String, probabilities: Map<String, Float>): Boolean =
  selected != "none" && (probabilities[selected] ?: 0f) >= 0.55f
