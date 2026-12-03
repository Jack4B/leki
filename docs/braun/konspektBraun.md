# konspektBraun.md — wdrożenie Braun ExactFit 5 Connect (BUA6350) w Asystencie leków

Handoff dla innego modelu / agenta kodującego w repozytorium [Jack4B/leki](https://github.com/Jack4B/leki). Dokument jest samowystarczalny. **Nie kopiuj kodu z aplikacji Braun Healthy Heart.** Parser i komendy w `/workspace/braun-ble/kotlin/` są oryginalne (pakiet `com.example.braunbp` zmień na `pl.asystent.leki.core` / `pl.asystent.leki.bp`).

Stan repo przy pisaniu konspektu: commit `83cd16c`, wersja `0.17.0-preview`. Gałąź domyślna to `ccr-f03160aa-sp7qz7`; praca na `feat/…`, bez pusha na domyślną.

**Cel:** Użytkownik synchronizuje pomiary z własnego BUA6350 do istniejącego dziennika ciśnienia (wykresy, progi, raport PDF/CSV, kopia JSON v3). Aplikacja nadal bez internetu, bez diagnostyki medycznej.

**Źródło protokołu na tym egzemplarzu:** logi Braun Diag z 2026-12-03 (Europe/Warsaw), fw `1.0.14/A01.003`. Log-2 to wcześniejszy zapis *tej samej* sesji co log-1 (linia `15:59:48.622 Log zapisany: …155948.txt`), nie drugi test. Log-3 ma działające pobranie pamięci z dwoma pomiarami.

---

## 1. Co jest potwierdzone, a czego brakuje

Egzemplarz: nazwa `BUA6350`, adres `XX:XX:XX:XX:XX:XX`, model DIS `BLE/BUA6350`, producent `Kaz USA, Inc`, serial `XXXXXXXXXXX`, hw `1.0.0/A01.000`, fw i sw `1.0.14/A01.003`, System ID `xx xx xx xx xx xx 00 0a`, PnP `01 0d 00 00 00 10 01`. Telefon testowy z Androidem 16. Hash aplikacji diagnostycznej: `0x0A8378` (nie obowiązkowy do odczytu pamięci).

### Potwierdzone na tym fw (wdrażaj jako pewne)

- Skan, połączenie `TRANSPORT_LE`, discovery 7 usług, CCCD status=0, **brak PIN-u i bondingu**.
- **AES: nie.** `requiresAes("1.0.14/A01.003") == false`. Nadal wykrywaj fw **ściśle nowszy** niż `1.0.14` i wtedy włączaj AES (niesprawdzone na sprzęcie).
- **MTU=23** (nie 256). Rekord 19 B się mieści.
- **Główna ścieżka synchronizacji: pobranie pamięci, bez zapisu parowania, bez kasowania pamięci.**
  1. Włącz CCCD `991DEE0F` (`01 00`).
  2. Odczyt `25775D68` → np. `02 3c 02 00` = 2 użytkowników, max 60, A=2, B=0 (wcześniej pusta: `02 3c 00 00`). 4 bajty jawne.
  3. Dla `i in 0 until nA`: zapis `D4A0C8C3` `[user, i]`, np. `00 00` potem `00 01`.
  4. NOTIFY `991DEE0F`, pakiet 19 B, po ok. 80–90 ms. Indeks 0 = starszy rekord.
  5. **Nie zapisuj** na `2DF251D7` (kasowanie) ani na `598040AF` (reset) ani na OAD `F000FFC0`.
- Dwa prawdziwe rekordy (pomiar *przed* połączeniem):

```
# indeks 0, starszy, user A, status bit0=1
1e a9 00 68 00 01 00 ea 07 0c 03 10 03 00 48 00 00 01 00
→ SYS 169, DIA 104, puls 72, czas 2026-12-03 16:03:00, user 0, statusRaw=0x0001
# bajty 5–6 = 01 00 → „MAP”=1 — NIE zapisuj jako ciśnienie średnie

# indeks 1, nowszy
1e a6 00 64 00 00 00 ea 07 0c 03 10 05 00 49 00 00 00 00
→ SYS 166, DIA 100, puls 73, czas 2026-12-03 16:05:00, user 0, statusRaw=0x0000
# bajty 5–6 = 00 00 → „MAP”=0 — nie zapisuj
```

Układ rekordu (little-endian, flagi typowo `0x1E`): bajt 0 flagi; 1–2 SYS; 3–4 DIA; 5–6 nieufne „MAP”; **7–8 rok LE, 9 miesiąc, 10 dzień, 11 godz, 12 min, 13 sek**; 14–15 puls; 16 user (0=A, 1=B); 17–18 status.

- **Zegar CHAR `6114AC81` ma INNY układ:** `[miesiąc, dzień, rok LE, godz, min, sek, flaga]`.
  - Fabryczny: `01 01 d0 07 01 30 00 03` → 2000-01-01 01:48:00, **bez bitu 7 miesiąca**, ostatni bajt `0x03`. Traktuj rok ≤ 2000 (albo bit 7) jako nieustawiony (`DeviceClock.looksUnset`).
  - Zapis 24h: `0c 03 ea 07 10 00 05 00` status=0, odczyt identyczny → 2026-12-03 16:00:05. Ustawiaj zegar przy połączeniu.
- Reklama (skan): usługa `56484AAE-A8EB-4A97-AC19-A8EA6373E05A`, pole `09 ff 03 02 00 00 00 00 00 00` → Android key `0x0203`, model 3, 2 użytkowników, brak trybu parowania, hashe 0 (niesparowane).
- Rozłączenie **GATT status 19**: sesja 1 ~56 s po pierwszym CONNECTED (w trakcie odczytu liczników); sesja 3 ~22 s po CONNECTED / ~10 s po ostatniej operacji. Ponawiaj sesję; deduplikacja jest obowiązkowa, bo pamięci nie kasujemy.
- 7 usług jak w dokumentacji, w tym zablokowane w diagnostyce: OAD i reset fabryczny.

### Niepotwierdzone na tym egzemplarzu (kod / HA — wdrażaj ostrożnie albo zostaw na później)

| Temat | Stan | Co robić w v1 |
|---|---|---|
| Notify na żywo `2DB34480` | W logach **zero** powiadomień (pomiary zrobione przed połączeniem) | Włącz CCCD, zbieraj jeśli przyjdą; **nie opieraj synchronizacji na tym** |
| Zapis parowania `DEFFE5DE` | Nie testowano; historia działa bez niego | Nie wymagaj do v1; hash możesz zapisać później, gdy user wejdzie w menu parowania na urządzeniu |
| Kasowanie pamięci | Nie testowano (i nie wolno w ścieżce domyślnej) | Brak przycisku w v1 |
| Bit 0 statusu = **nieregularny rytm serca (symbol arytmii)** | **POTWIERDZONE 2026-12-03:** rekord 0 (169/104, 16:03) ma bit0=1, a ciśnieniomierz pokazał serduszko arytmii; rekord 1 ma 0 | Zapisz `statusRaw` i pochodną flagę `irregularHeartbeat = bit0`; w UI etykieta „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)” |
| Powiadomienia mankietu `77AB1C51`, kody `BC305904` | CCCD włączone, brak zdarzeń | Ignoruj w v1 |
| Bateria `0x2A19` | Zawsze `00`, nie 0x80/81/82 | Nie pokazuj „0%” |
| Slot B, AES na fw > 1.0.14 | Brak danych | AES wykrywaj po fw; slot B mapuj gdy się pojawi |
| PIN / bonding | Nie wystąpił | Jeśli system pokaże okno — użytkownik wpisuje kod z wyświetlacza |

