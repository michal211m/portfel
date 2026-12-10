package pl.portfel.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import pl.portfel.domain.model.AppSettings
import pl.portfel.domain.model.ThemeMode
import pl.portfel.domain.repository.SettingsRepository
import pl.portfel.domain.usecase.PinHasher
import java.io.IOException

/** Ustawienia aplikacji w Jetpack DataStore (Preferences). PIN zapisywany jest jako skrót PBKDF2. */
class SettingsRepositoryImpl(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val SECURE = booleanPreferencesKey("secure_screen")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
    }

    private val prefs: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    override val settings: Flow<AppSettings> = prefs.map { p ->
        AppSettings(
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[Keys.DYNAMIC] ?: true,
            pinEnabled = p[Keys.PIN_HASH] != null,
            secureScreen = p[Keys.SECURE] ?: false,
        )
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC] = enabled }
    }

    override suspend fun setSecureScreen(enabled: Boolean) {
        dataStore.edit { it[Keys.SECURE] = enabled }
    }

    override suspend fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash(pin, salt)
        dataStore.edit {
            it[Keys.PIN_SALT] = salt
            it[Keys.PIN_HASH] = hash
        }
    }

    override suspend fun clearPin() {
        dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val p = prefs.first()
        val hash = p[Keys.PIN_HASH] ?: return true
        val salt = p[Keys.PIN_SALT] ?: return false
        return PinHasher.verify(pin, salt, hash)
    }
}
