package pl.portfel.ui.rates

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.AppError
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.DATE_FORMAT
import pl.portfel.ui.common.EmptyState
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.messageRes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatesRoute(onBack: () -> Unit, viewModel: RatesViewModel = viewModel(factory = RatesViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_rates)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back)) }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.isRefreshing) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            CenteredContent {
                LazyColumn(Modifier.contentWidth().fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    state.error?.let { error ->
                        item { ErrorCard(error, onRetry = viewModel::refresh, hasCache = state.rates.isNotEmpty()) }
                    }
                    item {
                        Column(Modifier.padding(16.dp)) {
                            state.effectiveDate?.let {
                                Text(stringResource(R.string.rates_table_date, it.format(DATE_FORMAT)), style = MaterialTheme.typography.labelLarge)
                            }
                            Text(stringResource(R.string.rates_source), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = state.query,
                                onValueChange = viewModel::onQuery,
                                placeholder = { Text(stringResource(R.string.rates_search)) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                    }
                    if (state.rates.isEmpty() && !state.isRefreshing) {
                        item { EmptyState(Icons.Filled.CloudOff, stringResource(R.string.empty_rates)) }
                    }
                    items(state.filtered, key = { it.code }) { rate ->
                        ListItem(
                            headlineContent = { Text(rate.code, style = MaterialTheme.typography.titleMedium) },
                            supportingContent = { Text(rate.currencyName.replaceFirstChar { it.titlecase() }) },
                            trailingContent = {
                                Text(String.format(Locale.forLanguageTag("pl-PL"), "%.4f zł", rate.mid), style = MaterialTheme.typography.titleMedium)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(error: AppError, onRetry: () -> Unit, hasCache: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (error is AppError.Server) stringResource(R.string.error_server, error.code) else stringResource(error.messageRes()),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (hasCache) {
                    Text(stringResource(R.string.rates_offline_cache), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}
