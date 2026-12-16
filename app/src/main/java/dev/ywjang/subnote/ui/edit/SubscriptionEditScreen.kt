package dev.ywjang.subnote.ui.edit

import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ywjang.subnote.R
import dev.ywjang.subnote.domain.model.BillingCycle
import dev.ywjang.subnote.domain.subscription.InputError
import dev.ywjang.subnote.ui.format.formatDate
import dev.ywjang.subnote.ui.format.labelRes
import java.time.LocalDate

@Composable
fun SubscriptionEditRoute(
    viewModel: SubscriptionEditViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onClose()
    }

    SubscriptionEditScreen(
        state = state,
        onBack = onClose,
        onSave = viewModel::save,
        onNameChange = viewModel::onNameChange,
        onNameSuggestionSelect = viewModel::onNameSuggestionSelect,
        onNameSuggestionsDismiss = viewModel::dismissNameSuggestions,
        onAmountChange = viewModel::onAmountChange,
        onCycleChange = viewModel::onCycleChange,
        onBillingDateChange = viewModel::onBillingDateChange,
        onPaymentMethodLabelChange = viewModel::onPaymentMethodLabelChange,
        onMemoChange = viewModel::onMemoChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionEditScreen(
    state: SubscriptionEditUiState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onNameSuggestionSelect: (String) -> Unit,
    onNameSuggestionsDismiss: () -> Unit,
    onAmountChange: (String) -> Unit,
    onCycleChange: (BillingCycle) -> Unit,
    onBillingDateChange: (LocalDate) -> Unit,
    onPaymentMethodLabelChange: (String) -> Unit,
    onMemoChange: (String) -> Unit,
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isEditing) R.string.edit_title_edit else R.string.edit_title_add))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onSave, enabled = !state.isLoading && !state.isSaving) {
                        Text(stringResource(R.string.edit_save))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.isLoading) return@Scaffold

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ServiceNameField(
                name = state.name,
                suggestions = state.nameSuggestions,
                errorRes = state.errors.messageFor(InputError.NAME_BLANK),
                onNameChange = onNameChange,
                onSuggestionSelect = onNameSuggestionSelect,
                onSuggestionsDismiss = onNameSuggestionsDismiss,
            )

            val amountError = state.errors.firstMessageOf(
                InputError.AMOUNT_BLANK,
                InputError.AMOUNT_HAS_DECIMAL,
                InputError.AMOUNT_NOT_NUMBER,
                InputError.AMOUNT_NOT_POSITIVE,
                InputError.AMOUNT_TOO_LARGE,
            )
            OutlinedTextField(
                value = state.amountText,
                onValueChange = onAmountChange,
                label = { Text(stringResource(R.string.edit_amount_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = amountError != null,
                supportingText = amountError?.let { { Text(stringResource(it)) } },
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text(stringResource(R.string.edit_cycle_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillingCycle.entries.forEach { cycle ->
                        FilterChip(
                            selected = state.cycle == cycle,
                            onClick = { onCycleChange(cycle) },
                            label = { Text(stringResource(cycle.labelRes)) },
                        )
                    }
                }
                state.errors.messageFor(InputError.CYCLE_MISSING)?.let {
                    Text(
                        stringResource(it),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            BillingDateField(
                date = state.billingDate,
                errorRes = state.errors.messageFor(InputError.DATE_MISSING),
                onClick = { showDatePicker = true },
            )

            OutlinedTextField(
                value = state.paymentMethodLabel,
                onValueChange = onPaymentMethodLabelChange,
                label = { Text(stringResource(R.string.edit_payment_label)) },
                singleLine = true,
                supportingText = { Text(stringResource(R.string.edit_payment_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.memo,
                onValueChange = onMemoChange,
                label = { Text(stringResource(R.string.edit_memo_label)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDatePicker) {
        BillingDatePickerDialog(
            initialDate = state.billingDate,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                onBillingDateChange(it)
                showDatePicker = false
            },
        )
    }
}

/** 서비스명 입력란. 입력과 일치하는 카탈로그 후보를 아래에 보여준다(명세 002). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServiceNameField(
    name: String,
    suggestions: List<String>,
    @StringRes errorRes: Int?,
    onNameChange: (String) -> Unit,
    onSuggestionSelect: (String) -> Unit,
    onSuggestionsDismiss: () -> Unit,
) {
    ExposedDropdownMenuBox(
        expanded = suggestions.isNotEmpty(),
        // 후보 목록은 입력에 따라 열리므로, 사용자가 상자를 눌러 여닫는 동작은 무시한다.
        onExpandedChange = {},
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.edit_name_label)) },
            singleLine = true,
            isError = errorRes != null,
            supportingText = errorRes?.let { { Text(stringResource(it)) } },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(
            expanded = suggestions.isNotEmpty(),
            onDismissRequest = onSuggestionsDismiss,
        ) {
            suggestions.forEach { suggestion ->
                DropdownMenuItem(
                    text = { Text(suggestion) },
                    onClick = { onSuggestionSelect(suggestion) },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Composable
private fun BillingDateField(date: LocalDate?, @StringRes errorRes: Int?, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            if (it is PressInteraction.Release) onClick()
        }
    }
    OutlinedTextField(
        value = date?.let(::formatDate).orEmpty(),
        onValueChange = {},
        readOnly = true,
        label = { Text(stringResource(R.string.edit_date_label)) },
        placeholder = { Text(stringResource(R.string.edit_date_placeholder)) },
        trailingIcon = {
            IconButton(onClick = onClick) {
                Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.edit_date_pick))
            }
        },
        isError = errorRes != null,
        supportingText = errorRes?.let { { Text(stringResource(it)) } },
        interactionSource = interactionSource,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BillingDatePickerDialog(
    initialDate: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    // DatePicker는 UTC 자정 기준 밀리초를 쓴다. 날짜 계산이 아니라 형식 변환만 한다.
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.let { it.toEpochDay() * MILLIS_PER_DAY },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let {
                        onConfirm(LocalDate.ofEpochDay(Math.floorDiv(it, MILLIS_PER_DAY)))
                    }
                },
                enabled = pickerState.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.date_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.date_picker_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

@StringRes
private fun Set<InputError>.messageFor(error: InputError): Int? =
    if (error in this) error.messageRes else null

@StringRes
private fun Set<InputError>.firstMessageOf(vararg errors: InputError): Int? =
    errors.firstOrNull { it in this }?.messageRes

@get:StringRes
private val InputError.messageRes: Int
    get() = when (this) {
        InputError.NAME_BLANK -> R.string.error_name_blank
        InputError.AMOUNT_BLANK -> R.string.error_amount_blank
        InputError.AMOUNT_HAS_DECIMAL -> R.string.error_amount_decimal
        InputError.AMOUNT_NOT_NUMBER -> R.string.error_amount_not_number
        InputError.AMOUNT_NOT_POSITIVE -> R.string.error_amount_not_positive
        InputError.AMOUNT_TOO_LARGE -> R.string.error_amount_too_large
        InputError.CYCLE_MISSING -> R.string.error_cycle_missing
        InputError.DATE_MISSING -> R.string.error_date_missing
    }
