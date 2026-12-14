/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.spliit.android.expense.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.msfjarvis.spliit.android.R
import dev.msfjarvis.spliit.android.domain.SplitMode
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormDraft
import dev.msfjarvis.spliit.android.domain.expense.ExpenseFormProblem
import dev.msfjarvis.spliit.android.domain.expense.ParticipantShareDraft
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun canSubmitExpense(uploadPending: Boolean, receiptScanPending: Boolean): Boolean =
  !uploadPending && !receiptScanPending

/**
 * All copy used by [ExpenseFormScreen]. Supply localized strings at the call site; this feature
 * deliberately does not own Android resources.
 */
data class ExpenseFormStrings(
  val title: String = "New expense",
  val expenseTitle: String = "What was it for?",
  val amount: String = "Amount",
  val originalCurrency: String = "Paid in currency (ISO code, optional)",
  val originalAmount: String = "Original amount",
  val conversionRate: String = "Exchange rate",
  val invalidCurrency: String = "Enter a valid currency code.",
  val date: String = "Date",
  val paidBy: String = "Paid by",
  val paidFor: String = "Paid for",
  val selectAll: String = "Select all",
  val selectNone: String = "Select none",
  val splitMode: String = "Split",
  val evenly: String = "Evenly",
  val shares: String = "Shares",
  val percentage: String = "Percent",
  val byAmount: String = "Amount",
  val amountUnit: String = "Amount",
  val reimbursement: String = "This is a reimbursement",
  val saveAsDefault: String = "Save this split as the group default",
  val submit: String = "Save",
  val saving: String = "Saving…",
  val saveError: String = "Could not save the expense. Try again.",
  val cancel: String = "Cancel",
  val addPhotoAction: String = "Attach photo",
  val readReceiptAction: String = "Read receipt photo",
  val tapToChoose: String = "Tap to choose",
  val titleTooShort: String = "Enter at least two characters.",
  val amountMissing: String = "You must enter an amount.",
  val invalidNumber: String = "Invalid number.",
  val amountZero: String = "The amount must not be zero.",
  val amountTooLarge: String = "The amount must be lower than 10,000,000.",
  val payerMissing: String = "You must select a participant.",
  val noParticipants: String = "The expense must be paid for at least one participant.",
  val shareNotPositive: String = "All shares must be higher than 0.",
  val amountsDoNotSum: String = "Sum of amounts must equal the expense amount.",
  val percentagesDoNotSum: String = "Sum of percentages must add up to 100.",
  val splitExplanation: (SplitMode) -> String = {
    when (it) {
      SplitMode.EVENLY -> "Everyone selected pays an equal part."
      SplitMode.BY_SHARES -> "Give anyone paying a larger part more shares."
      SplitMode.BY_PERCENTAGE -> "Percentages must add up to 100."
      SplitMode.BY_AMOUNT -> "Amounts must add up to the expense total."
    }
  },
  val dateLabel: (LocalDate) -> String = {
    it.format(
      DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
    )
  },
  val datedLabel: (String, String) -> String = { label, value -> "$label: $value" },
)

