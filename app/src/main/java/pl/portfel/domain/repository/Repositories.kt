package pl.portfel.domain.repository

import kotlinx.coroutines.flow.Flow
import pl.portfel.domain.model.AppSettings
import pl.portfel.domain.model.Budget
import pl.portfel.domain.model.BudgetProgress
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.CategoryTotal
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.ThemeMode
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionFilter
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.model.TransactionWithCategory
import java.time.LocalDate
import java.time.YearMonth

/*
 * Interfejsy repozytoriów (warstwa domeny). Implementacje znajdują się w warstwie danych,
 * dzięki czemu ViewModele można testować z użyciem prostych atrap (fake).
 */

interface TransactionRepository {
    fun observeTransactions(filter: TransactionFilter): Flow<List<TransactionWithCategory>>
    fun observeInRange(from: LocalDate, to: LocalDate): Flow<List<TransactionWithCategory>>
    fun observeCategoryTotals(month: YearMonth, type: TransactionType): Flow<List<CategoryTotal>>
    suspend fun getById(id: Long): Transaction?
    suspend fun getAll(): List<TransactionWithCategory>
    suspend fun save(transaction: Transaction): Outcome<Long>
    suspend fun delete(id: Long): Outcome<Unit>
}

interface CategoryRepository {
    fun observeCategories(): Flow<List<Category>>
    fun observeCategories(type: TransactionType): Flow<List<Category>>
    suspend fun save(category: Category): Outcome<Long>
    suspend fun delete(id: Long): Outcome<Unit>
}

interface BudgetRepository {
    fun observeProgress(month: YearMonth): Flow<List<BudgetProgress>>
    suspend fun save(budget: Budget): Outcome<Long>
    suspend fun delete(id: Long): Outcome<Unit>
}

interface ExchangeRateRepository {
    /** Kursy z lokalnej pamięci podręcznej (działa offline). */
    fun observeRates(): Flow<List<ExchangeRate>>
    /** Pobiera aktualną tabelę A z API NBP i zapisuje ją lokalnie. */
    suspend fun refresh(): Outcome<Unit>
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setSecureScreen(enabled: Boolean)
    suspend fun setPin(pin: String)
    suspend fun clearPin()
    suspend fun verifyPin(pin: String): Boolean
}

/** Eksport i kopie zapasowe – operacje na strumieniach dostarczanych przez UI (SAF). */
interface BackupRepository {
    suspend fun exportCsv(output: java.io.OutputStream): Outcome<Int>
    suspend fun exportBackup(output: java.io.OutputStream): Outcome<Int>
    suspend fun importBackup(input: java.io.InputStream): Outcome<Int>
}
