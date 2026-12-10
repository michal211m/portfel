package pl.portfel.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import pl.portfel.BuildConfig
import pl.portfel.data.backup.BackupRepositoryImpl
import pl.portfel.data.local.PortfelDatabase
import pl.portfel.data.preferences.SettingsRepositoryImpl
import pl.portfel.data.remote.NetworkModule
import pl.portfel.data.repository.BudgetRepositoryImpl
import pl.portfel.data.repository.CategoryRepositoryImpl
import pl.portfel.data.repository.ExchangeRateRepositoryImpl
import pl.portfel.data.repository.TransactionRepositoryImpl
import pl.portfel.domain.repository.BackupRepository
import pl.portfel.domain.repository.BudgetRepository
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.repository.ExchangeRateRepository
import pl.portfel.domain.repository.SettingsRepository
import pl.portfel.domain.repository.TransactionRepository

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Ręczne wstrzykiwanie zależności (manual DI). Jeden kontener na proces, tworzony w [pl.portfel.PortfelApp].
 * Zależności tworzone są leniwie – baza i klient HTTP powstają dopiero przy pierwszym użyciu.
 */
interface AppContainer {
    val transactionRepository: TransactionRepository
    val categoryRepository: CategoryRepository
    val budgetRepository: BudgetRepository
    val exchangeRateRepository: ExchangeRateRepository
    val settingsRepository: SettingsRepository
    val backupRepository: BackupRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext
    private val io = Dispatchers.IO
    private val database by lazy { PortfelDatabase.build(appContext) }
    private val nbpApi by lazy { NetworkModule.createNbpApi(BuildConfig.NBP_BASE_URL, BuildConfig.DEBUG) }

    override val transactionRepository: TransactionRepository by lazy {
        TransactionRepositoryImpl(database.transactionDao(), io)
    }
    override val categoryRepository: CategoryRepository by lazy {
        CategoryRepositoryImpl(database.categoryDao(), io)
    }
    override val budgetRepository: BudgetRepository by lazy {
        BudgetRepositoryImpl(database.budgetDao(), io)
    }
    override val exchangeRateRepository: ExchangeRateRepository by lazy {
        ExchangeRateRepositoryImpl(nbpApi, database.exchangeRateDao(), io)
    }
    override val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(appContext.settingsDataStore)
    }
    override val backupRepository: BackupRepository by lazy {
        BackupRepositoryImpl(database.categoryDao(), database.transactionDao(), database.budgetDao(), database.backupDao(), io)
    }
}
