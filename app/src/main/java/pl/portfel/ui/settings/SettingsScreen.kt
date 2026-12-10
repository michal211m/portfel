package pl.portfel.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.portfel.BuildConfig
import pl.portfel.R
import pl.portfel.domain.model.ThemeMode
import pl.portfel.domain.validation.FieldError
import pl.portfel.ui.common.CenteredContent
import pl.portfel.ui.common.CollectMessages
import pl.portfel.ui.common.ConfirmDialog
import pl.portfel.ui.common.contentWidth
import pl.portfel.ui.common.messageRes
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onOpenCategories: () -> Unit,
    onOpenRates: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    CollectMessages(viewModel.messages, snackbar)
    var pinDialog by rememberSaveable { mutableStateOf(false) }
    var confirmImport by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportBackup { context.contentResolver.openOutputStream(uri) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importBackup { context.contentResolver.openInputStream(uri) }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.title_settings)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        CenteredContent(Modifier.padding(padding)) {
            Column(Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState())) {
                SectionHeader(stringResource(R.string.settings_data))
                NavItem(Icons.Filled.Category, stringResource(R.string.title_categories), onOpenCategories)
                NavItem(Icons.Filled.CurrencyExchange, stringResource(R.string.title_rates), onOpenRates)
                NavItem(Icons.Filled.Backup, stringResource(R.string.settings_backup_export)) {
                    exportLauncher.launch("portfel-backup-${LocalDate.now()}.json")
                }
                NavItem(Icons.Filled.Restore, stringResource(R.string.settings_backup_import)) { confirmImport = true }
                HorizontalDivider()

                SectionHeader(stringResource(R.string.settings_appearance))
                Column(Modifier.selectableGroup()) {
                    listOf(
                        ThemeMode.SYSTEM to R.string.theme_system,
                        ThemeMode.LIGHT to R.string.theme_light,
                        ThemeMode.DARK to R.string.theme_dark,
                    ).forEach { (mode, label) ->
                        ListItem(
                            modifier = Modifier.selectable(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setTheme(mode) },
                                role = Role.RadioButton,
                            ),
                            headlineContent = { Text(stringResource(label)) },
                            leadingContent = { RadioButton(selected = settings.themeMode == mode, onClick = null) },
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchItem(stringResource(R.string.settings_dynamic_color), null, settings.dynamicColor, viewModel::setDynamicColor)
                }
                HorizontalDivider()

                SectionHeader(stringResource(R.string.settings_security))
                SwitchItem(
                    title = stringResource(R.string.settings_pin),
                    subtitle = stringResource(R.string.settings_pin_desc),
                    checked = settings.pinEnabled,
                    onChange = { enabled -> if (enabled) pinDialog = true else viewModel.clearPin() },
                )
                SwitchItem(
                    title = stringResource(R.string.settings_secure_screen),
                    subtitle = stringResource(R.string.settings_secure_screen_desc),
                    checked = settings.secureScreen,
                    onChange = viewModel::setSecureScreen,
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.app_name)) },
                    supportingContent = { Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME)) },
                )
            }
        }
    }
    if (pinDialog) {
        PinSetupDialog(onDismiss = { pinDialog = false }, onSubmit = { pin, confirm ->
            viewModel.setPin(pin, confirm).also { if (it == null) pinDialog = false }
        })
    }
    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(R.string.settings_backup_import),
            text = stringResource(R.string.dialog_import_text),
            confirmLabel = stringResource(R.string.action_choose_file),
            onConfirm = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onDismiss = { confirmImport = false },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun NavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.selectable(selected = false, onClick = onClick, role = Role.Button),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
    )
}

@Composable
private fun SwitchItem(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        modifier = Modifier.toggleable(value = checked, onValueChange = onChange, role = Role.Switch),
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = if (title == stringResource(R.string.settings_pin)) {
            { Icon(Icons.Filled.Lock, contentDescription = null) }
        } else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    )
}

@Composable
private fun PinSetupDialog(onDismiss: () -> Unit, onSubmit: (String, String) -> FieldError?) {
    var pin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<FieldError?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_pin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.dialog_pin_text))
                PinField(pin, { pin = it.filter(Char::isDigit).take(6); error = null }, stringResource(R.string.field_pin), error == FieldError.PIN_FORMAT)
                PinField(confirm, { confirm = it.filter(Char::isDigit).take(6); error = null }, stringResource(R.string.field_pin_confirm), error == FieldError.PIN_MISMATCH)
                error?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { error = onSubmit(pin, confirm) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PinField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}
