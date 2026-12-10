package pl.portfel

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.portfel.domain.model.ThemeMode
import pl.portfel.ui.lock.LockScreen
import pl.portfel.ui.navigation.PortfelApp
import pl.portfel.ui.theme.PortfelTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val locked by viewModel.locked.collectAsStateWithLifecycle()
            val lockState by viewModel.lockState.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent

            // FLAG_SECURE blokuje zrzuty ekranu i ukrywa podgląd w ostatnich aplikacjach.
            DisposableEffect(s.secureScreen) {
                if (s.secureScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                onDispose { }
            }

            val dark = when (s.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            PortfelTheme(darkTheme = dark, dynamicColor = s.dynamicColor) {
                Surface(Modifier.fillMaxSize()) {
                    if (locked && s.pinEnabled) {
                        LockScreen(lockState, viewModel::submitPin)
                    } else {
                        PortfelApp()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Zmiana konfiguracji (np. obrót) nie powinna blokować aplikacji.
        if (!isChangingConfigurations) viewModel.lockIfNeeded()
    }
}
