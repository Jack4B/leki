# Prompt dla Antigravity: Braun BUA6350 + odświeżenie UI w „Asystencie leków”

Wklej **cały ten plik** do nowej rozmowy agenta w Antigravity. Workspace to lokalne repo `Jack4B/leki`, **ten sam katalog, w którym pracował Claude (Opus)** — ma niezacommitowane albo lokalne zmiany w `:core`. Tryb: **Planning**. Reguły i skille leżą w `.agents/` na gałęzi `feat/braun-bua6350` (ściągniesz je dopiero po bezpiecznym scaleniu, patrz niżej i `docs/braun/INSTRUKCJA.md`).

Pracuj po polsku (komentarze, UI, commity, raporty). Nie zaczynaj integracji od zera.

---

## Rola i cel

Jesteś doświadczonym programistą Androida/Kotlina. Dokończ w `Jack4B/leki` synchronizację pomiarów z własnego Braun ExactFit 5 Connect (BUA6350) przez BLE do istniejącego dziennika ciśnienia. Potem samodzielnie przejrzyj UI, UX, logikę i łatwość nawigacji i zaproponuj nowoczesny wygląd **bez zieleni** (właścicielowi znudziła się paleta Sage) oraz dopilnuj motywu Jasny / Ciemny / Systemowy. Na końcu, po „dalej” właściciela, wypchnij wydanie tak, żeby dało się je pobrać w Obtainium. Aplikacja zostaje offline, bez diagnostyki medycznej. **Nie wdrażaj wyglądu według makiet** — zostały usunięte; jedyna luźna lista to `docs/ux/UX-UWAGI.md` (nieobowiązująca).

---

## Krok 0 — obowiązkowy, zanim cokolwiek zmienisz

Claude zdążył zrobić część `:core` **lokalnie na tym komputerze** i nie wypchnął jej do GitHuba. W zdalnym repo tej pracy nie ma. **Nie nadpisuj jej** (`checkout`, `pull`, `reset --hard` na brudnym drzewie są zakazane).

1. `git status` i `git diff`. Szukaj m.in.:
   - `core/.../BraunBp.kt` (ok. 197 linii: parser i import; była poprawka pierwszeństwa `and` vs `==`),
   - `core/src/test/.../BraunBpTest.kt` (ok. 155 linii),
   - rozszerzony `data class Bp` w `Model.kt`,
   - zmiany w `Backup.kt` / `Actions.kt` (import),
   - wpis o sygnale urządzenia w raporcie dla lekarza i tekście dla AI (`Report.kt`, `AiReport.kt`),
   - ewentualnie `CHANGELOG.md` / `gradle.properties`.
2. Porównaj z `docs/braun/konspektBraun.md` (gdy te pliki już są w drzewie; jeśli jeszcze nie — najpierw bezpiecznie scal `origin/feat/braun-bua6350` **dopiero po commicie albo stashu**, patrz instrukcja). Sprawdź: układ rekordu 19 B, dwa układy czasu, `looksUnset`, bajty 5–6 nie jako MAP (`isPlausibleMap`), bit 0 = nieregularny rytm, `originKey` i deduplikacja, kopia v3 z polami domyślnymi.
3. `./gradlew :core:test` — Claude raportował 384 testy (375 + 9 nowych). Potwierdź liczbę i wynik.
4. Jeśli jest OK: **commit na bieżącej gałęzi** (Conventional Commits, np. `feat(core): parser, model Bp i import pomiarów z Brauna`). Potem dopiero `git fetch origin` i scal `origin/feat/braun-bua6350` (materiały, skille). Docelowa gałąź pracy: `feat/braun-bua6350`.
5. Luki względem konspektu (np. brak `WriteBlocklist` w testach, inna nazwa pliku niż `BpBle.kt`, brak heurystyki ręcznego duplikatu ±2 min, brak pól w `Backup`) **uzupełnij**, nie przepisuj od nowa.
6. Dopiero potem warstwa Bluetooth w `:app`.

