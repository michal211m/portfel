package pl.portfel.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.util.Money
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.IncomeExpenseBarChart
import pl.portfel.ui.common.MonthSelector
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.displayName
import pl.portfel.ui.dashboard.ExpenseChartCard
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsRoute(viewModel: ReportsViewModel = viewModel(factory = ReportsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    CollectMessages(viewModel.messages, snackbar)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportCsv { context.contentResolver.openOutputStream(uri) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_reports)) },
                actions = {
                    IconButton(onClick = { exportLauncher.launch("portfel-${LocalDate.now()}.csv") }) {
                        Icon(Icons.Filled.FileDownload, contentDescription = stringResource(R.string.action_export_csv))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        CenteredContent(Modifier.padding(padding)) {
            LazyColumn(
                Modifier.contentWidth().fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { MonthSelector(state.month, viewModel::setMonth) }
                item {
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.report_stats), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                            StatRow(stringResource(R.string.income), Money.format(state.current.incomeMinor))
                            StatRow(stringResource(R.string.expenses), Money.format(state.current.expenseMinor))
                            StatRow(stringResource(R.string.balance), Money.format(state.current.balanceMinor))
                            StatRow(stringResource(R.string.report_avg_daily), Money.format(state.averageDailyExpense))
                            state.expenseTotals.firstOrNull()?.let {
                                StatRow(stringResource(R.string.report_top_category), "${it.categoryName} (${Money.format(it.totalMinor)})")
                            }
                        }
                    }
                }
                item {
                    val description = stringResource(R.string.cd_chart_history) + ": " + state.history.joinToString {
                        "${it.month.displayName()} +${Money.format(it.incomeMinor)} −${Money.format(it.expenseMinor)}"
                    }
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.report_history), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                            IncomeExpenseBarChart(state.history, description)
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Legend(MaterialTheme.colorScheme.primary, stringResource(R.string.income))
                                Legend(MaterialTheme.colorScheme.error, stringResource(R.string.expenses))
                            }
                        }
                    }
                }
                if (state.expenseTotals.isNotEmpty()) {
                    item { ExpenseChartCard(state.expenseTotals, stringResource(R.string.report_expense_categories)) }
                }
                if (state.incomeTotals.isNotEmpty()) {
                    item { ExpenseChartCard(state.incomeTotals, stringResource(R.string.report_income_categories)) }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.size(12.dp)) { drawRect(color) }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
