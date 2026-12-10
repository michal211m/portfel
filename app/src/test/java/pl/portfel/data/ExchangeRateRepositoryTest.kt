package pl.portfel.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.portfel.data.local.ExchangeRateDao
import pl.portfel.data.local.ExchangeRateEntity
import pl.portfel.data.remote.NbpApi
import pl.portfel.data.remote.NbpRateDto
import pl.portfel.data.remote.NbpTableDto
import pl.portfel.data.repository.ExchangeRateRepositoryImpl
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Outcome
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ExchangeRateRepositoryTest {

    private class FakeDao : ExchangeRateDao {
        val data = MutableStateFlow<List<ExchangeRateEntity>>(emptyList())
        override fun observeAll(): Flow<List<ExchangeRateEntity>> = data
        override suspend fun clear() { data.value = emptyList() }
        override suspend fun insertAll(rates: List<ExchangeRateEntity>) { data.value = data.value + rates }
    }

    private class FakeApi(val block: () -> List<NbpTableDto>) : NbpApi {
        override suspend fun getTableA(): List<NbpTableDto> = block()
    }

    private val table = NbpTableDto(
        "A", "239/A/NBP/2026", "2026-12-09",
        listOf(NbpRateDto("euro", "EUR", 4.2512), NbpRateDto("dolar amerykański", "USD", 4.0958), NbpRateDto("zły", "XX", 0.0)),
    )

    @Test
    fun `refresh stores valid rates locally`() = runTest {
        val dao = FakeDao()
        val repo = ExchangeRateRepositoryImpl(FakeApi { listOf(table) }, dao, StandardTestDispatcher(testScheduler))
        val result = repo.refresh()
        assertTrue(result is Outcome.Success)
        val rates = repo.observeRates().first()
        assertEquals(listOf("EUR", "USD"), rates.map { it.code })
        assertEquals("2026-12-09", rates.first().effectiveDate.toString())
    }

    @Test
    fun `network failure maps to Network error and keeps cache`() = runTest {
        val dao = FakeDao().apply { data.value = listOf(ExchangeRateEntity("EUR", "euro", 4.2, 0)) }
        val repo = ExchangeRateRepositoryImpl(FakeApi { throw IOException("offline") }, dao, StandardTestDispatcher(testScheduler))
        assertEquals(Outcome.Failure(AppError.Network), repo.refresh())
        assertEquals(1, repo.observeRates().first().size)
    }

    @Test
    fun `http error maps to Server error with code`() = runTest {
        val api = FakeApi { throw HttpException(Response.error<Any>(503, "".toResponseBody())) }
        val repo = ExchangeRateRepositoryImpl(api, FakeDao(), StandardTestDispatcher(testScheduler))
        assertEquals(Outcome.Failure(AppError.Server(503)), repo.refresh())
    }
}
