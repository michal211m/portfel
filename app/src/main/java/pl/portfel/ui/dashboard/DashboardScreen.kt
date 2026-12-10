package pl.portfel.ui.dashboard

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.util.Money
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.ChartSlice
import pl.portfel.ui.common.ColorDot
import pl.portfel.ui.common.DonutChart
import pl.portfel.ui.common.EmptyState
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.displayName
import pl.portfel.ui.transactions.TransactionRow

@Composable
fun DashboardRoute(
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onShowAll: () -> Unit,
    onOpenRates: () -> Unit,
    onOpenBudgets: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(state, onAddTransaction, onOpenTransaction, onShowAll, onOpenRates, onOpenBudgets)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onShowAll: () -> Unit,
    onOpenRates: () -> Unit,
    onOpenBudgets: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenRates) {
                        Icon(Icons.Filled.CurrencyExchange, contentDescription = stringResource(R.string.title_rates))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddTransaction,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_transaction)) },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            CenteredContent(Modifier.padding(padding)) { CircularProgressIndicator(Modifier.padding(32.dp)) }
            return@Scaffold
        }
        CenteredContent(Modifier.padding(padding)) {
            LazyColumn(
                modifier = Modifier.contentWidth().fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { SummaryCard(state) }
                if (state.budgetAlerts.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            onClick = onOpenBudgets,
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    stringResource(R.string.dashboard_budget_alerts, state.budgetAlerts.joinToString { it.categoryName }),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
                if (state.expenseByCategory.isNotEmpty()) {
                    item { ExpenseChartCard(state.expenseByCategory) }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.dashboard_recent), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        TextButton(onClick = onShowAll) { Text(stringResource(R.string.action_show_all)) }
                    }
                }
                if (state.recent.isEmpty()) {
                    item { EmptyState(Icons.AutoMirrored.Filled.ReceiptLong, stringResource(R.string.empty_transactions_month)) }
                } else {
                    items(state.recent, key = { it.transaction.id }) { item ->
                        TransactionRow(item, onClick = { onOpenTransaction(item.transaction.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(state: DashboardUiState) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(state.summary.month.displayName(), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.balance), style = MaterialTheme.typography.bodyMedium)
            Text(
                Money.format(state.summary.balanceMinor),
                style = MaterialTheme.typography.headlineMedium,
                color = if (state.summary.balanceMinor >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.income), style = MaterialTheme.typography.labelMedium)
                    Text(Money.format(state.summary.incomeMinor), color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.expenses), style = MaterialTheme.typography.labelMedium)
                    Text(Money.format(state.summary.expenseMinor), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ExpenseChartCard(totals: List<CategoryTotal>, title: String = stringResource(R.string.dashboard_expense_structure)) {
    val sum = totals.sumOf { it.totalMinor }.coerceAtLeast(1)
    val description = stringResource(R.string.cd_chart_categories) + ": " +
        totals.joinToString { "${it.categoryName} ${it.totalMinor * 100 / sum}%" }
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(
                    slices = totals.map { ChartSlice(it.totalMinor, it.colorArgb) },
                    description = description,
                    modifier = Modifier.weight(0.45f),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    totals.take(6).forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(t.colorArgb)
                            Spacer(Modifier.width(8.dp))
                            Text(t.categoryName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text("${t.totalMinor * 100 / sum}%", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
