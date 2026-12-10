package pl.portfel.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.R
import pl.portfel.domain.model.Category
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.model.TransactionType
import pl.portfel.domain.repository.CategoryRepository
import pl.portfel.domain.validation.CategoryValidator
import pl.portfel.domain.validation.FieldError
import pl.portfel.ui.common.UiMessage
import pl.portfel.ui.common.container
import pl.portfel.ui.common.toUiMessage

data class CategoryDialogState(
    val id: Long = 0,
    val name: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val color: Int = CATEGORY_COLORS.first(),
    val nameError: FieldError? = null,
)

data class CategoriesUiState(
    val selectedType: TransactionType = TransactionType.EXPENSE,
    val categories: List<Category> = emptyList(),
    val dialog: CategoryDialogState? = null,
) {
    val visible: List<Category> get() = categories.filter { it.type == selectedType }
}

/** Paleta kolorów kategorii o odpowiednim kontraście na jasnym i ciemnym tle. */
val CATEGORY_COLORS: List<Int> = listOf(
    0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF9575CD, 0xFF7986CB, 0xFF64B5F6,
    0xFF4DD0E1, 0xFF4DB6AC, 0xFF81C784, 0xFFAED581, 0xFFFFD54F, 0xFFFFB74D,
    0xFFA1887F, 0xFF90A4AE,
).map { it.toInt() }

class CategoriesViewModel(private val repository: CategoryRepository) : ViewModel() {
    private val selectedType = MutableStateFlow(TransactionType.EXPENSE)
    private val dialog = MutableStateFlow<CategoryDialogState?>(null)
    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<CategoriesUiState> = combine(selectedType, repository.observeCategories(), dialog) { t, list, d ->
        CategoriesUiState(t, list, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    fun selectType(type: TransactionType) { selectedType.value = type }
    fun openNew() { dialog.value = CategoryDialogState(type = selectedType.value) }
    fun openEdit(c: Category) { dialog.value = CategoryDialogState(c.id, c.name, c.type, c.colorArgb) }
    fun dismiss() { dialog.value = null }
    fun onName(name: String) = dialog.update { it?.copy(name = name.take(CategoryValidator.MAX_NAME_LENGTH + 5), nameError = null) }
    fun onColor(color: Int) = dialog.update { it?.copy(color = color) }

    fun save() {
        val d = dialog.value ?: return
        val error = CategoryValidator.validateName(d.name)
        if (error != null) {
            dialog.value = d.copy(nameError = error)
            return
        }
        viewModelScope.launch {
            when (val r = repository.save(Category(d.id, d.name.trim(), d.type, d.color))) {
                is Outcome.Success -> {
                    dialog.value = null
                    messageChannel.send(UiMessage(R.string.msg_category_saved))
                }
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    fun delete(category: Category) {
        viewModelScope.launch {
            when (val r = repository.delete(category.id)) {
                is Outcome.Success -> messageChannel.send(UiMessage(R.string.msg_category_deleted, listOf(category.name)))
                is Outcome.Failure -> messageChannel.send(r.error.toUiMessage())
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { CategoriesViewModel(container.categoryRepository) } }
    }
}
