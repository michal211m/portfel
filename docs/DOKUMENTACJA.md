# Portfel – dokumentacja projektu

**Przedmiot:** Zaawansowane programowanie na platformę Android
**Temat:** Projekt 2 – Aplikacja do zarządzania finansami osobistymi
**Wersja aplikacji:** 1.0.0
**Repozytorium Git:** `<uzupełnij link do repozytorium, np. https://github.com/…/portfel>`
**Plik APK:** [`dist/Portfel-1.0.0.apk`](../dist/Portfel-1.0.0.apk)

---

## 1. Cel i zakres aplikacji

Celem aplikacji jest umożliwienie użytkownikowi pełnej kontroli nad finansami osobistymi:
ewidencji przychodów i wydatków, planowania budżetu, analizy struktury wydatków
oraz bezpiecznego przechowywania i przenoszenia danych.

Zakres:

- ewidencja transakcji (CRUD) z kategoriami, datą, opisem i walutą,
- obsługa walut obcych – automatyczne przeliczanie na PLN według kursów średnich **NBP** (REST API),
- kategorie definiowane przez użytkownika (CRUD) z kolorami,
- miesięczne budżety (limity) dla kategorii z ostrzeżeniami o przekroczeniu,
- raporty: podsumowanie miesiąca, wykres 6 miesięcy, struktura wydatków i przychodów,
- filtrowanie i wyszukiwanie transakcji,
- eksport do CSV oraz kopia zapasowa / przywracanie (JSON) przez systemowy wybór plików,
- zabezpieczenie aplikacji PIN-em, ochrona ekranu, motyw jasny / ciemny / dynamiczny.

Aplikacja działa w pełni **offline** – dostęp do sieci jest potrzebny wyłącznie do odświeżenia kursów walut
(ostatnio pobrana tabela jest przechowywana lokalnie).

---

## 2. Specyfikacja wymagań

### 2.1 Wymagania funkcjonalne

| ID | Wymaganie | Realizacja |
|---|---|---|
| F1 | Rejestrowanie przychodów i wydatków (dodawanie, podgląd, edycja, usuwanie) | Ekran *Nowa / Edycja transakcji*, lista *Transakcje* (usuwanie gestem z możliwością **cofnięcia**) |
| F2 | Kategorie transakcji | Ekran *Kategorie* – CRUD, kolory, podział na przychody / wydatki, blokada usunięcia kategorii z transakcjami |
| F3 | Budżety miesięczne | Ekran *Budżety* – limit na kategorię i miesiąc, pasek postępu, ostrzeżenie od 80%, alert na pulpicie |
| F4 | Wykresy i raporty finansowe | *Pulpit* (wykres pierścieniowy) i *Raporty* (wykres słupkowy 6 mies., struktura kategorii, średni wydatek dzienny) |
| F5 | Filtrowanie i wyszukiwanie transakcji | Miesiąc, typ, kategoria, wyszukiwanie pełnotekstowe w opisie i nazwie kategorii |
| F6 | Eksport danych do CSV | *Raporty → ikona eksportu* – plik CSV (UTF‑8 z BOM, separator „;”, zgodny z Excelem) |
| F7 | Synchronizacja i kopie zapasowe | *Ustawienia → Utwórz / Przywróć kopię zapasową* (JSON, walidacja pliku, atomowe przywrócenie w transakcji) |
| F8 | Transakcje w walutach obcych | Integracja z API NBP (tabela A), podgląd przeliczenia w formularzu |
| F9 | Walidacja formularzy | Kwota (format, >0, limit), kategoria, data, długość opisu, kurs waluty, nazwa kategorii, limit budżetu, PIN |
| F10 | Ustawienia | Motyw, kolory dynamiczne, PIN, ochrona ekranu (DataStore) |
| F11 | Bezpieczeństwo dostępu | Blokada PIN przy starcie i po powrocie z tła, czasowa blokada po 5 błędnych próbach |

### 2.2 Wymagania niefunkcjonalne

