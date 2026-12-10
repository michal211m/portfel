package pl.portfel.ui.categories

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.R
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.TransactionType
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.ColorDot
import pl.portfel.ui.common.ConfirmDialog
import pl.portfel.ui.common.EmptyState
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.messageRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesRoute(onBack: () -> Unit, viewModel: CategoriesViewModel = viewModel(factory = CategoriesViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel.messages, snackbar)
    var toDelete by remember { mutableStateOf<Category?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_categories)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openNew) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_category))
            }
        },
    ) { padding ->
        CenteredContent(Modifier.padding(padding)) {
            Column(Modifier.contentWidth().fillMaxSize()) {
                val types = listOf(TransactionType.EXPENSE to R.string.expenses, TransactionType.INCOME to R.string.income)
                PrimaryTabRow(selectedTabIndex = types.indexOfFirst { it.first == state.selectedType }) {
                    types.forEach { (type, label) ->
                        Tab(selected = state.selectedType == type, onClick = { viewModel.selectType(type) }, text = { Text(stringResource(label)) })
                    }
                }
                if (state.visible.isEmpty()) {
                    EmptyState(Icons.Filled.Category, stringResource(R.string.empty_categories))
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(state.visible, key = { it.id }) { c ->
                        ListItem(
                            modifier = Modifier.clickable { viewModel.openEdit(c) },
                            leadingContent = { ColorDot(c.colorArgb, size = 20) },
                            headlineContent = { Text(c.name) },
                            trailingContent = {
                                IconButton(onClick = { toDelete = c }) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete_named, c.name))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
    state.dialog?.let { d ->
        CategoryDialog(d, viewModel::onName, viewModel::onColor, viewModel::save, viewModel::dismiss)
    }
    toDelete?.let { c ->
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_category_title),
            text = stringResource(R.string.dialog_delete_category_text, c.name),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { viewModel.delete(c) },
            onDismiss = { toDelete = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    state: CategoryDialogState,
    onName: (String) -> Unit,
    onColor: (Int) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (state.id == 0L) R.string.action_add_category else R.string.title_edit_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onName,
                    label = { Text(stringResource(R.string.field_name)) },
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { { Text(stringResource(it.messageRes())) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.field_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CATEGORY_COLORS.forEachIndexed { index, color ->
                        val selected = color == state.color
                        val label = stringResource(R.string.cd_color_n, index + 1)
                        ColorDot(
                            color,
                            size = 36,
                            modifier = Modifier
                                .semantics {
                                    this.selected = selected
                                    role = Role.RadioButton
                                    contentDescription = label
                                }
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
                                )
                                .clickable { onColor(color) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