---

## 2. Zasady bezpieczeństwa (twarde)

- **Nigdy** nie zapisuj na `598040AF-4DE1-45F2-853F-9ABA929FCFD2` (reset fabryczny).
- **Nigdy** nie zapisuj na usługę OAD `F000FFC0-0451-4000-B000-000000000000` (ani `F000FFC1`/`F000FFC2`).
- **Nie kasuj** pamięci urządzenia (`2DF251D7`) w ścieżce domyślnej ani przełącznikiem w UI v1.
- Nie kopiuj kodu Brauna. Nie loguj w `release` wartości ciśnienia, pełnego MAC ani `rawHex`.
- Brak uprawnienia `INTERNET` (CI to sprawdza, manifest ma `tools:node="remove"`).
- Aplikacja jest dziennikiem, nie wyrobem medycznym i nie stawia rozpoznań. Zostaw istniejące zastrzeżenia i ostrzeżenia 180/110 oraz 90/50.
- Oficjalna aplikacja Healthy Heart **kasuje pamięć po synchronizacji** i może zająć slot hasha — napisz to w README i w arkuszu urządzenia.

UUID-y (pełne):

| Rola | UUID |
|---|---|
| Usługa pomiaru | `56484AAE-A8EB-4A97-AC19-A8EA6373E05A` |
| Pomiar na żywo (notify) | `2DB34480-BCE5-4BB7-9F56-55BD202317C5` |
| Mankiet (notify, v1 ignoruj) | `77AB1C51-2F6B-4A7B-81AF-5E301984BF13` |
| Usługa sterowania Kaz | `BB647F01-D352-48DE-9015-D055B1355D7B` |
| Zegar rw | `6114AC81-2A71-4ACC-ADA5-555B63E8C5E1` |
| Liczniki read | `25775D68-EB3F-4EE5-961A-5312516CB0CA` |
| Żądanie rekordu write | `D4A0C8C3-6387-4ACA-BFAB-21AC412E5BE8` |
| Rekord z pamięci notify | `991DEE0F-75C1-4C7C-93ED-78FEF7F8E6DB` |
| Parowanie write (v1 nie wymagaj) | `DEFFE5DE-90B2-4D5C-9888-76BDAA950C78` |
| Kasowanie / reset / OAD | nie używać |