| Wymaganie | Realizacja |
|---|---|
| Responsywność, różne rozmiary ekranu | `NavigationSuiteScaffold` – dolny pasek na telefonie, *Navigation Rail* na tablecie / w poziomie; treść ograniczona do 720 dp i wyśrodkowana |
| Material Design 3 | Wyłącznie komponenty M3; własna paleta kolorów + Material You (Android 12+) |
| Czytelny, modularny kod | Podział na warstwy i pakiety funkcjonalne, interfejsy repozytoriów, brak zależności domeny od Androida |
| Brak operacji na wątku głównym | Room i sieć na `Dispatchers.IO` (`flowOn`, `withContext`), PBKDF2 liczone w korutynie |
| Odporność na zmianę konfiguracji | Stan w `ViewModel` + `StateFlow`; filtry listy w `SavedStateHandle`; `rememberSaveable` dla stanu dialogów |
| Ochrona danych | Brak automatycznej kopii w chmurze, tylko HTTPS, skrót PIN-u (PBKDF2 + sól), FLAG_SECURE, ochrona przed CSV injection |
| Dostępność | Opisy (`contentDescription`) ikon i wykresów (tekstowe podsumowanie), nagłówki semantyczne, akcja usunięcia dostępna z TalkBack, kontrast zgodny z M3 |
| Rozszerzalność | Nowe źródła danych przez interfejsy repozytoriów, wersjonowany schemat Room i format kopii zapasowej |

---

## 3. Architektura

Aplikacja wykorzystuje wzorzec **MVVM** w połączeniu z zasadami **Clean Architecture**.
Zależności skierowane są do warstwy domeny – `domain` nie zna Androida, Room ani Retrofitu.

```mermaid
flowchart TB
    subgraph UI["Warstwa prezentacji (ui)"]
        direction LR
        S["Ekrany Compose<br/>(Route + bezstanowy Screen)"] -- "zdarzenia" --> VM["ViewModel<br/>(StateFlow&lt;UiState&gt;, Channel&lt;UiMessage&gt;)"]
        VM -- "stan (collectAsStateWithLifecycle)" --> S
    end
    subgraph DOMAIN["Warstwa domeny (domain) – czysty Kotlin"]
        direction LR
        M["Modele<br/>Transaction, Category, Budget…"]
        R["Interfejsy repozytoriów"]
        V["Walidatory i obliczenia<br/>TransactionValidator, FinanceCalculator,<br/>CsvFormatter, PinHasher, Money"]
    end
    subgraph DATA["Warstwa danych (data)"]
        direction LR
        RI["Implementacje repozytoriów<br/>+ mapowanie błędów (safeCall)"]
        DB[("Room / SQLite<br/>DAO + Flow")]
        API["Retrofit<br/>API NBP"]
        DS[("DataStore<br/>ustawienia")]
        BK["Kopie zapasowe / CSV<br/>(SAF)"]
    end
    DI["AppContainer<br/>(ręczne DI)"]

    VM --> R
    VM --> V
    RI -. "implementuje" .-> R
    RI --> DB
    RI --> API
    RI --> DS
    RI --> BK
    DI -. "tworzy" .-> RI
    DI -. "fabryki ViewModeli" .-> VM
```

### 3.1 Przepływ danych

1. Ekran (`*Route`) pobiera ViewModel przez fabrykę korzystającą z `AppContainer`.
2. ViewModel łączy (`combine`, `flatMapLatest`) strumienie `Flow` z repozytoriów w jeden `StateFlow<UiState>`
   (`SharingStarted.WhileSubscribed(5000)` – zapytania zatrzymują się, gdy ekran nie jest widoczny).
3. Room emituje nowe dane po każdej zmianie tabel – UI odświeża się automatycznie (*single source of truth*).
4. Operacje zapisu zwracają `Outcome<T>` (`Success` / `Failure(AppError)`); wyjątki SQLite, HTTP, IO
   i serializacji są mapowane na błędy domenowe w `safeCall`, a następnie na komunikaty w `Snackbar`.
5. Kursy walut: strategia *offline‑first* – UI obserwuje tabelę `exchange_rates`, a `refresh()` aktualizuje ją z API.

### 3.2 Najważniejsze decyzje projektowe

| Decyzja | Uzasadnienie |
|---|---|
| Kwoty jako `Long` w groszach | Brak błędów zaokrągleń typowych dla `Double`; przeliczenia walut przez `BigDecimal` z zaokrągleniem bankierskim |
| Ręczne DI zamiast Hilt | Mniej „magii” i generowanego kodu, łatwiejsze wyjaśnienie zależności; zależności tworzone leniwie |
| Bezstanowe ekrany (`Screen`) oddzielone od `Route` | Ekrany testowane w Compose bez ViewModelu i bazy danych |
| Typowane trasy nawigacji (`@Serializable`) | Bezpieczne przekazywanie argumentów (np. `TransactionEditDestination(id)`) |
| Wykresy rysowane na `Canvas` | Brak zależności od zewnętrznych bibliotek, pełna kontrola nad dostępnością |
| `ForeignKey.RESTRICT` dla transakcji | Spójność danych – nie można usunąć kategorii używanej przez transakcje |

