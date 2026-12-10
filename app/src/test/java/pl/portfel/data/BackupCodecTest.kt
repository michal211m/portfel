package pl.portfel.data

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.portfel.data.backup.BackupBudget
import pl.portfel.data.backup.BackupCategory
import pl.portfel.data.backup.BackupCodec
import pl.portfel.data.backup.BackupFile
import pl.portfel.data.backup.BackupTransaction

class BackupCodecTest {
    private val file = BackupFile(
        categories = listOf(BackupCategory(1, "Jedzenie", "EXPENSE", -1)),
        transactions = listOf(BackupTransaction(1, "EXPENSE", 1000, 1, 20431, "obiad", originalAmount = 1000)),
        budgets = listOf(BackupBudget(1, 1, 2026, 12, 50000)),
    )

    @Test
    fun `encode and decode round trip`() {
        assertEquals(file, BackupCodec.decode(BackupCodec.encode(file)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects malformed json`() {
        BackupCodec.decode("{ not json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects transaction with unknown category`() {
        BackupCodec.decode(BackupCodec.encode(file.copy(transactions = listOf(file.transactions[0].copy(categoryId = 99)))))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects newer file version`() {
        BackupCodec.decode(BackupCodec.encode(file.copy(version = BackupFile.CURRENT_VERSION + 1)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects invalid budget month`() {
        BackupCodec.decode(BackupCodec.encode(file.copy(budgets = listOf(file.budgets[0].copy(month = 13)))))
    }
}
