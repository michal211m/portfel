package pl.portfel.data.repository

import android.database.SQLException
import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import pl.portfel.domain.model.AppError
import pl.portfel.domain.model.Outcome
import retrofit2.HttpException
import java.io.IOException

/**
 * Wykonuje operację i zamienia wyjątki na błędy domenowe.
 * CancellationException jest propagowany dalej, aby nie łamać anulowania korutyn.
 */
internal suspend fun <T> safeCall(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: SQLiteConstraintException) {
    Outcome.Failure(AppError.Duplicate)
} catch (e: SQLException) {
    Outcome.Failure(AppError.Database)
} catch (e: HttpException) {
    Outcome.Failure(AppError.Server(e.code()))
} catch (e: SerializationException) {
    Outcome.Failure(AppError.InvalidFile)
} catch (e: IOException) {
    Outcome.Failure(AppError.Network)
} catch (e: Exception) {
    Outcome.Failure(AppError.Unknown(e.message))
}
