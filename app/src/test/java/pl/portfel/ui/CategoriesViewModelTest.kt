package pl.portfel.ui

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import pl.portfel.R
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.validation.FieldError
import pl.portfel.testutil.FakeCategoryRepository
import pl.portfel.testutil.MainDispatcherRule
import pl.portfel.ui.categories.CategoriesViewModel

class CategoriesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeCategoryRepository()
    private val vm by lazy { CategoriesViewModel(repo) }

    @Test
    fun `blank name shows validation error`() = runTest {
        vm.uiState.test {
            awaitItem()
            vm.openNew()
            vm.onName("   ")
            vm.save()
            assertEquals(FieldError.REQUIRED, expectMostRecentItem().dialog?.nameError)
        }
    }

    @Test
    fun `new category is saved with selected type`() = runTest {
        vm.uiState.test {
            awaitItem()
            vm.selectType(TransactionType.INCOME)
            vm.openNew()
            vm.onName("Odsetki")
            vm.save()
            val state = expectMostRecentItem()
            assertNull(state.dialog)
            assertEquals(listOf("Wynagrodzenie", "Odsetki"), state.visible.map { it.name })
        }
    }

    @Test
    fun `duplicate name produces error message`() = runTest {
        vm.messages.test {
            vm.openNew()
            vm.onName("Jedzenie")
            vm.save()
            assertEquals(R.string.error_duplicate, awaitItem().text)
        }
        assertNotNull(vm.uiState.value)
    }

    @Test
    fun `deleting category in use is refused`() = runTest {
        repo.usedIds = setOf(1L)
        vm.messages.test {
            vm.delete(FakeCategoryRepository.FOOD)
            assertEquals(R.string.error_category_in_use, awaitItem().text)
        }
        assertEquals(2, repo.items.value.size)
    }
}