---

## 3. Repozytorium `leki` — jak tu kodować

To **nie jest** nowy dziennik i **nie wolno** wprowadzać Room, Hilt, WorkManager ani osobnej bazy.

| Fakt | Szczegół |
|---|---|
| Stos | Kotlin 2.0.21, AGP 8.7.3, Compose / Material 3, serialization 1.7.3, minSdk **26**, targetSdk / compileSdk **35**, Java 17 w `app`, JVM 21 w `core` |
| Moduły | tylko `:core` (czysty Kotlin, zero Androida, tu testy logiki) i `:app` (UI + platforma) |
| Stan | `AppState` w `core/.../Model.kt`; mutacje: czyste funkcje w `Actions.kt`; zapis: własne JSON + opcjonalne AES-GCM; warstwa Androida: `Store` w `LekiApp`, `store.update { }` |
| Ciśnienie dziś | `data class Bp(id, date, time, sys, dia, pulse?, ctx, note)`, `ctx` ∈ `rano`/`wieczór`/`inne`. Formularz, uśrednianie 2 pomiarów, wykres, historia, edycja, cofnięcie usunięcia, widżet |
| Progi | Użytkownik: domyślnie 135/85 i 90/60. Stałe ostrzeżenia: ≥180/110 i <90/50 (`Stats.kt`). Nie zmieniaj bez źródła i testu |
| Kopia | Format **v3**; nowe pola tylko z wartościami domyślnymi, wczytywanie starych fixtures musi przejść |
| Przypomnienia | `AlarmManager`, nie WorkManager |
| Osoby | do 8 profili; ciśnieniomierz ma tylko sloty A/B |
| DoD (`CLAUDE.md`) | `./gradlew :core:test`, przy zmianach `app/` jeszcze assemble/lint; podbitka `appVersionName`, wpis CHANGELOG, README; brak INTERNET i prawdziwych danych zdrowotnych w repo; Conventional Commits; PR z `feat/` |
| Konwencje | Teksty po polsku, neutralne płciowo. Dużych ekranów (`BpScreen.kt`, `Backup.kt`) nie przepisuj w całości — edytuj punktowo. Zależności tylko przez `gradle/libs.versions.toml` i z uzasadnieniem (rozmiar, licencja, brak sieci) |

**WorkManager nie jest pierwszym wyborem.** Urządzenie reklamuje się chwilę po włączeniu, a łącze i tak pada po kilkunastu–kilkudziesięciu sekundach. Synchronizacja: gdy użytkownik otworzy zakładkę / wciśnie „Synchronizuj”, plus opcjonalnie później Companion Device Manager + FGS typu `connectedDevice`.

---

## 4. Architektura i pliki

