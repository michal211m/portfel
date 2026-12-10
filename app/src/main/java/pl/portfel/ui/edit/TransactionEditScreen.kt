package pl.portfel.ui.edit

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.util.Money
import pl.portfel.domain.validation.FieldError
import pl.portfel.domain.validation.TransactionValidator
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.ColorDot
import pl.portfel.ui.common.ConfirmDialog
import pl.portfel.ui.common.DATE_FORMAT
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.messageRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun TransactionEditRoute(
    onBack: () -> Unit,
    viewModel: TransactionEditViewModel = viewModel(factory = TransactionEditViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel.messages, snackbar)
    LaunchedEffect(state.isFinished) { if (state.isFinished) onBack() }
    TransactionEditScreen(
        state = state,
        snackbarHostState = snackbar,
        actions = TransactionEditActions(
            onBack = onBack,
            onTypeChange = viewModel::onTypeChange,
            onAmountChange = viewModel::onAmountChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onCategoryChange = viewModel::onCategoryChange,
            onDateChange = viewModel::onDateChange,
            onNoteChange = viewModel::onNoteChange,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
        ),
    )
}

data class TransactionEditActions(
    val onBack: () -> Unit = {},
    val onTypeChange: (TransactionType) -> Unit = {},
    val onAmountChange: (String) -> Unit = {},
    val onCurrencyChange: (String) -> Unit = {},
    val onCategoryChange: (Long) -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onNoteChange: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditScreen(
    state: TransactionEditUiState,
    snackbarHostState: SnackbarHostState,
    actions: TransactionEditActions,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isEdit) R.string.title_edit_transaction else R.string.title_new_transaction)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (state.isEdit) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            CenteredContent(Modifier.padding(padding)) { CircularProgressIndicator(Modifier.padding(32.dp)) }
            return@Scaffold
        }
        CenteredContent(Modifier.padding(padding)) {
            Column(
                Modifier
                    .contentWidth()
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TypeSelector(state.type, actions.onTypeChange)
                AmountAndCurrency(state, actions)
                CategoryField(state, actions.onCategoryChange)
                DateField(state.date, state.validation.dateError, actions.onDateChange)
                OutlinedTextField(
                    value = state.note,
                    onValueChange = actions.onNoteChange,
                    label = { Text(stringResource(R.string.field_note)) },
                    modifier = Modifier.fillMaxWidth().testTag("note"),
                    isError = state.validation.noteError != null,
                    supportingText = {
                        Text(
                            state.validation.noteError?.let { stringResource(it.messageRes()) }
                                ?: "${state.note.length}/${TransactionValidator.MAX_NOTE_LENGTH}",
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                )
                Button(
                    onClick = actions.onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("save"),
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_transaction_title),
            text = stringResource(R.string.dialog_delete_transaction_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = actions.onDelete,
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeSelector(selected: TransactionType, onChange: (TransactionType) -> Unit) {
    val options = listOf(TransactionType.EXPENSE to R.string.expense, TransactionType.INCOME to R.string.income_single)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (type, label) ->
            SegmentedButton(
                selected = selected == type,
                onClick = { onChange(type) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(label)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountAndCurrency(state: TransactionEditUiState, actions: TransactionEditActions) {
    var currencyOpen by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.amountText,
            onValueChange = actions.onAmountChange,
            label = { Text(stringResource(R.string.field_amount)) },
            modifier = Modifier.weight(1f).testTag("amount"),
            isError = state.validation.amountError != null,
            supportingText = {
                val err = state.validation.amountError ?: state.validation.currencyError
                when {
                    err != null -> Text(stringResource(err.messageRes()))
                    state.convertedPreview != null -> Text(
                        stringResource(R.string.converted_preview, Money.format(state.convertedPreview!!), state.rate ?: 0.0),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            singleLine = true,
        )
        ExposedDropdownMenuBox(
            expanded = currencyOpen,
            onExpandedChange = { currencyOpen = it },
            modifier = Modifier.weight(0.6f),
        ) {
            OutlinedTextField(
                value = state.currency,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.field_currency)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyOpen) },
                isError = state.validation.currencyError != null,
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                singleLine = true,
            )
            ExposedDropdownMenu(expanded = currencyOpen, onDismissRequest = { currencyOpen = false }) {
                state.availableCurrencies.forEach { code ->
                    DropdownMenuItem(text = { Text(code) }, onClick = {
                        actions.onCurrencyChange(code)
                        currencyOpen = false
                    })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryField(state: TransactionEditUiState, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = state.categories.firstOrNull { it.id == state.categoryId }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = selected?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.field_category)) },
            leadingIcon = selected?.let { { ColorDot(it.colorArgb) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            isError = state.validation.categoryError != null,
            supportingText = state.validation.categoryError?.let { { Text(stringResource(it.messageRes())) } },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).testTag("category"),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.categories.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c.name) },
                    leadingIcon = { ColorDot(c.colorArgb) },
                    onClick = { onChange(c.id); open = false },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(date: LocalDate, error: FieldError?, onChange: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = date.format(DATE_FORMAT),
        onValueChange = {},
        readOnly = true,
        label = { Text(stringResource(R.string.field_date)) },
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it.messageRes())) } },
        trailingIcon = {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.cd_pick_date))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
    if (open) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(pickerState)
        }
    }
}

