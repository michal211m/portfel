package pl.portfel.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class, BudgetEntity::class, ExchangeRateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class PortfelDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun backupDao(): BackupDao

    companion object {
        private const val NAME = "portfel.db"

        fun build(context: Context): PortfelDatabase =
            Room.databaseBuilder(context, PortfelDatabase::class.java, NAME)
                .addCallback(SeedCallback)
                .build()
    }

    /** Wypełnia nową bazę domyślnymi kategoriami. */
    private object SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            DEFAULT_CATEGORIES.forEach { (name, type, color) ->
                db.execSQL(
                    "INSERT INTO categories(name, type, color) VALUES (?, ?, ?)",
                    arrayOf<Any>(name, type, color),
                )
            }
        }
    }
}

/** Domyślne kategorie: nazwa, typ, kolor ARGB. */
val DEFAULT_CATEGORIES: List<Triple<String, String, Int>> = listOf(
    Triple("Jedzenie", "EXPENSE", 0xFFE57373.toInt()),
    Triple("Transport", "EXPENSE", 0xFF64B5F6.toInt()),
    Triple("Mieszkanie", "EXPENSE", 0xFF9575CD.toInt()),
    Triple("Rozrywka", "EXPENSE", 0xFFFFB74D.toInt()),
    Triple("Zdrowie", "EXPENSE", 0xFF4DB6AC.toInt()),
    Triple("Zakupy", "EXPENSE", 0xFFF06292.toInt()),
    Triple("Inne wydatki", "EXPENSE", 0xFF90A4AE.toInt()),
    Triple("Wynagrodzenie", "INCOME", 0xFF81C784.toInt()),
    Triple("Premia", "INCOME", 0xFFAED581.toInt()),
    Triple("Inne przychody", "INCOME", 0xFFDCE775.toInt()),
)
