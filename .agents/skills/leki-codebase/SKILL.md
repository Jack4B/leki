---
name: leki-codebase
description: "Mapa i konwencje repozytorium Jack4B/leki (Asystent leków): gdzie jest model Bp, Backup, Store, BpScreen, jak dodawać pola, testy i wersje. Użyj przed każdą zmianą w core/ lub app/ tego repo."
---

# Kodowanie w repo `leki`

## Gdzie co jest
- `core/src/main/kotlin/pl/asystent/leki/core/Model.kt`: `Bp(id: String, date, time, sys, dia, pulse?, ctx, note)`, `AppState`, `DayRec(times: Map<String, LocalTime>)`, `Med`.
- `Actions.kt`: `addBp`, `saveBp`, `deleteBp` (czyste funkcje `AppState → AppState`). Tu dodaj `importDeviceBp`.
- `Backup.kt` (~540 linii): odczyt `parseState` (blok `val bp = …`, konstruktor `Bp(...)` pozycyjny) i zapis (`putJsonArray("bp")`). Czas zapisany jako `hh:mm` (bez sekund). Dopisz pola z domyślnymi; w zapisie pomijaj domyślne.
- `Stats.kt`, `BpTrend.kt`, `Csv.kt`, `Report.kt`, `AiReport.kt`: statystyki, wykres, CSV, raport. Progi 135/85, 90/60 oraz ostrzeżenia 180/110 i <90/50 zostają.
- `app/.../Store.kt`: `update { }` (aktywna osoba), `updateProfile(id) { }`, `activeId`, `profiles`. Kilka osób (do 8), każda ma osobny `AppState`.
- `app/.../ui/BpScreen.kt` (~390 linii): formularz, wykres, wiersze; edycja punktowa. `ScreenshotTest` (Paparazzi) wywołuje `BpScreen(state, store, …)`: nie łam sygnatury.
- `app/.../AutoBackup.kt`: wzór na `SharedPreferences` poza kopią JSON. `Reminders.kt`: wzór powiadomień (`VISIBILITY_PRIVATE`, kanały).
- `app/build.gradle.kts`: wersja z `gradle.properties` (`appVersionName`), `obok` = wariant testowy `pl.asystent.leki.obok` (manifest wspólny, uprawnienia też).

## Nowe pole w modelu: lista kontrolna
1. Pole w `data class` z wartością domyślną.
2. Odczyt w `Backup.parseState` (domyślna przy braku), zapis tylko gdy ≠ domyślna.
3. Test: stary JSON (fixture bez pola) ładuje się; round-trip zachowuje pole; domyślne nie trafia do pliku.
4. `ParityTest` i fixtures raportów nie mogą się zmienić bez świadomej decyzji.

## Testy
`core/src/test/kotlin/pl/asystent/leki/core/`, kotlin-test + JUnit 5, dane zmyślone. Przykłady: `ActionsTest.kt`, `BackupTest.kt`, `Fixtures.kt`, `BpTrendTest.kt`.

## Wersja i wydanie
Ostatnio opublikowane: `0.17.0-preview` (b163). Podbij `appVersionName` w `gradle.properties` (np. `0.18.0-preview`) już przy pierwszym commicie funkcji i dodaj `## 0.18.0-preview` w `CHANGELOG.md` (`./gradlew checkChangelog`). Zaktualizuj `README.md` (funkcja, uprawnienia, „Do sprawdzenia na telefonie”). `THIRD-PARTY-NOTICES.md` i `core/.../Licenses.kt` dopisz tylko jeśli dodajesz zależność.
