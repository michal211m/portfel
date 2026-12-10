package pl.portfel.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.portfel.data.local.ExchangeRateDao
import pl.portfel.data.local.ExchangeRateEntity
import pl.portfel.data.local.toDomain
import pl.portfel.data.remote.NbpApi
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.ExchangeRate
import pl.portfel.domain.model.Outcome
import pl.portfel.domain.repository.ExchangeRateRepository
import java.time.LocalDate

/**
 * Strategia „offline-first”: UI zawsze obserwuje lokalną tabelę,
 * a [refresh] aktualizuje ją danymi z API NBP.
 */
class ExchangeRateRepositoryImpl(
    private val api: NbpApi,
    private val dao: ExchangeRateDao,
    private val io: CoroutineDispatcher,
) : ExchangeRateRepository {

    override fun observeRates(): Flow<List<ExchangeRate>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }.flowOn(io)

    override suspend fun refresh(): Outcome<Unit> = withContext(io) {
        when (val result = safeCall { api.getTableA() }) {
            is Outcome.Failure -> result
            is Outcome.Success -> {
                val table = result.value.firstOrNull() ?: return@withContext Outcome.Failure(AppError.Server(204))
                val date = runCatching { LocalDate.parse(table.effectiveDate) }.getOrElse { LocalDate.now() }
                val entities = table.rates
                    .filter { it.code.length == 3 && it.mid > 0.0 }
                    .map { ExchangeRateEntity(it.code.uppercase(), it.currency, it.mid, date.toEpochDay()) }
                safeCall { dao.replaceAll(entities) }
            }
        }
    }
}