```
:core   (testy obowiązkowe)
  Model.kt              // rozszerz Bp polami z domyślnymi
  Actions.kt            // importDeviceBp (nie nadużywaj gołego addBp)
  Backup.kt             // odczyt/zapis nowych pól; stare kopie bez zmian
  Csv.kt, Report.kt, Stats.kt, BpTrend.kt  // kolumny / adnotacja źródła, bez zmiany progów
  nowy BpBle.kt         // UUID jako String/java.util.UUID, parser, AES, komendy
                        // przenieś z braun-ble/kotlin/.../BpMeasurementParser.kt
  nowy BpImport.kt      // mapowanie → Bp, originKey, looksUnset, ctx z godziny, MAP tylko gdy wiarygodne
  nowy BpMedLink.kt     // okno ±60 min względem DayRec.times

:app
  pl.asystent.leki.bp
    BraunBpScanner.kt, BraunBpSession.kt   // z braun-ble, bez BraunBpClient w :core
    BpDeviceStore.kt    // SharedPreferences: MAC, (opcjonalnie hash), mapowanie slot→profil
                        // NIE wchodzi do kopii JSON (wzór: AutoBackup)
    BpSyncService.kt    // FGS connectedDevice
    BpPermissions.kt
  pl.asystent.leki.ui
    BpScreen.kt         // pasek stanu, przycisk Synchronizuj (nie przepisuj całego pliku)
    BpDeviceSheet.kt    // skan, uprawnienia, ostatnia synchronizacja, „zapomnij urządzenie”
    MedEditor.kt        // opcjonalna flaga „lek na ciśnienie”
  AndroidManifest.xml
```

Przepływ v1: uprawnienia → skan / ostatni adres → `connect` + `awaitReady` + `setClock()` jeśli `looksUnset` (warto zawsze) → `downloadHistory(user, deleteAfter=false)` → ewentualnie `liveMeasurements` w tle sesji → `importDeviceBp` → `store.update`. Przy statusie 19: nowa sesja i ponowienie.

Testy parsera (w tym zrzuty z tego egzemplarza) są w `braun-ble/kotlin/src/test/.../BpMeasurementParserTest.kt` — przenieś je do `core/src/test` i zachowaj etykiety `EGZEMPLARZ 2026-12-03` / `PUBLICZNY ZRZUT` / `SYNTETYCZNE`. Uruchomienie lokalne parsera: `cd /workspace/braun-ble/kotlin && ./gradlew test` (wszystkie 22 testy zielone na dzień pisania).

---

## 5. Model `Bp` i deduplikacja

```kotlin
data class Bp(
    val id: String,
    val date: LocalDate,
    val time: LocalTime,
    val sys: Int,
    val dia: Int,
    val pulse: Int? = null,
    val ctx: String = "inne",
    val note: String = "",
    val source: String = "ręczny",   // "ręczny" | "braun"
    val map: Int? = null,            // tylko gdy isPlausibleMap; inaczej null
    val unit: String = "mmHg",
    val deviceId: String = "",
    val deviceUser: Int? = null,     // 0 = A, 1 = B
    val statusRaw: Int? = null,
    val clockNotSet: Boolean = false,
    val zoneId: String = "",
    val rawHex: String = "",         // w kopii JSON tak, w PDF dla lekarza nie
    val originKey: String = "",      // stały po edycji wpisu
)
```

`originKey` = `deviceId + "|" + deviceUser + "|" + dateTime co do sekundy + "|" + sys + "|" + dia + "|" + (pulse ?: "")`.

`importDeviceBp` pomija rekord, gdy jakikolwiek istniejący wpis ma ten sam `originKey`. Po ręcznej edycji wartości klucz zostaje — ponowna synchronizacja nie wskrzesza starych liczb i nie dubluje. To jest krytyczne, bo pamięci nie kasujemy.

Walidacja jak w `Backup`: SYS 30–300, DIA 20–200, puls 20–300 albo brak. kPa (flaga bit 0) przelicz na mmHg zanim trafi do `Bp`. `ctx` z godziny: przed 11:00 `rano`, od 17:00 `wieczór`, w pozostałych `inne` (jak formularz). `zoneId` = strefa telefonu w chwili synchronizacji. Gdy `looksUnset` na zegarze urządzenia — koryguj czasy rekordów i ustaw zegar.

Hash i MAC trzymasz w `BpDeviceStore` (telefon), nie w kopii przenoszonej na inny aparat. Mapowanie slotu A/B → `profileId`: domyślnie slot użyty przy pierwszej synchronizacji = aktywny profil; pakiet z nieprzypisanego slotu nie wpada „po cichu” do aktywnej osoby.

Opcjonalnie `Med.bpRelated: Boolean = false` — tylko wyróżnia leki ciśnieniowe w powiązaniu z dawką.

