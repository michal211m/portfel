package pl.portfel.ui.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.util.Money
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.ColorDot
import pl.portfel.ui.common.EmptyState
import pl.portfel.ui.common.MonthSelector
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.messageRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsRoute(viewModel: BudgetsViewModel = viewModel(factory = BudgetsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel.messages, snackbar)
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.title_budgets)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openNew) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_budget))
            }
        },
    ) { padding ->
        CenteredContent(Modifier.padding(padding)) {
            LazyColumn(
                Modifier.contentWidth().fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { MonthSelector(state.month, viewModel::setMonth) }
                if (state.items.isNotEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.budget_total, Money.format(state.totalSpent), Money.format(state.totalLimit)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
                if (!state.isLoading && state.items.isEmpty()) {
                    item { EmptyState(Icons.Filled.Savings, stringResource(R.string.empty_budgets)) }
                }
                items(state.items, key = { it.budget.id }) { item ->
                    BudgetCard(item, onClick = { viewModel.openEdit(item) })
                }
            }
        }
    }
    state.dialog?.let { dialog ->
        BudgetDialog(
            state = dialog,
            categories = state.expenseCategories,
            onCategory = viewModel::onDialogCategory,
            onLimit = viewModel::onDialogLimit,
            onSave = viewModel::saveDialog,
            onDelete = viewModel::deleteFromDialog,
            onDismiss = viewModel::dismissDialog,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetCard(item: BudgetProgress, onClick: () -> Unit) {
    val color = when {
        item.isExceeded -> MaterialTheme.colorScheme.error
        item.isWarning -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(item.categoryColor)
                Spacer(Modifier.width(8.dp))
                Text(item.categoryName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${(item.ratio * 100).toInt()}%", color = color, style = MaterialTheme.typography.titleMedium)
            }
            LinearProgressIndicator(
                progress = { item.ratio.coerceIn(0f, 1f) },
                color = color,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.budget_spent_of, Money.format(item.spentMinor), Money.format(item.budget.limitMinor)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (item.isExceeded) stringResource(R.string.budget_exceeded_by, Money.format(-item.remainingMinor))
                else stringResource(R.string.budget_remaining, Money.format(item.remainingMinor)),
                color = color,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetDialog(
    state: BudgetDialogState,
    categories: List<pl.portfel.domain.model.Category>,
    onCategory: (Long) -> Unit,
    onLimit: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val selected = categories.firstOrNull { it.id == state.categoryId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (state.budgetId == 0L) R.string.action_add_budget else R.string.title_edit_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                    OutlinedTextField(
                        value = selected?.name.orEmpty(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.field_category)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                        isError = state.categoryError != null,
                        supportingText = state.categoryError?.let { { Text(stringResource(it.messageRes())) } },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, leadingIcon = { ColorDot(c.colorArgb) }, onClick = {
                                onCategory(c.id); open = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = state.limitText,
                    onValueChange = onLimit,
                    label = { Text(stringResource(R.string.field_limit)) },
                    suffix = { Text("zł") },
                    isError = state.limitError != null,
                    supportingText = state.limitError?.let { { Text(stringResource(it.messageRes())) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            Row {
                if (state.budgetId != 0L) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}
