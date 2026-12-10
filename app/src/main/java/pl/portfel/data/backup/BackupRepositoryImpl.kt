package pl.portfel.data.backup

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.portfel.data.local.BackupDao
import pl.portfel.data.local.BudgetEntity
import pl.portfel.data.local.CategoryDao
import pl.portfel.data.local.CategoryEntity
import pl.portfel.data.local.TransactionDao
import pl.portfel.data.local.TransactionEntity
import pl.portfel.data.local.BudgetDao
import pl.portfel.data.local.toDomain
import pl.portfel.data.repository.safeCall
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.repository.BackupRepository
import pl.portfel.domain.usecase.CsvFormatter
import java.io.InputStream
import java.io.OutputStream

/** Format pliku kopii zapasowej (JSON). Pole [version] umożliwia przyszłe migracje formatu. */
@Serializable
data class BackupFile(
    val version: Int = CURRENT_VERSION,
    val categories: List<BackupCategory>,
    val transactions: List<BackupTransaction>,
    val budgets: List<BackupBudget>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class BackupCategory(val id: Long, val name: String, val type: String, val color: Int)

@Serializable
data class BackupTransaction(
    val id: Long,
    val type: String,
    val amount: Long,
    val categoryId: Long,
    val date: Long,
    val note: String,
    val currency: String = "PLN",
    val originalAmount: Long,
    val exchangeRate: Double = 1.0,
)

@Serializable
data class BackupBudget(val id: Long, val categoryId: Long, val year: Int, val month: Int, val limitAmount: Long)

/** Serializacja i walidacja kopii zapasowej – logika niezależna od Androida (testowalna na JVM). */
object BackupCodec {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(file: BackupFile): String = json.encodeToString(BackupFile.serializer(), file)

    /** @throws IllegalArgumentException gdy plik jest niespójny. */
    fun decode(text: String): BackupFile {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        require(file.version <= BackupFile.CURRENT_VERSION) { "Nieobsługiwana wersja pliku" }
        val categoryIds = file.categories.map { it.id }.toSet()
        require(categoryIds.size == file.categories.size) { "Zduplikowane kategorie" }
        require(file.categories.all { it.name.isNotBlank() && it.type in TYPES }) { "Niepoprawna kategoria" }
        require(file.transactions.all { it.categoryId in categoryIds && it.amount > 0 && it.type in TYPES }) {
            "Niepoprawna transakcja"
        }
        require(file.budgets.all { it.categoryId in categoryIds && it.limitAmount > 0 && it.month in 1..12 }) {
            "Niepoprawny budżet"
        }
        return file
    }

    private val TYPES = TransactionType.entries.map { it.name }.toSet()
}

class BackupRepositoryImpl(
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val backupDao: BackupDao,
    private val io: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun exportCsv(output: OutputStream): Outcome<Int> = withContext(io) {
        safeCall {
            val items = transactionDao.getAllWithCategory().map { it.toDomain() }
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("﻿") // BOM – poprawne polskie znaki w Excelu
                writer.write(CsvFormatter.format(items))
            }
            items.size
        }.mapIo()
    }

    override suspend fun exportBackup(output: OutputStream): Outcome<Int> = withContext(io) {
        safeCall {
            val categories = categoryDao.getAll()
            val transactions = transactionDao.getAll()
            val budgets = budgetDao.getAll()
            val file = BackupFile(
                categories = categories.map { BackupCategory(it.id, it.name, it.type.name, it.color) },
                transactions = transactions.map {
                    BackupTransaction(it.id, it.type.name, it.amount, it.categoryId, it.date, it.note, it.currency, it.originalAmount, it.exchangeRate)
                },
                budgets = budgets.map { BackupBudget(it.id, it.categoryId, it.year, it.month, it.limitAmount) },
            )
            output.bufferedWriter(Charsets.UTF_8).use { it.write(BackupCodec.encode(file)) }
            transactions.size
        }.mapIo()
    }

    override suspend fun importBackup(input: InputStream): Outcome<Int> = withContext(io) {
        val text = try {
            input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: java.io.IOException) {
            return@withContext Outcome.Failure(AppError.FileIo)
        }
        val file = try {
            BackupCodec.decode(text)
        } catch (e: IllegalArgumentException) {
            // SerializationException dziedziczy po IllegalArgumentException
            return@withContext Outcome.Failure(AppError.InvalidFile)
        }
        safeCall {
            backupDao.replaceAll(
                categories = file.categories.map { CategoryEntity(it.id, it.name, TransactionType.valueOf(it.type), it.color) },
                transactions = file.transactions.map {
                    TransactionEntity(it.id, TransactionType.valueOf(it.type), it.amount, it.categoryId, it.date, it.note, it.currency, it.originalAmount, it.exchangeRate)
                },
                budgets = file.budgets.map { BudgetEntity(it.id, it.categoryId, it.year, it.month, it.limitAmount) },
            )
            file.transactions.size
        }
    }

    /** Przy operacjach plikowych IOException oznacza błąd pliku, a nie sieci. */
    private fun <T> Outcome<T>.mapIo(): Outcome<T> =
        if (this is Outcome.Failure && error == AppError.Network) Outcome.Failure(AppError.FileIo) else this
}
