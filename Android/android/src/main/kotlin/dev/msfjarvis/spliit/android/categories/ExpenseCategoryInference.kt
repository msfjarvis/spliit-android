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
        FeatureStatus.DOWNLOADING,
        FeatureStatus.UNAVAILABLE -> return null
      }

      val groups = categories.groupBy(ExpenseCategory::grouping)
      if (groups.size < 2 || groups.size > 25) return null
      val groupResult =
        decisionMaker.decide(
          state = cleanTitle,
          question =
            ChoiceQuestion(
              id = "expense_group",
              question = "Which expense category group best describes this expense title?",
              options =
                groups.keys.map { ChoiceQuestion.Option(it, "Expense in the $it group") } +
                  ChoiceQuestion.Option("none", "None of these groups fits"),
            ),
        )
      if (!isConfidentChoice(groupResult.selectedLabel, groupResult.probabilities)) return null

      val groupCategories = groups[groupResult.selectedLabel].orEmpty()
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
                groupCategories.map {
                  ChoiceQuestion.Option(it.name, "${it.name} expense")
                } + ChoiceQuestion.Option("none", "No specific category fits"),
            ),
        )
      if (!isConfidentChoice(categoryResult.selectedLabel, categoryResult.probabilities))
        return null
      groupCategories.firstOrNull { it.name == categoryResult.selectedLabel }?.id
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      null
    }
  }

  override fun close() = decisionMaker.close()
}

internal fun isConfidentChoice(selected: String, probabilities: Map<String, Float>): Boolean =
  selected != "none" && (probabilities[selected] ?: 0f) >= 0.55f
