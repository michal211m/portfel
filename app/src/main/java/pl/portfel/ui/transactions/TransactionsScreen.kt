package pl.portfel.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import pl.portfel.domain.util.Money
import pl.portfel.ui.common.AmountText
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.ColorDot
import pl.portfel.ui.common.DATE_FORMAT
import pl.portfel.ui.common.EmptyState
import pl.portfel.ui.common.MonthSelector
import pl.portfel.ui.common.contentWidth

@Composable
fun TransactionsRoute(
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: TransactionsViewModel = viewModel(factory = TransactionsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel.messages, snackbar)
    TransactionsScreen(
        state = state,
        snackbarHostState = snackbar,
        onAdd = onAdd,
        onOpen = onOpen,
        onMonthChange = viewModel::setMonth,
        onTypeChange = viewModel::setType,
        onCategoryChange = viewModel::setCategory,
        onQueryChange = viewModel::setQuery,
        onDelete = viewModel::delete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    snackbarHostState: SnackbarHostState,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onMonthChange: (java.time.YearMonth) -> Unit,
    onTypeChange: (TransactionType?) -> Unit,
    onCategoryChange: (Long?) -> Unit,
    onQueryChange: (String) -> Unit,
    onDelete: (TransactionWithCategory) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.title_transactions)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_transaction))
            }
        },
    ) { padding ->
        CenteredContent(Modifier.padding(padding)) {
            Column(Modifier.contentWidth().fillMaxSize()) {
                val filter = state.filter
                filter.month?.let { MonthSelector(it, onMonthChange, Modifier.padding(horizontal = 8.dp)) }
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("search"),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filter.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                )
                FilterRow(state, onTypeChange, onCategoryChange)
                Text(
                    stringResource(R.string.list_totals, Money.format(state.totalIncome), Money.format(state.totalExpense)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                when {
                    state.isLoading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.padding(32.dp))
                    }
                    state.items.isEmpty() -> EmptyState(Icons.AutoMirrored.Filled.ReceiptLong, stringResource(R.string.empty_transactions_filter))
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag("transaction_list"),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 88.dp),
                    ) {
                        items(state.items, key = { it.transaction.id }) { item ->
                            SwipeToDeleteRow(item, onOpen = { onOpen(item.transaction.id) }, onDelete = { onDelete(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(
    state: TransactionsUiState,
    onTypeChange: (TransactionType?) -> Unit,
    onCategoryChange: (Long?) -> Unit,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val selectedCategory = state.categories.firstOrNull { it.id == state.filter.categoryId }
    val categories = state.categories.filter { state.filter.type == null || it.type == state.filter.type }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(selected = state.filter.type == null, onClick = { onTypeChange(null) }, label = { Text(stringResource(R.string.filter_all)) })
        }
        item {
            FilterChip(
                selected = state.filter.type == TransactionType.EXPENSE,
                onClick = { onTypeChange(TransactionType.EXPENSE) },
                label = { Text(stringResource(R.string.expenses)) },
            )
        }
        item {
            FilterChip(
                selected = state.filter.type == TransactionType.INCOME,
                onClick = { onTypeChange(TransactionType.INCOME) },
                label = { Text(stringResource(R.string.income)) },
            )
        }
        item {
            Box {
                FilterChip(
                    selected = selectedCategory != null,
                    onClick = { menuOpen = true },
                    label = { Text(selectedCategory?.name ?: stringResource(R.string.filter_category)) },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.filter_all_categories)) }, onClick = {
                        onCategoryChange(null); menuOpen = false
                    })
                    categories.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            leadingIcon = { ColorDot(c.colorArgb) },
                            onClick = { onCategoryChange(c.id); menuOpen = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeToDeleteRow(item: TransactionWithCategory, onOpen: () -> Unit, onDelete: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    val deleteLabel = stringResource(R.string.delete)
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        // Alternatywa dla gestu przesunięcia – akcja dostępna dla TalkBack.
        modifier = Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
        },
    ) {
        TransactionRow(item, onClick = onOpen)
    }
}

@Composable
fun TransactionRow(item: TransactionWithCategory, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = item.transaction
    ListItem(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        leadingContent = { ColorDot(item.categoryColor, size = 16) },
        headlineContent = { Text(item.categoryName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                listOfNotNull(t.date.format(DATE_FORMAT), t.note.takeIf { it.isNotBlank() }).joinToString(" • "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                AmountText(t.amountMinor, t.type)
                if (t.currency != "PLN") {
                    Text(Money.format(t.originalAmountMinor, t.currency), style = MaterialTheme.typography.labelSmall)
                }
            }
        },
    )
}
