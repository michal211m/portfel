package pl.portfel.ui.rates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.repository.ExchangeRateRepository
import pl.portfel.ui.common.container

data class RatesUiState(
    val rates: List<ExchangeRate> = emptyList(),
    val query: String = "",
    val isRefreshing: Boolean = false,
    val error: AppError? = null,
) {
    val filtered: List<ExchangeRate>
        get() = if (query.isBlank()) rates else rates.filter {
            it.code.contains(query, ignoreCase = true) || it.currencyName.contains(query, ignoreCase = true)
        }
    val effectiveDate get() = rates.firstOrNull()?.effectiveDate
}

private data class RatesLocal(val query: String = "", val refreshing: Boolean = false, val error: AppError? = null)

class RatesViewModel(private val repository: ExchangeRateRepository) : ViewModel() {
    private val local = MutableStateFlow(RatesLocal())

    val uiState: StateFlow<RatesUiState> = combine(repository.observeRates(), local) { rates, l ->
        RatesUiState(rates, l.query, l.refreshing, l.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RatesUiState())

    init {
        refresh()
    }

    fun onQuery(q: String) = local.update { it.copy(query = q.take(30)) }

    fun refresh() {
        if (local.value.refreshing) return
        local.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            val result = repository.refresh()
            local.update { it.copy(refreshing = false, error = (result as? Outcome.Failure)?.error) }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { RatesViewModel(container.exchangeRateRepository) } }
    }
}