`Backup`: dopisz pola przy odczycie z domyślnymi; przy zapisie pomijaj puste (jak `lo`/`hi` przy badaniach). Fixtures v3 muszą się wczytać.

---

## 6. Uprawnienia (minSdk 26, target 35)

```xml
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
<uses-feature android:name="android.hardware.bluetooth_le" android:required="false" />
```

Runtime: API 31+ → `BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT`; API 26–30 → `ACCESS_FINE_LOCATION` **oraz** włączona lokalizacja systemowa, inaczej skan jest pusty (napisz to w UI i README). FGS typ `connectedDevice`; na zablokowanym ekranie bez wartości pomiaru (`VISIBILITY_PRIVATE`, jak przypomnienia o lekach). Przed podbiciem targetSdk do 36 sprawdź zasady FGS.

---

## 7. Interfejs

Po polsku, istniejący motyw. Zakładka Ciśnienie: pasek „szukam / połączono / zsynchronizowano o … / rozłączono, ponawiam / błąd” + „Synchronizuj” i „Urządzenie”. Wpisy `source=="braun"` z dyskretną etykietą. Formularz ręczny bez zmian (w tym widżet i uśrednianie 2 pomiarów).

Arkusz urządzenia: uprawnienia, skan 60 s, lista tylko BUA6350 / model 3, ostatnia synchronizacja (liczba nowych / pominiętych duplikatów), firmware, „zapomnij” (tylko dane telefonu). Instrukcja: urządzenie musi być włączone; najpierw zmierz, potem zsynchronizuj (pamięć jest źródłem); Healthy Heart kasuje pamięć.

Pod pomiarem: dawki z `DayRec.times` w oknie ±60 min (`BpMedLink.WINDOW`), leki z `bpRelated` na górze. Etykiety ESC/ESH 2023 tylko jako opcja informacyjna — **nie zamiast** progów użytkownika i ostrzeżeń 180/110.

---

## 8. Fazy, testy, DoD

Małe PR-y, jeden temat.

**Faza 1 — `core`:** parser + testy (w tym wektory poniżej), pola `Bp`, `Backup`, `importDeviceBp`, `isPlausibleMap`, `looksUnset`. DoD: `./gradlew :core:test` zielone, stare fixtures przechodzą.

Wektory, które muszą zostać w testach (już przechodzą w `braun-ble/kotlin`):

```
zegar fabryczny: 01 01 d0 07 01 30 00 03 → 2000-01-01T01:48, clockNotSet=false, looksUnset=true
zegar po zapisie: 0c 03 ea 07 10 00 05 00 → 2026-12-03T16:00:05; setClock(tej daty) daje te same bajty
liczniki puste: 02 3c 00 00
liczniki A=2:   02 3c 02 00
reklama: parseAdvertisement(0x0203, 00 00 00 00 00 00) → model 3, hashe 0
rekord 0: 1e a9 00 68 00 01 00 ea 07 0c 03 10 03 00 48 00 00 01 00 → 169/104/72 @ 16:03, status 1, MAP nieplausybilne
rekord 1: 1e a6 00 64 00 00 00 ea 07 0c 03 10 05 00 49 00 00 00 00 → 166/100/73 @ 16:05, status 0
AES na 4 B liczników rzuca; AES na jawnym rekordzie nie daje SYS=169
requiresAes("1.0.14/A01.003") == false
```

Dodatkowo testuj: duplikat po drugim imporcie tych samych rekordów; edycja SYS nie psuje `originKey`; kPa; stary JSON bez nowych pól.

**Faza 2 — `app`:** uprawnienia, skan, sesja, zegar, **pobranie pamięci jako pierwsze**, pasek UI. Live notify tylko jako dodatek. DoD: CI assemble/lint, brak INTERNET, da się pobrać pamięć i zobaczyć wpisy w dzienniku, formularz ręczny nietknięty, README z uprawnieniami na Androidzie 11 i starszym oraz z ostrzeżeniem o Healthy Heart.

**Faza 3:** FGS, ponawianie po statusie 19, ewentualnie CDM.

**Faza 4:** `BpMedLink`, CSV/raport (źródło, bez niemiarodajnego MAP, bez rawHex w PDF), powiadomienie tylko przy progu bezpieczeństwa po synchronizacji w tle.

---

## 9. Czego nie robić