/**
 * Controlled expense editor. Every durable value is supplied by the caller and changed by
 * callbacks.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpenseFormScreen(
  draft: ExpenseFormDraft,
  expenseDate: LocalDate,
  expenseId: String? = null,
  isReimbursement: Boolean,
  strings: ExpenseFormStrings,
  saveAsDefault: Boolean = false,
  showSaveAsDefault: Boolean = false,
  onSaveAsDefaultChange: (Boolean) -> Unit = {},
  onDraftChange: (ExpenseFormDraft) -> Unit,
  onExpenseDateChange: (LocalDate) -> Unit,
  onReimbursementChange: (Boolean) -> Unit,
  onSubmit: () -> Unit,
  onCancel: () -> Unit,
  isSubmitting: Boolean = false,
  hasSaveError: Boolean = false,
  onAttachPhoto: () -> Unit = {},
  canAttachPhoto: Boolean = true,
  onReadReceiptPhoto: () -> Unit = {},
  receiptContent: @Composable () -> Unit = {},
  additionalContent: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var hasAttemptedSubmit by rememberSaveable { mutableStateOf(false) }
  var payerMenuExpanded by remember { mutableStateOf(false) }
  var datePickerVisible by remember { mutableStateOf(false) }
  var receiptMenuExpanded by rememberSaveable { mutableStateOf(false) }
  val currencyInput = draft.originalCurrencyCode.orEmpty().trim()
  val invalidCurrency =
    currencyInput.isNotEmpty() &&
      runCatching { java.util.Currency.getInstance(currencyInput.uppercase(Locale.ROOT)) }.isFailure

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(strings.title) },
        navigationIcon = {
          IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = strings.cancel)
          }
        },
        actions = {
          Button(
            enabled = !isSubmitting && !invalidCurrency,
            onClick = {
              hasAttemptedSubmit = true
              if (draft.isValid) onSubmit()
            },
          ) {
            Text(if (isSubmitting) strings.saving else strings.submit, maxLines = 1)
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButtonMenu(
        expanded = receiptMenuExpanded,
        button = {
          androidx.compose.material3.ToggleFloatingActionButton(
            checked = receiptMenuExpanded,
            onCheckedChange = { receiptMenuExpanded = it },
          ) {
            Icon(
              imageVector =
                if (receiptMenuExpanded) Icons.AutoMirrored.Filled.ReceiptLong
                else Icons.Filled.CameraAlt,
              contentDescription = strings.readReceiptAction,
            )
          }
        },
      ) {
        if (canAttachPhoto) {
          FloatingActionButtonMenuItem(
            onClick = {
              receiptMenuExpanded = false
              onAttachPhoto()
            },
            icon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
            text = { Text(strings.addPhotoAction) },
          )
        }
        FloatingActionButtonMenuItem(
          onClick = {
            receiptMenuExpanded = false
            onReadReceiptPhoto()
          },
          icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
          text = { Text(strings.readReceiptAction) },
        )
      }
    },
  ) { padding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(padding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      receiptContent()
      if (hasSaveError) Text(strings.saveError, color = MaterialTheme.colorScheme.error)
      OutlinedTextField(
        value = draft.title,
        onValueChange = { onDraftChange(draft.copy(title = it)) },
        label = { Text(strings.expenseTitle) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = hasAttemptedSubmit && ExpenseFormProblem.TitleTooShort in draft.problems,
      )
      problem(
        hasAttemptedSubmit && ExpenseFormProblem.TitleTooShort in draft.problems,
        strings.titleTooShort,
      )

      if (draft.groupCurrencyCode != null) {
        OutlinedTextField(
          value = draft.originalCurrencyCode.orEmpty(),
          onValueChange = { onDraftChange(draft.copy(originalCurrencyCode = it)) },
          label = { Text(strings.originalCurrency) },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          isError = invalidCurrency,
        )
        if (invalidCurrency) Text(strings.invalidCurrency, color = MaterialTheme.colorScheme.error)
      }
      val amountProblem = draft.problems.firstOrNull(::isAmountProblem)
      val originalAmountProblem = draft.problems.firstOrNull(::isOriginalAmountProblem)
      val conversionRateProblem = draft.problems.firstOrNull(::isConversionRateProblem)
      val showAmountProblem =
        shouldShowAmountProblem(
          conversionRequired = draft.conversionRequired,
          originalAmountProblem = originalAmountProblem,
          conversionRateProblem = conversionRateProblem,
        )
      OutlinedTextField(
        value = if (draft.conversionRequired) draft.originalAmountText else draft.amountText,
        onValueChange = {
          if (draft.conversionRequired) onDraftChange(draft.copy(originalAmountText = it))
          else onDraftChange(draft.copy(amountText = it))
        },
        label = { Text(if (draft.conversionRequired) strings.originalAmount else strings.amount) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError =
          hasAttemptedSubmit &&
            (if (draft.conversionRequired) originalAmountProblem != null
            else amountProblem != null),
      )
      if (
        hasAttemptedSubmit &&
          (if (draft.conversionRequired) originalAmountProblem != null else amountProblem != null)
      ) {
        val fieldProblem = if (draft.conversionRequired) originalAmountProblem else amountProblem
        fieldProblem?.let { problem(show = true, text = strings.messageFor(it)) }
      }
      if (draft.conversionRequired) {
        OutlinedTextField(
          value = draft.conversionRateText,
          onValueChange = { onDraftChange(draft.copy(conversionRateText = it)) },
          label = { Text(strings.conversionRate) },
          modifier = Modifier.fillMaxWidth(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          isError = hasAttemptedSubmit && conversionRateProblem != null,
        )
        if (hasAttemptedSubmit) {
          conversionRateProblem?.let {
            val message =
              when (it) {
                ExpenseFormProblem.ConversionRateMissing ->
                  stringResource(R.string.expense_rate_missing)
                ExpenseFormProblem.ConversionRateNotPositive ->
                  stringResource(R.string.expense_rate_positive)
                else -> strings.messageFor(it)
              }
            problem(show = true, text = message)
          }
          if (showAmountProblem) {
            amountProblem?.let { problem(show = true, text = strings.messageFor(it)) }
          }
        }
      }

      additionalContent()
      OutlinedTextField(
        value = strings.dateLabel(expenseDate),
        onValueChange = {},
        readOnly = true,
        label = { Text(strings.date) },
        modifier =
          Modifier.fillMaxWidth()
            .clickable(role = Role.Button) { datePickerVisible = true }
            .pointerInput(Unit) {
              awaitEachGesture {
                awaitFirstDown(pass = PointerEventPass.Initial)
                if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                  datePickerVisible = true
                }
              }
            },
        singleLine = true,
        trailingIcon = {
          IconButton(onClick = { datePickerVisible = true }) {
            Icon(Icons.Filled.CalendarToday, contentDescription = strings.date)
          }
        },
      )

      val selectedPayer = draft.participants.firstOrNull { it.id == draft.paidById }
      ExposedDropdownMenuBox(
        expanded = payerMenuExpanded,
        onExpandedChange = { payerMenuExpanded = it && draft.participants.isNotEmpty() },
      ) {
        OutlinedTextField(
          value = selectedPayer?.name.orEmpty(),
          onValueChange = {},
          readOnly = true,
          label = { Text(strings.paidBy) },
          placeholder = { Text(strings.tapToChoose) },
          enabled = draft.participants.isNotEmpty(),
          trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payerMenuExpanded) },
          modifier =
            Modifier.fillMaxWidth()
              .menuAnchor(
                ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                enabled = draft.participants.isNotEmpty(),
              ),
          singleLine = true,
          isError = hasAttemptedSubmit && ExpenseFormProblem.PayerMissing in draft.problems,
        )
        ExposedDropdownMenu(
          expanded = payerMenuExpanded,
          onDismissRequest = { payerMenuExpanded = false },
        ) {
          draft.participants.forEach { participant ->
            DropdownMenuItem(
              text = { Text(participant.name) },
              onClick = {
                payerMenuExpanded = false
                onDraftChange(draft.copy(paidById = participant.id))
              },
            )
          }
        }
      }
      problem(
        hasAttemptedSubmit && ExpenseFormProblem.PayerMissing in draft.problems,
        strings.payerMissing,
      )

      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          strings.paidFor,
          modifier = Modifier.weight(1f),
          style = MaterialTheme.typography.titleMedium,
        )
        TextButton(
          onClick = {
            val allIncluded =
              draft.participants.isNotEmpty() &&
                draft.participants.all(ParticipantShareDraft::isIncluded)
            onDraftChange(draft.setParticipantsIncluded(!allIncluded))
          }
        ) {
          Text(
            if (
              draft.participants.isNotEmpty() &&
                draft.participants.all(ParticipantShareDraft::isIncluded)
            )
              strings.selectNone
            else strings.selectAll,
            maxLines = 1,
          )
        }
      }

      Text(strings.splitMode, style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SplitMode.entries.forEach { mode ->
          FilterChip(
            selected = draft.splitMode == mode,
            onClick = { onDraftChange(draft.withSplitMode(mode, expenseId)) },
            label = { Text(strings.modeName(mode), maxLines = 1) },
          )
        }
      }

      draft.participants.forEach { participant ->
        ParticipantShareRow(
          participant = participant,
          splitMode = draft.splitMode,
          strings = strings,
          hasAttemptedSubmit = hasAttemptedSubmit,
          problem = draft.problemsForParticipant(participant.id).firstOrNull(),
          onChange = { changed ->
            onDraftChange(draft.updateParticipant(changed))
          },
        )
      }
      if (hasAttemptedSubmit)
        draft.problems.firstOrNull(::isSplitProblem)?.let {
          Text(
            strings.messageFor(it),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      else {
        Text(
          strings.splitExplanation(draft.splitMode),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(
          checked = isReimbursement,
          onCheckedChange = onReimbursementChange,
        )
        Text(strings.reimbursement)
      }
      if (showSaveAsDefault) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          androidx.compose.material3.Checkbox(
            checked = saveAsDefault,
            onCheckedChange = onSaveAsDefaultChange,
          )
          Text(strings.saveAsDefault)
        }
      }
      Spacer(Modifier.size(8.dp))
    }
  }

  if (datePickerVisible) {
    val datePickerState =
      rememberDatePickerState(initialSelectedDateMillis = expenseDate.toEpochMillis())
    DatePickerDialog(
      onDismissRequest = { datePickerVisible = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { onExpenseDateChange(it.toLocalDate()) }
            datePickerVisible = false
          }
        ) {
          Text(strings.submit)
        }
      },
      dismissButton = {
        TextButton(onClick = { datePickerVisible = false }) { Text(strings.cancel) }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

@Composable
private fun ParticipantShareRow(
  participant: ParticipantShareDraft,
  splitMode: SplitMode,
  strings: ExpenseFormStrings,
  hasAttemptedSubmit: Boolean,
  problem: ExpenseFormProblem?,
  onChange: (ParticipantShareDraft) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    androidx.compose.material3.Checkbox(
      checked = participant.isIncluded,
      onCheckedChange = { onChange(participant.copy(isIncluded = it)) },
    )
    Text(participant.name, modifier = Modifier.weight(1f))
    if (participant.isIncluded && splitMode != SplitMode.EVENLY) {
      OutlinedTextField(
        value = participant.valueText,
        onValueChange = { onChange(participant.copy(valueText = it)) },
        label = { Text(strings.unitName(splitMode)) },
        modifier = Modifier.weight(1f),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = hasAttemptedSubmit && problem != null,
      )
    }
  }
  if (hasAttemptedSubmit && problem != null) {
    Text(
      strings.messageFor(problem),
      color = MaterialTheme.colorScheme.error,
      style = MaterialTheme.typography.bodySmall,
    )
  }
}

internal fun ExpenseFormDraft.updateParticipant(changed: ParticipantShareDraft): ExpenseFormDraft =
  copy(participants = participants.map { if (it.id == changed.id) changed else it })

internal fun ExpenseFormDraft.setParticipantsIncluded(included: Boolean): ExpenseFormDraft =
  copy(participants = participants.map { it.copy(isIncluded = included) })

private fun ExpenseFormStrings.modeName(mode: SplitMode): String =
  when (mode) {
    SplitMode.EVENLY -> evenly
    SplitMode.BY_SHARES -> shares
    SplitMode.BY_PERCENTAGE -> percentage
    SplitMode.BY_AMOUNT -> byAmount
  }

private fun ExpenseFormStrings.unitName(mode: SplitMode): String =
  when (mode) {
    SplitMode.EVENLY -> ""
    SplitMode.BY_SHARES -> shares
    SplitMode.BY_PERCENTAGE -> percentage
    SplitMode.BY_AMOUNT -> amountUnit
  }

private fun ExpenseFormStrings.messageFor(problem: ExpenseFormProblem): String =
  when (problem) {
    ExpenseFormProblem.TitleTooShort -> titleTooShort
    ExpenseFormProblem.AmountMissing -> amountMissing
    ExpenseFormProblem.AmountNotANumber,
    ExpenseFormProblem.OriginalAmountNotANumber,
    ExpenseFormProblem.ConversionRateNotANumber -> invalidNumber
    ExpenseFormProblem.AmountZero,
    ExpenseFormProblem.OriginalAmountZero -> amountZero
    ExpenseFormProblem.AmountTooLarge,
    ExpenseFormProblem.OriginalAmountTooLarge -> amountTooLarge
    ExpenseFormProblem.PayerMissing -> payerMissing
    ExpenseFormProblem.NoParticipantsSelected -> noParticipants
    is ExpenseFormProblem.ShareNotANumber -> invalidNumber
    is ExpenseFormProblem.ShareNotPositive -> shareNotPositive
    is ExpenseFormProblem.AmountsDoNotSumToTotal -> amountsDoNotSum
    is ExpenseFormProblem.PercentagesDoNotSumTo100 -> percentagesDoNotSum
    ExpenseFormProblem.OriginalAmountMissing -> amountMissing
    ExpenseFormProblem.ConversionRateMissing -> amountMissing
    ExpenseFormProblem.ConversionRateNotPositive -> amountZero
  }

@Composable
private fun problem(show: Boolean, text: String) {
  if (show)
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

internal fun shouldShowAmountProblem(
  conversionRequired: Boolean,
  originalAmountProblem: ExpenseFormProblem?,
  conversionRateProblem: ExpenseFormProblem?,
): Boolean = !conversionRequired || (originalAmountProblem == null && conversionRateProblem == null)

internal fun isAmountProblem(problem: ExpenseFormProblem): Boolean =
  when (problem) {
    ExpenseFormProblem.AmountMissing,
    ExpenseFormProblem.AmountNotANumber,
    ExpenseFormProblem.AmountZero,
    ExpenseFormProblem.AmountTooLarge -> true
    else -> false
  }

internal fun isOriginalAmountProblem(problem: ExpenseFormProblem): Boolean =
  when (problem) {
    ExpenseFormProblem.OriginalAmountMissing,
    ExpenseFormProblem.OriginalAmountNotANumber,
    ExpenseFormProblem.OriginalAmountZero,
    ExpenseFormProblem.OriginalAmountTooLarge -> true
    else -> false
  }

internal fun isConversionRateProblem(problem: ExpenseFormProblem): Boolean =
  when (problem) {
    ExpenseFormProblem.ConversionRateMissing,
    ExpenseFormProblem.ConversionRateNotANumber,
    ExpenseFormProblem.ConversionRateNotPositive -> true
    else -> false
  }

private fun isSplitProblem(problem: ExpenseFormProblem): Boolean =
  when (problem) {
    ExpenseFormProblem.NoParticipantsSelected,
    is ExpenseFormProblem.AmountsDoNotSumToTotal,
    is ExpenseFormProblem.PercentagesDoNotSumTo100,
    is ExpenseFormProblem.ShareNotANumber,
    is ExpenseFormProblem.ShareNotPositive -> true
    else -> false
  }

private fun LocalDate.toEpochMillis(): Long =
  atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()

private fun Long.toLocalDate(): LocalDate =
  Instant.ofEpochMilli(this).atZone(ZoneId.of("UTC")).toLocalDate()

@Preview
@Composable
private fun ExpenseFormScreenPreview() {
  MaterialTheme {
    ExpenseFormScreen(
      draft =
        ExpenseFormDraft(
          title = "Dinner",
          amountText = "48.50",
          paidById = "ada",
          participants =
            listOf(
              ParticipantShareDraft("ada", "Ada", isIncluded = true),
              ParticipantShareDraft("lin", "Lin", isIncluded = true),
            ),
        ),
      expenseDate = LocalDate.now(),
      isReimbursement = false,
      strings = ExpenseFormStrings(),
      onDraftChange = {},
      onExpenseDateChange = {},
      onReimbursementChange = {},
      onSubmit = {},
      onCancel = {},
    )
  }
}
