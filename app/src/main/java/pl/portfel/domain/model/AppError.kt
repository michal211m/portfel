package pl.portfel.domain.model

/**
 * Błędy domenowe – warstwa UI zamienia je na komunikaty dla użytkownika.
 * Dzięki temu ViewModele nie zależą od wyjątków konkretnych bibliotek.
 */
sealed interface AppError {
    /** Brak połączenia z siecią lub przekroczony czas oczekiwania. */
    data object Network : AppError
    /** Serwer zwrócił błąd HTTP. */
    data class Server(val code: Int) : AppError
    /** Błąd zapisu / odczytu lokalnej bazy danych. */
    data object Database : AppError
    /** Naruszenie unikalności (np. kategoria o tej nazwie już istnieje). */
    data object Duplicate : AppError
    /** Próba usunięcia kategorii, do której przypisane są transakcje. */
    data object CategoryInUse : AppError
    /** Nie znaleziono rekordu. */
    data object NotFound : AppError
    /** Niepoprawny plik kopii zapasowej / importu. */
    data object InvalidFile : AppError
    /** Błąd operacji na pliku. */
    data object FileIo : AppError
    data class Unknown(val message: String?) : AppError
}

/** Prosty typ wyniku operacji, które mogą się nie powieść. */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>
}

inline fun <T> Outcome<T>.onSuccess(block: (T) -> Unit): Outcome<T> {
    if (this is Outcome.Success) block(value)
    return this
}

inline fun <T> Outcome<T>.onFailure(block: (AppError) -> Unit): Outcome<T> {
    if (this is Outcome.Failure) block(error)
    return this
}
