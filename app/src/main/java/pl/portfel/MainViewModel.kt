package pl.portfel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.domain.model.AppSettings
import pl.portfel.domain.repository.SettingsRepository
import pl.portfel.ui.common.container
import pl.portfel.ui.lock.LockUiState

/**
 * Stan globalny aktywności: ustawienia motywu oraz blokada PIN.
 * Po [MAX_ATTEMPTS] błędnych próbach wprowadzanie PIN-u jest blokowane na [LOCKOUT_SECONDS] s.
 */
class MainViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    /** null do czasu wczytania ustawień – pozwala uniknąć mignięcia niewłaściwego motywu. */
    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val _lockState = MutableStateFlow(LockUiState())
    val lockState: StateFlow<LockUiState> = _lockState.asStateFlow()

    init {
        viewModelScope.launch {
            // Jeżeli PIN nie jest ustawiony, aplikacja startuje odblokowana.
            val initial = settingsRepository.settings.first()
            if (!initial.pinEnabled) _locked.value = false
        }
    }

    /** Wywoływane przy przejściu aplikacji w tło (bez zmian konfiguracji). */
    fun lockIfNeeded() {
        if (settings.value?.pinEnabled == true) _locked.value = true
    }

    fun submitPin(pin: String) {
        val current = _lockState.value
        if (current.lockedOutSeconds > 0 || current.checking) return
        _lockState.update { it.copy(checking = true) }
        viewModelScope.launch {
            val ok = settingsRepository.verifyPin(pin) // PBKDF2 liczony poza wątkiem głównym (DataStore/IO)
            if (ok) {
                _lockState.value = LockUiState()
                _locked.value = false
            } else {
                val attempts = current.failedAttempts + 1
                _lockState.value = LockUiState(error = true, failedAttempts = attempts)
                if (attempts % MAX_ATTEMPTS == 0) startLockout()
            }
        }
    }

    private fun startLockout() = viewModelScope.launch {
        for (s in LOCKOUT_SECONDS downTo 1) {
            _lockState.update { it.copy(lockedOutSeconds = s) }
            delay(1_000)
        }
        _lockState.update { it.copy(lockedOutSeconds = 0) }
    }

    companion object {
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_SECONDS = 30
        val Factory = viewModelFactory { initializer { MainViewModel(container.settingsRepository) } }
    }
}
