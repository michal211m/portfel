package pl.portfel.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.portfel.R
import pl.portfel.domain.model.AppSettings
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.ThemeMode
import pl.portfel.domain.repository.BackupRepository
import pl.portfel.domain.repository.SettingsRepository
import pl.portfel.domain.validation.FieldError
import pl.portfel.domain.validation.PinValidator
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage
import java.io.InputStream
import java.io.OutputStream

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backup: BackupRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    fun setSecureScreen(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSecureScreen(enabled) }

    /** @return błąd walidacji lub null, gdy PIN został zapisany. */
    fun setPin(pin: String, confirmation: String): FieldError? {
        PinValidator.validate(pin, confirmation)?.let { return it }
        viewModelScope.launch {
            settingsRepository.setPin(pin)
            messageChannel.send(UiMessage(R.string.msg_pin_set))
        }
        return null
    }

    fun clearPin() = viewModelScope.launch {
        settingsRepository.clearPin()
        messageChannel.send(UiMessage(R.string.msg_pin_removed))
    }

    fun exportBackup(open: () -> OutputStream?) = viewModelScope.launch {
        val stream = runCatching { open() }.getOrNull() ?: return@launch messageChannel.send(UiMessage(R.string.error_file_io))
        when (val r = backup.exportBackup(stream)) {
            is Outcome.Success -> messageChannel.send(UiMessage(R.string.msg_backup_exported, listOf(r.value)))
            is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
        }
    }

    fun importBackup(open: () -> InputStream?) = viewModelScope.launch {
        val stream = runCatching { open() }.getOrNull() ?: return@launch messageChannel.send(UiMessage(R.string.error_file_io))
        when (val r = backup.importBackup(stream)) {
            is Outcome.Success -> messageChannel.send(UiMessage(R.string.msg_backup_imported, listOf(r.value)))
            is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { SettingsViewModel(container.settingsRepository, container.backupRepository) }
        }
    }
}
