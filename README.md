# Portfel – aplikacja do zarządzania finansami osobistymi

Projekt zaliczeniowy z przedmiotu **Zaawansowane programowanie na platformę Android**
(temat nr 2: *Aplikacja do zarządzania finansami osobistymi*).

Portfel pozwala rejestrować przychody i wydatki (także w walutach obcych przeliczanych kursem NBP),
planować miesięczne budżety, analizować finanse na wykresach, eksportować dane do CSV
oraz tworzyć i przywracać kopie zapasowe.

| | |
|---|---|
| Język | Kotlin 2.4 |
| UI | Jetpack Compose + Material Design 3 |
| Architektura | MVVM + Clean Architecture (warstwy `ui` / `domain` / `data`) |
| Baza danych | Room (SQLite) |
| Sieć | Retrofit + kotlinx.serialization (API NBP) |
| Asynchroniczność | Kotlin Coroutines, Flow, StateFlow |
| Ustawienia | Jetpack DataStore |
| Testy | 51 testów jednostkowych + 13 instrumentalnych (Room, Compose UI, E2E) – wszystkie przechodzą |
| minSdk / targetSdk | 26 / 36 |

![Pulpit](docs/screenshots/01_pulpit.png)

## Szybki start

**Gotowy plik APK:** [`dist/Portfel-1.0.0.apk`](dist/Portfel-1.0.0.apk) – zainstaluj na urządzeniu z Androidem 8.0+.

Uruchomienie ze źródeł:

1. Otwórz katalog projektu w **Android Studio** (wersja z obsługą AGP 9.1, np. Otter / Panda lub nowsza).
2. Poczekaj na synchronizację Gradle (JDK 17+ – Android Studio dostarcza własne JBR 21).
3. Wybierz konfigurację `app` i urządzenie (emulator API 26+), kliknij **Run**.

Z wiersza poleceń:

```bash
./gradlew assembleDebug
```

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew connectedDebugAndroidTest
```

Dane demonstracyjne: skopiuj [`docs/demo-backup.json`](docs/demo-backup.json) na urządzenie
i wybierz **Ustawienia → Przywróć kopię zapasową** (117 transakcji z 6 miesięcy + budżety).

## Dokumentacja

Pełna dokumentacja projektu (cel, wymagania, diagramy architektury, przypadków użycia i bazy danych,
zrzuty ekranu, biblioteki, testy): **[docs/DOKUMENTACJA.md](docs/DOKUMENTACJA.md)**.

## Struktura katalogów

```
app/src/main/java/pl/portfel/
├── PortfelApp.kt, MainActivity.kt, MainViewModel.kt
├── di/            – ręczne wstrzykiwanie zależności (AppContainer)
├── domain/        – modele, interfejsy repozytoriów, walidacja, logika obliczeń (czysty Kotlin)
├── data/          – Room, Retrofit (NBP), DataStore, implementacje repozytoriów, kopie zapasowe
└── ui/            – ekrany Compose + ViewModele, nawigacja, motyw, komponenty wspólne
app/src/test/          – testy jednostkowe (JVM)
app/src/androidTest/   – testy instrumentalne (Room, Compose UI, nawigacja)
app/schemas/           – wyeksportowany schemat bazy Room
docs/                  – dokumentacja, zrzuty ekranu, dane demonstracyjne
dist/                  – plik APK
```