- Room, nowy moduł Gradle „dla porządku”, WorkManager na start, Health Connect w v1, zależność Nordic/RxAndroidBle bez uzasadnienia.
- Kasowanie pamięci, reset, OAD, wymaganie parowania do pierwszej synchronizacji, poleganie na pomiarze na żywo albo na MTU 256.
- Zmiana domyślnych progów 135/85 i ostrzeżeń 180/110 bez źródła i testu.
- Pokazywanie baterii jako 0%, MAP=0 lub 1 na wykresie, ani sformułowań diagnostycznych typu „stwierdzono arytmię” (używaj „urządzenie zasygnalizowało nieregularny rytm serca”).
- `INTERNET`, analityka, prawdziwe dane zdrowotne w repo, przepisywanie całego `BpScreen.kt`.
- Scalanie na gałąź domyślną i wypychanie „na próbę” (każdy push buduje APK).

---

## 10. Procedura ponownego testu na urządzeniu

W Braun Diag (albo w nowej aplikacji), na włączonym ciśnieniomierzu:

1. Uprawnienia Bluetooth (i na Androidzie 11− lokalizacja systemowa).
2. Skan → połącz → poczekaj na CCCD („Subskrypcje gotowe”).
3. **Zrób pomiar, dopóki aplikacja jest połączona** (do sprawdzenia notify na `2DB34480` i ewentualnie mankiet). Działaj szybko: łącze może paść po ~10–60 s (status 19).
4. Odczytaj zegar; jeśli rok 2000 albo bit 7 — ustaw i odczytaj ponownie.
5. Odczytaj liczniki, pobierz pamięć A (i B, jeśli nie zero). Nie kasuj. Zapisz, czy pojawił się zapis parowania / prośba o PIN.
6. Bit 0 = arytmia jest już potwierdzony. Jeśli ekran pokaże symbol ruchu albo złego założenia mankietu — zanotuj, który rekord i jaki `statusRaw` (pozostałe bity nadal nieznane).
7. Zapisz i prześlij log. Przyda się też druga synchronizacja bez nowych pomiarów (same duplikaty).

Do wydania v1 **pobranie pamięci już wystarcza**. Ponowny test jest potrzebny głównie na: pomiar na żywo w trakcie połączenia, znaczenie bitu 0, baterię, slot B i (opcjonalnie) zapis hasha w menu parowania.

---

## 11. Otwarte decyzje produktowe i rekomendowane domyślne

Użytkownik jeszcze nie rozstrzygnął. Wdrażaj poniższe, chyba że powie inaczej:

1. **Healthy Heart obok Asystenta?** Ostrzegaj, że kasuje pamięć. Nie blokuj oficjalnej aplikacji.
2. **Mapowanie A/B → profile:** pierwsza synchronizacja zapisuje do aktywnej osoby (slot A w logu-3). Slot B pytaj, nie zgaduj.
3. **Kategorie ESC/ESH 2023:** nie w v1; zostają progi użytkownika i stałe ostrzeżenia.
4. **Okno powiązania z dawką:** 60 minut. Flaga „lek na ciśnienie” może wejść od razu (domyślnie wyłączona).
5. **Powiadomienie w tle:** tylko przy ≥180/110 lub bardzo niskim, nie przy każdym pomiarze.
6. **MAP i status w PDF:** nie wstawiaj niemiarodajnego MAP ani interpretacji bitu 0; w CSV można dać `statusRaw` i źródło.
7. **Kasowanie pamięci urządzenia:** nie w v1, nawet za potwierdzeniem.
8. **Parowanie hashem:** nie blokuj synchronizacji; opcjonalny krok w arkuszu, gdy reklama pokaże tryb parowania.

---

## 12. Szybki start implementacji

1. Gałąź `feat/braun-bua6350` od aktualnej domyślnej.
2. Parser + testy w `:core` (najpierw testy).
3. Pola `Bp` + `Backup` + `importDeviceBp`.
4. Uprawnienia, sesja, **downloadHistory(deleteAfter=false)**, pasek na `BpScreen`.
5. Ponawianie po statusie 19, FGS, powiązanie z dawkami, eksport.
6. README, CHANGELOG, `Licenses.kt` / `THIRD-PARTY-NOTICES.md` (protokół odtworzony samodzielnie, bez kodu Brauna), podbitka wersji, PR zgodnie z DoD.