---

## 4. Diagram przypadków użycia

```mermaid
flowchart LR
    U(("👤 Użytkownik"))
    NBP[["🏦 API NBP<br/>(system zewnętrzny)"]]

    subgraph Portfel
        UC1([Dodaj / edytuj / usuń transakcję])
        UC2([Przeglądaj i filtruj transakcje])
        UC3([Wyszukaj transakcję])
        UC4([Zarządzaj kategoriami])
        UC5([Ustal budżet miesięczny])
        UC6([Przeglądaj pulpit i raporty])
        UC7([Eksportuj dane do CSV])
        UC8([Utwórz / przywróć kopię zapasową])
        UC9([Przeglądaj kursy walut])
        UC10([Przelicz kwotę w walucie obcej])
        UC11([Ustaw / wyłącz PIN])
        UC12([Odblokuj aplikację PIN-em])
        UC13([Zmień motyw i ochronę ekranu])
    end

    U --- UC1 & UC2 & UC3 & UC4 & UC5 & UC6 & UC7 & UC8 & UC9 & UC11 & UC12 & UC13
    UC1 -. "«extend»" .-> UC10
    UC2 -. "«include»" .-> UC3
    UC9 --- NBP
    UC10 --- NBP
```

---

## 5. Diagram bazy danych

Baza Room `portfel.db` (wersja schematu 1, schemat wyeksportowany do `app/schemas/`).
Kursy walut to pamięć podręczna danych z API – bez relacji z pozostałymi tabelami.

```mermaid
erDiagram
    categories ||--o{ transactions : "kategoryzuje (ON DELETE RESTRICT)"
    categories ||--o{ budgets : "ma limit (ON DELETE CASCADE)"

    categories {
        INTEGER id PK
        TEXT name "UNIQUE(name, type)"
        TEXT type "INCOME | EXPENSE"
        INTEGER color "ARGB"
    }
    transactions {
        INTEGER id PK
        TEXT type "INCOME | EXPENSE"
        INTEGER amount "grosze, PLN"
        INTEGER categoryId FK "indeks"
        INTEGER date "epochDay, indeks"
        TEXT note
        TEXT currency "ISO 4217"
        INTEGER originalAmount "w walucie oryginalnej"
        REAL exchangeRate "kurs NBP"
    }
    budgets {
        INTEGER id PK
        INTEGER categoryId FK
        INTEGER year "UNIQUE(categoryId, year, month)"
        INTEGER month
        INTEGER limitAmount "grosze"
    }
    exchange_rates {
        TEXT code PK
        TEXT currencyName
        REAL mid
        INTEGER effectiveDate "epochDay"
    }
```

Przy pierwszym uruchomieniu baza jest wypełniana 10 domyślnymi kategoriami (`RoomDatabase.Callback`).

---

## 6. Zrzuty ekranu

| Pulpit | Transakcje | Formularz – walidacja |
|---|---|---|
| ![](screenshots/01_pulpit.png) | ![](screenshots/02_transakcje.png) | ![](screenshots/03a_formularz_walidacja.png) |

| Formularz – waluta obca (EUR → PLN) | Budżety | Raporty |
|---|---|---|
| ![](screenshots/03b_formularz_eur.png) | ![](screenshots/04_budzety.png) | ![](screenshots/05_raporty.png) |

| Raporty – kategorie | Kursy walut NBP | Ustawienia |
|---|---|---|
| ![](screenshots/05b_raporty_kategorie.png) | ![](screenshots/06_kursy_nbp.png) | ![](screenshots/08_ustawienia.png) |

| Blokada PIN (błędny PIN) |
|---|
| <img src="screenshots/07_blokada_pin.png" width="300"> |

---

## 7. Wykorzystane biblioteki i technologie