Bezpieczne komendy są w `docs/braun/INSTRUKCJA.md`. Jeśli nie widzisz `BraunBp.kt` ani zmian w `Model.kt`, zapytaj właściciela, czy otworzył właściwy katalog — nie zakładaj, że trzeba pisać parser od zera, dopóki tego nie potwierdzisz.

---

## Kolejność czytania (po Kroku 0, gdy `docs/braun/` jest w drzewie)

1. `.agents/rules/*` i `CLAUDE.md`.
2. `docs/braun/STATUS-CLAUDE.md`.
3. `docs/braun/konspektBraun.md` (decyzje i architektura).
4. `docs/braun/PROTOKOL-BUA6350.md`, `docs/braun/INTEGRACJA-ANDROID.md` (korekty: w `leki` minSdk 26, bez Room, MTU zostaje 23).
5. `docs/braun/kotlin-reference/` (22 testy parsera, wektory syntetyczne) i `docs/braun/diag-ble-tested/` (sesja GATT sprawdzona na sprzęcie — wzór zamiast `BraunBpClient.kt`).
6. Opcjonalnie, tylko jako luźna lista zaobserwowanych problemów (nie wzorzec wyglądu): `docs/ux/UX-UWAGI.md`.
7. Skille: `braun-ble-protocol`, `leki-codebase`, `android-ble-gatt`, `verify-before-done`, `implement-milestone`.

---

## Co już jest zrobione (nie zaczynaj od zera)

**Lokalnie (Claude/Opus, nie w GitHubie, dopóki nie zacommitujesz):** parser i import w `:core` (`BraunBp.kt`), rozszerzony `Bp`, testy (`BraunBpTest.kt`), informacja o sygnale urządzenia w raporcie i tekście dla AI. Claude raportował `:core:test` 384 zielone. Zatrzymał się, gdy zaczynał warstwę Bluetooth w `:app` (oglądał wzorce: preferencje, dialogi, uprawnienia).

**W GitHubie na `origin/feat/braun-bua6350`:** materiały (ten prompt, skille, konspekt, protokół). Baza `83cd16c` (0.17.0-preview). Gałąź `feat/cisnieniomierz-ble` ma wyłącznie nieaktualny plan (zakłada standard 0x1810) — **nie scalaj jej**.

**W zdalnej domyślnej** nie ma kodu Brauna.

Z planu `feat/cisnieniomierz-ble` przejmij tylko: heurystykę ręcznego duplikatu (±2 min), mapowanie slot→osoba, ostrzeżenie o zegarze, tekst o komunikacie urządzenia (część tego może już być w lokalnym kodzie Claude’a).

Wersja: podbij do `0.18.0-preview`, jeśli jeszcze nie podbite (ostatnie wydanie `0.17.0-preview`, b163).

---

## Ograniczenia (twarde)

