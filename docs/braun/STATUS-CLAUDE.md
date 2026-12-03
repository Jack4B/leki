# STATUS: co zrobił Claude (Opus) względem konspektu Braun

Aktualizacja 2026-12-03 wieczór (Europe/Warsaw). GitHub sprawdzony wcześniej; **lokalna praca Claude’a na komputerze właściciela** — ze zrzutu ekranu agenta (parser, testy, raport), nie z `git` na tym komputerze.

## Stan


| Gałąź / PR | Commit | Zawartość |
|---|---|---|
| domyślna `ccr-f03160aa-sp7qz7` | `83cd16c` (2026-11-28), 0.17.0-preview, PR #14 | cała aplikacja bez Bluetooth; wydanie `v0.17.0-preview-b163` |
| **`feat/cisnieniomierz-ble`** (bez PR) | `c7b23a8` + `233df15` (2026-11-29, docs) | tylko `docs/plan-cisnieniomierz-bluetooth.md` (plan nieaktualny: zakłada 0x1810) |
| PR #1–#14 | MERGED | żaden nie dotyczy BLE |
| **Lokalnie u właściciela (nie na GitHubie)** | niezacommitowane / lokalne | `:core`: `BraunBp.kt` (~197 linii, parser + import, poprawka `and` vs `==`), `BraunBpTest.kt` (~155), rozszerzony `Bp`, wpis w raporcie dla lekarza i tekście AI. Claude: `./gradlew :core:test` — 384 testy, 9 nowych. Zatrzymał się na starcie BLE w `:app` (wzorce preferencji, dialogów, uprawnień). |

`git grep -i bluetooth` na gałęziach zdalnych: zero w kodzie. **Wniosek: w GitHubie kodu integracji nie ma, ale na komputerze właściciela część `:core` już istnieje. Antigravity najpierw to znajduje, recenzuje i commituje — nie pisze parsera od zera.**

## Weryfikacja budowania (stan bazowy 83cd16c + docs)

- `./gradlew :core:test` (JDK 21): **BUILD SUCCESSFUL, 375 testów, 0 błędów**.
- `./gradlew :app:assembleDebug` (SDK 35): **BUILD SUCCESSFUL**.
- `lintDebug` nie uruchamiano (CI też go nie uruchamia).

## Plan Claude’a a konspektBraun (ważne różnice)

Plan z `feat/cisnieniomierz-ble` powstał **przed zakupem urządzenia i przed logami**. Założył standardowy Blood Pressure Profile (0x1810/0x2A35) i napisał, że przy protokole własnym producenta „integracji nie robimy”. Badanie sprzętu pokazało protokół własny (Kaz). **Obowiązuje `konspektBraun.md`** (decyzja właściciela, własne urządzenie, protokół odtworzony samodzielnie). Plan Claude’a: nie scalaj tej gałęzi, nie opieraj się na jego założeniach o 0x1810, bondingu i pliku `BleBp.parse`.

Pomysły z planu Claude’a warte przejęcia (dodane do kamieni milowych):

| Pomysł | Gdzie |
|---|---|
| Heurystyka „prawdopodobnie ten sam pomiar wpisany ręcznie” (ta sama data, godzina ±2 min, te same SYS/DIA) obok dokładnego `originKey` | M2 |
| Mapowanie użytkownik urządzenia → osoba w aplikacji osobno dla każdej osoby, nic „po cichu” | M4 |
| Ostrzeżenie o rozbieżności zegara urządzenia z telefonem (> 10 min) i ustawienie zegara | M3/M4 |
| Informacja o nieregularnym rytmie jako komunikat urządzenia (nie diagnoza), także w tekście dla AI | M7 |
| Ścieżka zastępcza OCR wyświetlacza (niezależna, mniejsza zmiana) | poza zakresem, opcjonalna |
| Instrukcja w UI/README: Healthy Heart kasuje pamięć i zajmuje slot | M4/M8 |
| Podgląd przed zapisem z polami wyboru (opcjonalnie) | M4, decyzja właściciela |

## Tabela: konspekt Braun vs repo

Legenda: **MISSING** = nie istnieje, **PARTIAL** = jest szkic/dokument, **DONE** = gotowe i działa, **BUGGY** = jest, ale błędne. Ścieżki względem repo `leki` (po wdrożeniu), źródła referencyjne w `docs/braun/`.