| Biblioteka / technologia | Wersja | Zastosowanie |
|---|---|---|
| Kotlin | 2.4.21 | Język programowania |
| Android Gradle Plugin | 9.1.0 | Budowanie (wbudowana obsługa Kotlina), R8 dla wersji release |
| Jetpack Compose (BOM) | 2026.03.01 | Deklaratywny interfejs użytkownika |
| Material 3 + Adaptive Navigation Suite | z BOM | Komponenty MD3, nawigacja adaptacyjna |
| Navigation Compose | 2.9.8 | Nawigacja z typowanymi trasami |
| Lifecycle ViewModel / Runtime Compose | 2.10.0 | ViewModel, `collectAsStateWithLifecycle`, `SavedStateHandle` |
| Room (+ KSP 2.3.15) | 2.8.5 | Baza danych SQLite, zapytania reaktywne (`Flow`), eksport schematu |
| DataStore Preferences | 1.3.0 | Ustawienia użytkownika |
| Retrofit | 3.0.0 | Klient REST API NBP |
| OkHttp (+ logging-interceptor) | 4.12.0 | HTTP, limity czasu, logowanie w wersji debug |
| kotlinx.serialization | 1.13.0 | JSON (API, kopie zapasowe), trasy nawigacji |
| Kotlin Coroutines / Flow | 1.11.0 | Programowanie asynchroniczne |
| JUnit 4, kotlinx-coroutines-test, Turbine | 4.13.2 / 1.11.0 / 1.2.1 | Testy jednostkowe, testowanie `Flow` |
| AndroidX Test, Espresso, Compose UI Test, Room Testing | 1.3.0 / 3.7.0 / z BOM / 2.8.5 | Testy instrumentalne |

Zewnętrzne API: **NBP Web API** – `GET https://api.nbp.pl/api/exchangerates/tables/A?format=json` (publiczne, bez klucza).

Funkcje urządzenia: **Storage Access Framework** (`CreateDocument`, `OpenDocument`) – zapis CSV / kopii zapasowej
i odczyt kopii z dowolnej lokalizacji (pamięć urządzenia, Dysk Google itp.) bez uprawnień do pamięci.

---

## 8. Obsługa błędów i bezpieczeństwo

**Obsługa błędów**

- walidacja każdego formularza z komunikatem przy polu (`supportingText`, `isError`); po pierwszej próbie zapisu
  błędy aktualizują się na bieżąco,
- błędy sieci (brak połączenia, przekroczony czas, kod HTTP), bazy danych (naruszenie unikalności, klucza obcego),
  plików (uszkodzony / niepoprawny plik kopii) → czytelne komunikaty w `Snackbar` lub karcie błędu z przyciskiem *Ponów*,
- przy braku sieci wyświetlane są ostatnio pobrane kursy z informacją o trybie offline,
- `CancellationException` nie jest przechwytywany – poprawne anulowanie korutyn.

**Bezpieczeństwo**

| Mechanizm | Opis |
|---|---|
| PIN | Przechowywany wyłącznie jako skrót **PBKDF2WithHmacSHA256** (120 000 iteracji, 16‑bajtowa losowa sól); porównanie w stałym czasie |
| Ochrona przed zgadywaniem | Po 5 błędnych próbach blokada wprowadzania na 30 s |
| Blokada po powrocie z tła | Aplikacja blokuje się w `onStop` (z pominięciem zmian konfiguracji) |
| FLAG_SECURE | Opcjonalne blokowanie zrzutów ekranu i podglądu w ostatnich aplikacjach |
| Brak kopii w chmurze | `allowBackup="false"`, `dataExtractionRules` wykluczają bazę i ustawienia |
| Tylko HTTPS | `network_security_config.xml` blokuje ruch nieszyfrowany |
| Walidacja importu | Kopia zapasowa sprawdzana (wersja, spójność kluczy, poprawność kwot) przed zastąpieniem danych; przywracanie w jednej transakcji SQL |
| CSV injection | Pola zaczynające się od `=`, `+`, `-`, `@` są neutralizowane w eksporcie |
| Zapytania SQL | Wyłącznie parametryzowane zapytania Room; znaki `%` i `_` w wyszukiwaniu są escapowane |
| R8 | Minifikacja i zaciemnianie kodu w wersji release |

---

## 9. Testy

### 9.1 Testy jednostkowe (JVM) – `app/src/test` – **51 testów, 0 błędów**

| Klasa testowa | Zakres |
|---|---|
| `MoneyTest` | Parsowanie kwot („12,50”, „1 200”), odrzucanie niepoprawnych, formatowanie pl-PL, przeliczanie walut |
| `TransactionValidatorTest` | Wszystkie reguły walidacji formularza transakcji |
| `OtherValidatorsTest` | Walidacja nazwy kategorii, limitu budżetu, PIN-u |
| `PinHasherTest` | Poprawna / błędna weryfikacja, unikalność soli, brak PIN-u w skrócie |
| `FinanceCalculatorTest` | Podsumowania miesięczne, sumy kategorii, historia 6 miesięcy, średnia dzienna, progi budżetu |
| `CsvFormatterTest` | Escapowanie pól, ochrona przed CSV injection, format wiersza |
| `BackupCodecTest` | Serializacja / deserializacja, odrzucanie uszkodzonych i niespójnych plików |
| `ExchangeRateRepositoryTest` | Zapis kursów z API, mapowanie błędów sieci i HTTP, zachowanie cache offline |
| `TransactionEditViewModelTest` | Filtrowanie kategorii, walidacja, zapis PLN / EUR, edycja z zachowaniem kursu, błędy repozytorium, usuwanie |
| `TransactionsViewModelTest` | Filtrowanie (miesiąc, typ, fraza), usuwanie z cofnięciem |
| `CategoriesViewModelTest` | Walidacja, dodawanie, duplikaty, blokada usunięcia kategorii w użyciu |