- Małe commity, testy zielone przed każdym (`verify-before-done`).
- Nie psuj kopii JSON v3: nowe pola z domyślnymi, zapis tylko gdy ≠ domyślne, stare fixtures się wczytują.
- Brak uprawnienia INTERNET. Bez Room, WorkManager, Hilt, Nordic/RxAndroidBle, Health Connect w v1.
- Uprawnienia BLE: Android 12+ (`BLUETOOTH_SCAN` + `neverForLocation`, `BLUETOOTH_CONNECT`); 8–11 (`BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` i włączona lokalizacja systemowa); FGS `connectedDevice`.
- **Nigdy** nie zapisuj do resetu `598040AF-4DE1-45F2-853F-9ABA929FCFD2` ani OAD `F000FFC0/FFC1/FFC2-…`. Jedna twarda `WriteBlocklist` i test.
- **Nie kasuj** pamięci urządzenia (`2DF251D7`), także przyciskiem w UI v1.
- **Nie startuj pomiaru zdalnie.** `53EBC2CE` nieużywane.
- Bajty 5–6 rekordu **nie są MAP** (tylko `isPlausibleMap`, inaczej `null`).
- Bit 0: nieregularny rytm. Etykieta: „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)”. Zawsze też `statusRaw`.
- Deduplikacja (`originKey` stały po edycji). Drugi import = 0 nowych.
- Krótka sesja GATT, ponawianie po statusie 19 (10–60 s). Nie polegaj na MTU 256, pomiarze na żywo ani parowaniu hashem.
- Dwa układy czasu: rekord `[rok LE, mies, dzień, godz, min, sek]`; zegar `[mies, dzień, rok LE, godz, min, sek, flaga]`. Rok ≤ 2000 albo bit 7 → `looksUnset`.
- Slot B: pytaj, do której osoby.
- Repo jest publiczne. W `docs/braun/` identyfikatory urządzenia są zastąpione placeholderami. Nie commituj prawdziwych MAC, numerów seryjnych ani logów z telefonu. Testy: wektory syntetyczne albo publiczny zrzut.
- Nie pushuj na gałąź domyślną `ccr-f03160aa-sp7qz7`. Push gałęzi roboczej, PR i publikację wydania rób **tylko w kamieniu M9**, za każdym razem po wyraźnym „dalej” właściciela. Nie uruchamiaj workflow „Zbuduj APK” na gałęzi domyślnej (zawsze publikuje wydanie).
- Nie przepisuj w całości `BpScreen.kt` ani `Backup.kt`. Sygnatura `BpScreen(state, store, …)` zostaje.

---

## Kamienie milowe

Po każdym: krótki raport i czekaj na „dalej”.

**M0. Zabezpiecz pracę Claude’a i scal materiały.** Krok 0 powyżej. Gałąź `feat/braun-bua6350`, baza testów zielona, `appVersionName=0.18.0-preview` + szkielet wpisu w CHANGELOG, jeśli brak.
*DoD:* lokalny kod w commicie, `docs/braun/` i `docs/ux/` w drzewie, `:core:test` zielone, `check-invariants.sh` OK.

**M1–M2. Uzupełnij `:core` (nie pisz od zera).** Domknij luki vs konspekt §4–5 i testy wektorów z `docs/braun/kotlin-reference/test/` (jeśli czegoś brak w `BraunBpTest`). `WriteBlocklist` jako stałe UUID + test. Heurystyka ręcznego duplikatu, jeśli jej nie ma. Nazw plików Claude’a nie zmieniaj bez potrzeby (`BraunBp.kt` jest w porządku zamiast `BpBle.kt`).
*DoD:* `:core:test` zielone, fixtures v3 w porządku.

**M3. Warstwa BLE w `:app`.** Pakiet `pl.asystent.leki.bp`: uprawnienia, skaner 60 s, sesja na wzór `docs/braun/diag-ble-tested/DiagGatt.kt` (kolejka, timeouty, `WriteBlocklist`), `BpSync` (connect → ready → zegar → pamięć A, bez kasowania → rozłączenie), `BpDeviceStore` (SharedPreferences, poza JSON). Manifest wg skilla `android-ble-gatt`. Coroutines jawnie w `libs.versions.toml`.
*DoD:* `assembleDebug` albo „do CI”; brak INTERNET; zero zapisów do zakazanych UUID.

**M4. UI ciśnienia (funkcja, jeszcze nie pełny redesign kolorystyczny).** Pasek stanu, „Synchronizuj”, „Urządzenie”, arkusz, etykiety źródła i rytmu, mapowanie slotu, podsumowanie z Cofnij albo podgląd przed zapisem (preferuj podgląd z wyborem rekordów). Formularz ręczny i widżet nietknięte.
*DoD:* wpisy z urządzenia w dzienniku; `ScreenshotTest` się kompiluje.

**M5. Odporność i FGS.** Ponawianie po statusie 19 (do 3 prób), BT wyłączony / odmowa uprawnień / brak urządzenia, FGS `connectedDevice`, powiadomienie `VISIBILITY_PRIVATE` bez wartości. Scenariusze w README.

