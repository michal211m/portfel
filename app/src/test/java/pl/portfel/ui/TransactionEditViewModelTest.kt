package pl.portfel.ui

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Transaction
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.validation.FieldError
import pl.portfel.testutil.FakeCategoryRepository
import pl.portfel.testutil.FakeExchangeRateRepository
import pl.portfel.testutil.FakeTransactionRepository
import pl.portfel.testutil.MainDispatcherRule
import pl.portfel.ui.edit.TransactionEditViewModel
import java.time.LocalDate

class TransactionEditViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val categories = FakeCategoryRepository()
    private val transactions = FakeTransactionRepository(categories)
    private val rates = FakeExchangeRateRepository()

    private fun vm(id: Long = 0, type: TransactionType? = null) =
        TransactionEditViewModel(id, type, transactions, categories, rates)

    @Test
    fun `categories are filtered by selected type`() {
        val vm = vm()
        assertEquals(listOf("Jedzenie"), vm.uiState.value.categories.map { it.name })
        vm.onTypeChange(TransactionType.INCOME)
        assertEquals(listOf("Wynagrodzenie"), vm.uiState.value.categories.map { it.name })
    }

    @Test
    fun `saving invalid form shows errors and does not persist`() {
        val vm = vm()
        vm.save()
        val s = vm.uiState.value
        assertEquals(FieldError.REQUIRED, s.validation.amountError)
        assertEquals(FieldError.REQUIRED, s.validation.categoryError)
        assertFalse(s.isFinished)
        assertTrue(transactions.items.value.isEmpty())
    }

    @Test
    fun `errors update live after first save attempt`() {
        val vm = vm()
        vm.save()
        vm.onAmountChange("10")
        assertNull(vm.uiState.value.validation.amountError)
    }

    @Test
    fun `valid PLN transaction is saved`() {
        val vm = vm()
        vm.onAmountChange("12,50")
        vm.onCategoryChange(FakeCategoryRepository.FOOD.id)
        vm.onNoteChange("  Pizza  ")
        vm.save()
        assertTrue(vm.uiState.value.isFinished)
        val saved = transactions.items.value.single()
        assertEquals(1250L, saved.amountMinor)
        assertEquals("Pizza", saved.note)
        assertEquals(TransactionType.EXPENSE, saved.type)
    }

    @Test
    fun `foreign currency is converted using NBP rate`() {
        val vm = vm()
        vm.onAmountChange("100")
        vm.onCurrencyChange("EUR")
        vm.onCategoryChange(FakeCategoryRepository.FOOD.id)
        assertEquals(42500L, vm.uiState.value.convertedPreview)
        vm.save()
        val saved = transactions.items.value.single()
        assertEquals(42500L, saved.amountMinor)
        assertEquals(10000L, saved.originalAmountMinor)
        assertEquals("EUR", saved.currency)
        assertEquals(4.25, saved.exchangeRate, 0.0)
    }

    @Test
    fun `editing loads existing transaction and keeps its rate`() = runTest {
        transactions.save(Transaction(0, TransactionType.EXPENSE, 41000, 1, LocalDate.of(2026, 12, 1), "Hotel", "EUR", 10000, 4.10))
        rates.rates.value = listOf(FakeExchangeRateRepository.EUR) // aktualny kurs 4.25
        val vm = vm(id = 1)
        val s = vm.uiState.value
        assertTrue(s.isEdit)
        assertEquals("100,00", s.amountText)
        assertEquals(4.10, s.rate!!, 0.0)
        vm.save()
        assertEquals(41000L, transactions.items.value.single().amountMinor)
    }

    @Test
    fun `missing transaction finishes screen`() {
        val vm = vm(id = 42)
        assertTrue(vm.uiState.value.isFinished)
    }

    @Test
    fun `repository failure keeps form open`() {
        transactions.failNextSave = AppError.Database
        val vm = vm()
        vm.onAmountChange("5")
        vm.onCategoryChange(1)
        vm.save()
        assertFalse(vm.uiState.value.isFinished)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun `delete removes transaction`() = runTest {
        transactions.save(Transaction(0, TransactionType.EXPENSE, 100, 1, LocalDate.now(), ""))
        val vm = vm(id = 1)
        vm.delete()
        assertTrue(transactions.items.value.isEmpty())
        assertTrue(vm.uiState.value.isFinished)
    }
}