ViewModele testowane są z atrapami repozytoriów (`testutil/Fakes.kt`) i `MainDispatcherRule`;
strumienie `Flow` weryfikowane biblioteką Turbine.

### 9.2 Testy instrumentalne – `app/src/androidTest` – **13 testów, 0 błędów**

Uruchomione na emulatorze *Medium Phone, Android 16 (API 36)*.

| Klasa testowa | Zakres |
|---|---|
| `DatabaseTest` (7) | Room w pamięci: filtrowanie i wyszukiwanie SQL (w tym znak `%`), aktualizacja, sumy kategorii, postęp budżetu, unikalność nazw, `RESTRICT` przy usuwaniu kategorii, pełny cykl kopii zapasowej, odrzucenie uszkodzonego pliku bez utraty danych |
| `TransactionEditScreenTest` (4) | Compose UI: wyświetlanie błędów walidacji, wprowadzanie danych i wybór kategorii, podgląd przeliczenia waluty, ekran blokady PIN |
| `NavigationTest` (2) | E2E na `MainActivity`: przejścia między wszystkimi zakładkami, ekran kategorii i powrót, otwarcie formularza z pulpitu i walidacja |

### 9.3 Testy manualne

| Scenariusz | Wynik |
|---|---|
| Przywrócenie `demo-backup.json` przez systemowy wybór plików | ✅ 117 transakcji, budżety i alerty na pulpicie |
| Pobranie kursów NBP i przeliczenie 150 EUR | ✅ ≈ 667,70 zł (kurs 4,4513 z 09.12.2026) |
| Tryb samolotowy → odświeżenie kursów | ✅ komunikat o braku sieci, wyświetlone kursy z pamięci |
| Obrót ekranu w trakcie wypełniania formularza | ✅ dane formularza zachowane |
| Wersja release (R8): nawigacja z argumentami, API, serializacja | ✅ działa poprawnie |
| Włączenie PIN-u, wyjście do ekranu głównego i powrót | ✅ wymagany PIN |
| Błędny PIN, a następnie poprawny | ✅ komunikat „Niepoprawny PIN (próby: 1)”, po poprawnym – odblokowanie |

### 9.4 Uruchamianie testów

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew connectedDebugAndroidTest
```

Raporty HTML: `app/build/reports/tests/testDebugUnitTest/index.html` oraz
`app/build/reports/androidTests/connected/debug/index.html`.

---

## 10. Instrukcja instalacji i uruchomienia

**Instalacja APK**

1. Skopiuj `dist/Portfel-1.0.0.apk` na telefon (Android 8.0 lub nowszy).
2. Zezwól na instalację z nieznanych źródeł i zainstaluj plik.
   Alternatywnie: `adb install dist/Portfel-1.0.0.apk`.

**Budowanie ze źródeł**

1. Wymagania: Android Studio z obsługą AGP 9.1, Android SDK 36.1, JDK 17+ (wbudowane JBR wystarczy).
2. *File → Open* → katalog projektu → synchronizacja Gradle.
3. *Run ‘app’* na emulatorze lub urządzeniu.
4. Wersja release: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`
   (na potrzeby zaliczenia podpisana kluczem debug).

**Dane demonstracyjne**

Plik `docs/demo-backup.json` zawiera przykładowe dane z 6 miesięcy. Skopiuj go na urządzenie
(np. `adb push docs/demo-backup.json /sdcard/Download/`) i wybierz *Ustawienia → Przywróć kopię zapasową*.

---

## 11. Możliwości rozbudowy

- synchronizacja z chmurą (np. Firebase Firestore) – nowa implementacja `TransactionRepository`,
- transakcje cykliczne i przypomnienia (WorkManager + powiadomienia),
- odblokowanie biometryczne (BiometricPrompt) jako alternatywa dla PIN-u,
- widżet ekranu głównego z saldem miesiąca (Glance),
- szyfrowanie bazy danych (SQLCipher) i migracje schematu Room.