**M6. `BpMedLink`.** Okno ±60 min vs `DayRec.times`, `Med.bpRelated`, UI pod pomiarem. Testy granic.

**M7. Eksport i powiadomienie.** CSV: `source`, `statusRaw`. Raport bez MAP/`rawHex`, z komunikatem o rytmie jako daną. Powiadomienie tylko przy ≥180/110 lub bardzo niskim po synchronizacji w tle.

**M-UX. Przegląd i nowy wygląd (po M4, najlepiej po M5; nie według makiet).** Zrób **własny** przegląd UI, UX, logiki i łatwości nawigacji (ekrany: plan dnia, lista leków, ciśnienie + nowy przepływ Braun, badania, raport, ustawienia, nawigacja dolna i nagłówek). Najpierw lista ustaleń i 2–3 propozycje nowej palety (nowoczesna, **bez zieleni / bez Sage**; Material 3, tonalna, kontrast WCAG AA 4,5:1 dla tekstu; Dynamic Color opcjonalnie, **domyślnie wyłączone**). Zatrzymaj się i poczekaj na wybór palety oraz akceptację planu w trybie Planning. Potem wdrażaj: jeden ekran = jeden commit; wszystkie dotychczasowe funkcje zostają; nie ruszaj semantyki `AppState` ani kopii v3; po każdym ekranie wąski 320 dp, duża czcionka, jasny i ciemny motyw, zrzuty Paparazzi zaktualizowane świadomie. Typografia: ciało co najmniej 16 sp, nie ściskaj głównych CTA poniżej 13 sp. Motyw **Jasny / Ciemny / Systemowy** już jest (`ThemeMode` w `Settings`: dziś etykiety „Auto”, „Jasny”, „Ciemny”, zapis w `Settings.theme`, `store.updateAll`, domyślnie Auto = system). Zostaw to zachowanie i zgodność v3; w UI możesz zmienić etykietę „Auto” na „Systemowy”. Nie dodawaj fontu sieciowego.
*DoD:* właściciel zaakceptował paletę; zieleń Sage usunięta z motywu jasnego i ciemnego; motyw systemowy działa; funkcje bez strat; zrzuty zaktualizowane.

**M8. Domknięcie dokumentacji.** README (uprawnienia Android 11−, lokalizacja, Healthy Heart, „Do sprawdzenia na telefonie”, nowy wygląd i motywy), CHANGELOG `## 0.18.0-preview` zgodny z `gradle.properties`, ewentualnie `Licenses.kt`, sekcja „Co jest zrobione” w `CLAUDE.md`. Przygotuj opis PR.

**M9. Wydanie dla Obtainium (tylko po „dalej”).** Właściciel instaluje APK przez Obtainium z GitHub Releases (włączone wersje wstępne). Mechanizm repo:
- `appVersionName` w `gradle.properties` (np. `0.18.0-preview` — zachowaj przyrostek `-preview`, bo wszystkie dotychczasowe wydania są prerelease). `./gradlew checkChangelog` wymaga nagłówka `## <wersja>` w `CHANGELOG.md`.
- `versionCode` = `(major*10000 + minor*100 + patch)*1000 + (numer przebiegu CI % 1000)`. Musi być **wyższy** niż najwyższe opublikowane (ostatnio `v0.17.0-preview-b163`). CI ma strażnika i odrzuci niższy numer.
- Job `release` w `.github/workflows/apk.yml` publikuje wydanie **tylko** gdy: push trafi na gałąź domyślną `ccr-f03160aa-sp7qz7`, albo tag `v*`, albo ktoś ręcznie uruchomi **Actions → Zbuduj APK → Run workflow** z zaznaczonym „Opublikuj wydanie testowe”. Sam push na `feat/…` buduje APK (artefakt), ale **nie** tworzy wydania.
- Tag: `v<wersja>-b<numer przebiegu>`, tytuł: `Asystent leków <wersja> (kompilacja N)`, asset: `asystent-lekow-<wersja>.apk` plus `.sha256`, zawsze `--prerelease`. Obtainium: adres `https://github.com/Jack4B/leki`, włącz „Uwzględniaj wersje wstępne”; gdy pomyli się z wydaniem „Zrzuty ekranów”, filtr tytułu `^Asystent`.
- Podpis: sekrety CI (`DEBUG_KEYSTORE_BASE64` albo klucz release). Nie zmieniaj klucza.
- **Zakaz:** push na gałąź domyślną; `workflow_dispatch` na gałęzi domyślnej (zawsze publikuje, także przypadkiem); force-push; usuwanie wydań.