| # | Wymaganie konspektu | Status | Gdzie / uwagi |
|---|---|---|---|
| 1 | Gałąź `feat/braun-bua6350` od domyślnej | MISSING | jest tylko `feat/cisnieniomierz-ble` (docs); zakładaj nową od `ccr-f03160aa-sp7qz7` |
| 2 | Parser rekordu/zegara/liczników/reklamy + AES + komendy w `:core` | PARTIAL (lokalnie) | `BraunBp.kt` u właściciela; potwierdź kompletność vs konspekt i kotlin-reference. W GitHubie MISSING |
| 3 | Testy parsera w `core/src/test` | PARTIAL (lokalnie) | `BraunBpTest.kt` (~155 linii, 9 testów w puli 384). Porównaj z 22 wektorami referencyjnymi |
| 4 | Pola `Bp` (source, map, originKey, statusRaw, …) | PARTIAL (lokalnie) | model rozszerzony u właściciela; zweryfikuj listę pól vs konspekt §5 |
| 5 | `Backup` zapis/odczyt nowych pól, fixtures v3 | PARTIAL? (lokalnie) | sprawdź diff; w GitHubie MISSING |
| 6 | `importDeviceBp` + originKey + dedup + walidacja | PARTIAL (lokalnie) | import w `BraunBp.kt` / Actions; potwierdź dedup i heurystykę ±2 min |
| 7 | `isPlausibleMap`, `looksUnset` | MISSING | w kodzie referencyjnym są (`BpMeasurementParser.kt`) |
| 8 | Uprawnienia BT w manifeście + runtime | MISSING | `app/src/main/AndroidManifest.xml` nie ma żadnych uprawnień BT |
| 9 | Skaner, sesja GATT, `WriteBlocklist` | MISSING | wzór sprawdzony na sprzęcie: `docs/braun/diag-ble-tested/DiagGatt.kt`; `BraunBpClient.kt` w kotlin-reference NIE był testowany na sprzęcie |
| 10 | `BpDeviceStore` (SharedPreferences, poza kopią) | MISSING | wzór: `app/.../AutoBackup.kt` |
| 11 | Przepływ: connect → ready → setClock → pamięć (bez kasowania) → import → `store.update` | MISSING | kolejność kroków: `docs/braun/diag-ble-tested/DiagViewModel.kt` (`downloadMemory`) |
| 12 | Pasek stanu + „Synchronizuj” + „Urządzenie” w `BpScreen`, arkusz urządzenia | MISSING | `app/.../ui/BpScreen.kt` (386 linii), nowy `BpDeviceSheet.kt` |
| 13 | Etykieta nieregularnego rytmu w raporcie / AI | PARTIAL (lokalnie) | Claude dodał komunikat urządzenia do raportu i tekstu AI; UI aplikacji jeszcze nie |
| 14 | FGS `connectedDevice`, ponawianie po statusie 19 | MISSING | faza 3 |
| 15 | `BpMedLink` (±60 min względem `DayRec.times`), `Med.bpRelated` | MISSING | faza 4 |
| 16 | CSV, raport, powiadomienie | PARTIAL (lokalnie, raport/AI) | część tekstu raportu jest; CSV i powiadomienie raczej nie |
| 17 | README (uprawnienia Android 11−, lokalizacja, ostrzeżenie Healthy Heart), CHANGELOG, wersja, `Licenses.kt` | MISSING | wersja 0.17.0-preview; podbij do ≥ 0.18.0-preview |
| 18 | Plan / dokumentacja koncepcji | PARTIAL | `docs/plan-cisnieniomierz-bluetooth.md` na `feat/cisnieniomierz-ble` (nieaktualny: zakłada standard 0x1810; nie scalaj) |
| 19 | Braun Diag (APK diagnostyczny) | DONE (poza repo `leki`) | źródło `docs/braun/diag-ble-tested/`, potwierdził pobranie pamięci i bit 0 |

**BUGGY:** nic w repo (brak kodu). Uwagi o materiałach referencyjnych:
- `INTEGRACJA-ANDROID.md` mówi „minSdk 28” i `requestMtu(256)` jako element `awaitReady()`; w `leki` `minSdk = 26`, a na tym egzemplarzu MTU zostaje 23. W kodzie docelowym MTU jest opcjonalne i nie blokuje.
- `INTEGRACJA-ANDROID.md` sugeruje Room: **w `leki` nie wolno** (stan w `AppState`/JSON).
- Zależność `kotlinx-coroutines-android` nie jest zadeklarowana w `app/build.gradle.kts` (jest tylko tranzytywnie z Compose/lifecycle); jawnie dodaj przez `libs.versions.toml` z uzasadnieniem.
- W tej gałęzi `docs/braun/` jest zsanityzowane (MAC, numer seryjny, System ID i model telefonu zastąpione placeholderami). Wartości przykładowych pomiarów w wektorach mogą zostać. Nie wklejaj z powrotem prawdziwych identyfikatorów.

## Ryzyka otwarte (do sprawdzenia na telefonie)
Zachowanie urządzenia po zapełnieniu 60 rekordów bez kasowania; pomiar na żywo w trakcie połączenia; slot B; bateria; zachowanie przy FGS na Realme/Android 16; tryb parowania hashem (opcjonalny).
