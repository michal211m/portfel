package pl.portfel.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** Publiczne API Narodowego Banku Polskiego – https://api.nbp.pl */
interface NbpApi {
    /** Bieżąca tabela A kursów średnich walut obcych. */
    @GET("exchangerates/tables/A?format=json")
    suspend fun getTableA(): List<NbpTableDto>
}

@Serializable
data class NbpTableDto(
    val table: String,
    val no: String,
    val effectiveDate: String,
    val rates: List<NbpRateDto>,
)

@Serializable
data class NbpRateDto(
    val currency: String,
    val code: String,
    val mid: Double,
)