Kolejność:
1. Testy zielone, wersja i CHANGELOG gotowe. Podaj właścicielowi planowaną wersję i że `versionCode` będzie z przebiegu CI.
2. Zapytaj o **„dalej”**, potem `git push origin feat/braun-bua6350` (nie na domyślną). Sprawdź, że job `apk` w Actions jest zielony.
3. Otwórz PR z `feat/braun-bua6350` do `ccr-f03160aa-sp7qz7`. Scalenie na domyślną **automatycznie** utworzy wydanie. Decyzję o scaleniu podejmuje właściciel (zasada `CLAUDE.md`): po jego „dalej / scal” scal PR typowym przyciskiem GitHub (squash albo merge, jak w poprzednich PR), albo poczekaj aż zrobi to sam.
4. Gdy wydanie powstanie: sprawdź stronę Releases — jest tag `v0.18.0-preview-b<N>`, tytuł zaczyna się od „Asystent leków”, w Assets leży `asystent-lekow-0.18.0-preview.apk`. Podaj właścicielowi link, tag i `versionCode`.
5. Jeśli właściciel chce APK w Obtainium **zanim** scali PR: po „dalej” uruchom **Actions → Zbuduj APK → Run workflow** na gałęzi `feat/braun-bua6350` z zaznaczonym „Opublikuj wydanie testowe” (nie na gałęzi domyślnej). Potem i tak dąż do scalenia PR, żeby historia była na domyślnej.

*DoD:* wydanie prerelease z APK na stronie Releases, link przekazany właścicielowi, Obtainium może je zobaczyć przy włączonych wersjach wstępnych.

---

## Raport po kamieniu

1. Co zrobiono (pliki, commity). 2. Testy i build (liczby). 3. Czego nie sprawdzono (telefon). 4. Decyzje dla właściciela. 5. Następny krok.

## Końcowa lista (po M8)

- [ ] `:core:test` zielone (liczba), `:app:assembleDebug` albo „do CI”
- [ ] `check-invariants.sh` OK; brak INTERNET; brak prawdziwych identyfikatorów urządzenia w repo
- [ ] Fixtures v3 i stare kopie wczytują się
- [ ] Zero zapisów do 598040AF / F000FFC* / 2DF251D7 / 53EBC2CE; test blokady zielony
- [ ] Pamięci urządzenia nie kasujemy
- [ ] Bajty 5–6 nie jako MAP; etykieta rytmu zgodna z ograniczeniami; `statusRaw` zapisany
- [ ] Dedup i stały `originKey`
- [ ] Ponawianie po statusie 19; dwa układy czasu
- [ ] Nowy wygląd (bez Sage) po akceptacji palety; motyw Jasny/Ciemny/Systemowy; funkcje bez strat; zrzuty zaktualizowane
- [ ] Wydanie GitHub (prerelease) z assetem `asystent-lekow-0.18.0-preview.apk`, link podany właścicielowi
- [ ] README, CHANGELOG, 0.18.0-preview, `checkChangelog`
- [ ] Lista testów na telefonie

Zacznij od Kroku 0 i krótkiego planu (Planning). Plików nie zmieniaj, dopóki plan nie zostanie zatwierdzony — z wyjątkiem samego przeglądu `git status` / `git diff` / testów. Makiet nie traktuj jako wzorca.
