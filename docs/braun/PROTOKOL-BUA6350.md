# Protokół BLE: Braun ExactFit 5 Connect (BUA6350)

Opracowanie na potrzeby **interoperacyjności** (dyrektywa 2009/24/WE, art. 6; w Polsce art. 75 ust. 2 pkt 3 ustawy o prawie autorskim). Służy temu, żeby własna aplikacja mogła odczytać pomiary z własnego ciśnieniomierza. Dokument opisuje protokół i nie zawiera kodu Brauna. Wszystkie przykłady w `kotlin/` to oryginalny kod.

## 0. Źródła i poziomy pewności

| Źródło | Co to jest |
|---|---|
| **APK** | Braun Healthy Heart, pakiet `kaz.bpmandroid`, wersja **2.4.4 (versionCode 43)**, minSdk 29, targetSdk 36. Pobrany z APKPure. SHA-256 `3724bbe2490be868559744021ee561c6acf8806435e0f1715c85a102bdaaba06` zgadza się z sumą podaną przez APKPure. Kod Kotlin/Java **nie jest zaciemniony**, a logika BLE nie siedzi w bibliotece natywnej (jedyne pliki `.so` to SQLCipher i DataStore). Analiza: REA (`inspect-android-package`, `search-android-classes`, `inspect-android-method`) oraz JADX dla `classes5.dex`. |
| **HA** | Publiczne zrzuty z prawdziwego BUA6350 (fw `1.0.14/A01.003`) w repozytorium `github.com/cedhuf/ha-braun-ble`, plik `docs/bua6350-support.md`. |
| **GB** | Gadgetbridge, obsługa iCheck 7 BPW4500 (PR #5886/#5949 na Codebergu): ta sama usługa i charakterystyka pomiaru, pakiet 19 B LE. |
| **DIAG** | Logi Braun Diag 0.1.0 z egzemplarza użytkownika, 2026-12-03 (Europe/Warsaw). Telefon testowy z Androidem 16. Urządzenie: nazwa `BUA6350`, adres `XX:XX:XX:XX:XX:XX`, fw/sw `1.0.14/A01.003`, hw `1.0.0/A01.000`, producent `Kaz USA, Inc`, model `BLE/BUA6350`, nr seryjny `XXXXXXXXXXX`. Sesja 1 (log pełny + wcześniejszy zapis o 15:59:48 to ta sama sesja, nie dwa testy): skan, DIS, zegar, pusta pamięć. Sesja 3: pobranie 2 rekordów z pamięci. |

Etykiety pewności:
- **[KOD]**: potwierdzone w kodzie aplikacji.
- **[KOD+HA]**: potwierdzone w kodzie i zgodne z bajtami z prawdziwego urządzenia.
- **[WNIOSEK]**: wynika z kodu, ale nie ma jeszcze potwierdzenia na urządzeniu.
- **[NIEZNANE]**: trzeba sprawdzić przechwyceniem.
- **[DIAG]**: potwierdzone na powyższym egzemplarzu (fw 1.0.14/A01.003). Gdzie stoi obok [KOD] albo [HA], ten egzemplarz się zgadza albo precyzuje zachowanie.

## 0.1 Potwierdzenie na egzemplarzu (2026-12-03, fw 1.0.14)

**Potwierdzone [DIAG]:** skan (nazwa `BUA6350`, UUID usługi pomiaru, dane producenta `03 02` + sześć bajtów `00` = model 3, 2 użytkowników, brak trybu parowania, hashe slotów puste), połączenie `TRANSPORT_LE` bez PIN-u i bez bondingu, discovery 7 usług (w tym zablokowane OAD `F000FFC0` i reset `598040AF`), CCCD status=0 na `2DB34480`, `991DEE0F`, `BC305904`, `77AB1C51`, `FCE1BE76`. MTU wynegocjowane **23** (oficjalna apka prosi o 256; 19-bajtowy rekord i tak się mieści). DIS jak wyżej. **AES wyłączone** (`requiresAes("1.0.14/A01.003") == false`); próba odszyfrowania jawnego rekordu daje bzdury, a liczniki przychodzą jako 4 B, nie 16 B.

Zegar CHAR `6114AC81` (układ: **miesiąc, dzień, rok LE, godz, min, sek, flaga**): odczyt przed ustawieniem `01 01 d0 07 01 30 00 03` → 2000-01-01 01:48:00, **bit 7 miesiąca nieustawiony**, ostatni bajt `0x03` (znaczenie niejasne, to nie jest tylko 0/1 dla 12h). Zapis `0c 03 ea 07 10 00 05 00` status=0, odczyt identyczny → 2026-12-03 16:00:05 (24h).

Liczniki `25775D68`: `02 3c 00 00` (pusta pamięć), potem `02 3c 02 00` (2 rekordy użytkownika A, 0 u B, max 60).

**Pobieranie pamięci działa bez zapisu parowania (DEFFE5DE).** Ścieżka: CCCD na `991DEE0F` → odczyt liczników → zapis `D4A0C8C3` `[user, index]` (`00 00`, potem `00 01`) → NOTIFY `991DEE0F` po ok. 90 ms, pakiet 19 B, jawny. Pamięci nie kasowano. Indeks 0 = starszy rekord.

Rekordy z tej sesji (pomiar wykonany *przed* połączeniem):

| Indeks | Surowe 19 B | SYS/DIA/puls | Czas urządzenia | User | statusRaw |
|---|---|---|---|---|---|
| 0 | `1e a9 00 68 00 01 00 ea 07 0c 03 10 03 00 48 00 00 01 00` | 169 / 104 / 72 | 2026-12-03 16:03:00 | A | `0x0001` (bit 0) |
| 1 | `1e a6 00 64 00 00 00 ea 07 0c 03 10 05 00 49 00 00 00 00` | 166 / 100 / 73 | 2026-12-03 16:05:00 | A | `0x0000` |

Bajty 5–6 (w standardzie 0x2A35: MAP) na tym fw wyszły `01 00` i `00 00` — **to nie jest realne ciśnienie średnie**. Nie zapisuj ich jako MAP. (W publicznym zrzucie HA to pole bywało wiarygodne, np. 90 przy 116/73; stosuj heurystykę: MAP tylko gdy ściśle między DIA a SYS.)

Znacznik czasu w **rekordzie pomiaru**: **rok LE, miesiąc, dzień, godz, min, sek** (bajty 7–13). To **inny układ** niż CHAR zegara. Parser rekordu jest zgodny z tymi zrzutami.

**Nie zaobserwowano** powiadomienia na `2DB34480` (pomiar na żywo) — w sesji 3 pomiary były wcześniej, a w sesji 1 nie było pakietu SYS/DIA. Żywy odczyt pozostaje [KOD+HA], na tym egzemplarzu niepotwierdzony. Nie testowano zapisu parowania, kasowania, slotu B, powiadomień mankietu, kodów błędu.

Rozłączenie GATT **status 19** (Remote User Terminated): w sesji 1 ok. 56 s po pierwszym CONNECTED (w trakcie odczytu liczników, bez pomiaru); ponowne łączenie w tej samej minucie nie wydłużyło sesji. W sesji 3 ok. 22 s po CONNECTED / ok. 10 s po ostatniej operacji pamięci. Timeout jest krótki i zmienny — sesję trzeba ponawiać. Bateria `0x2A19` zawsze `00` (nie 0x80/81/82) — kodowania nie potwierdzono, nie pokazuj „0%”.

## 1. Modele i rozpoznawanie

| Kod modelu | Model | Nazwa w apce | Źródło |
|---|---|---|---|
| 1 | BPW4500 | iCheck 7 | [KOD] |
| 2 | BUA7200 | ActivScan 9 | [KOD] |
| **3** | **BUA6350** (oraz BUA4500) | **ExactFit 5** | [KOD+HA] |
| 4 | BUA4075 | ExactFit 2 | [KOD] |

- Charakterystyka Model Number (0x2A24) zawiera `BLE/BUA6350`, co odpowiada kodowi modelu 3. [KOD+HA+DIAG]
- Nazwa w reklamie BLE to `BUA6350`. Apka sprawdza, czy nazwa zaczyna się od „BUA” i czy po niej stoi liczba z zakresu 4100–6999. [KOD+HA+DIAG]
- **ExactFit 2 (BUA4075) ma zupełnie inny, zabezpieczony protokół** (usługa `AEB23580-…`, ECDH, wyzwanie i odpowiedź, AES z kluczem sesyjnym). **BUA6350 go nie używa.** [KOD]

Pliki: `kaz/bpmandroid/utils/BLEUtils.java` (stałe `DEVICE_MODEL_*`, enum `DeviceType`), `kaz/bpmandroid/ble/BluetoothManager.java` (metoda `decodeReceivedDeviceInfo`), `kaz/bpmandroid/ble/MainBluetoothAdapter.java` (metoda sprawdzająca nazwę przed połączeniem, ok. linii 1630–1700).

## 2. Reklama (advertising)

- **Filtr skanowania:** usługa `56484AAE-A8EB-4A97-AC19-A8EA6373E05A`, tryb `SCAN_MODE_LOW_LATENCY`, limit skanu 60 s, ponowienie po 5 s. [KOD+HA]
- Urządzenie reklamuje się po włączeniu do zwykłego pomiaru, czyli nie tylko w trybie parowania. [HA]
- **Dane producenta (AD 0xFF).** Braun nie wpisuje tam prawdziwego Company ID. [KOD+HA]

| Bajt AD (po typie 0xFF) | Klucz w `ScanRecord.getManufacturerSpecificData()` | Znaczenie |
|---|---|---|
| 0 | młodszy bajt klucza | kod modelu (3 = BUA6350) |
| 1 | starszy bajt klucza | flagi: bity 0–3 = liczba użytkowników; bit 4 (0x10) = slot A w trybie parowania; bit 5 (0x20) = slot B w trybie parowania; bit 6 = LED |
| 2–4 | wartość[0..2] | hash 24-bitowy (big-endian) telefonu sparowanego w slocie A |
| 5–7 | wartość[3..5] | hash 24-bitowy (big-endian) telefonu sparowanego w slocie B |

Przykład z HA: id `0x0203`, dane `48 91 c8 fc ff 98` → model 3, 2 użytkowników, brak trybu parowania, hashA = `0x4891C8`, hashB = `0xFCFF98`.
Przykład [DIAG], urządzenie niesparowane: w rekordzie skanu pole `09 ff 03 02 00 00 00 00 00 00` (klucz Androida `0x0203`, wartość sześć zer) → model 3, 2 użytkowników, brak trybu parowania, hashA = hashB = 0. Filtr usługi i nazwa `BUA6350` potwierdzone.
- Oficjalna apka uznaje urządzenie za „swoje”, gdy jej zapisany hash równa się hashA (wtedy użytkownik 0) albo hashB (użytkownik 1). [KOD]
- Apka ustawia też flagę szyfrowania, gdy **bajt 51 surowego rekordu skanu** równa się 1. Potem i tak nadpisuje ją po odczycie wersji firmware (§6). [KOD] Na wartość z firmware można polegać, bajt 51 jest kruchy.

Pliki: `MainBluetoothAdapter.java` (metody `parseScanResult` i `discoverDevices`), `kaz/bpmandroid/util/service/BleOperationService.java` (metoda `onAdvertisementFound`).

## 3. Usługi i charakterystyki GATT

| Usługa | Charakterystyka | Właściwości | Rola | Pewność |
|---|---|---|---|---|
| **56484AAE-A8EB-4A97-AC19-A8EA6373E05A** (pomiar) | **2DB34480-BCE5-4BB7-9F56-55BD202317C5** | notify | **pomiar na żywo** (§5) | KOD+HA |
| | 77AB1C51-2F6B-4A7B-81AF-5E301984BF13 | notify | „intermediate pressure” (ciśnienie w mankiecie); apka go nie parsuje | KOD (nazwa) |
| | C3A2ED78-B3F1-4086-AB3B-BF3C5685A745 | read | „feature”; HA odczytało `0000`, apka nie używa | KOD (nazwa)+HA |
| **BB647F01-D352-48DE-9015-D055B1355D7B** (sterowanie Kaz) | FCE1BE76-A487-4331-96B0-53C8097E306C | write, notify | imię użytkownika na wyświetlaczu (§7.1) | KOD |
| | 6114AC81-2A71-4ACC-ADA5-555B63E8C5E1 | read, write | zegar urządzenia (§7.2) | KOD+HA |
| | DEFFE5DE-90B2-4D5C-9888-76BDAA950C78 | write | parowanie aplikacji, czyli zapis hasha do slotu (§7.3) | KOD |
| | 25775D68-EB3F-4EE5-961A-5312516CB0CA | read | liczniki pamięci (§7.4) | KOD+HA |
| | D4A0C8C3-6387-4ACA-BFAB-21AC412E5BE8 | write | żądanie rekordu z pamięci `[user, index]` | KOD |
| | 991DEE0F-75C1-4C7C-93ED-78FEF7F8E6DB | notify | odpowiedź z rekordem (format jak §5) | KOD |
| | 2DF251D7-B858-450C-9779-32745E5E4727 | write | **kasowanie** rekordów | KOD |
| | BC305904-03CD-4858-8AE0-B184F2A52898 | read, notify | kod błędu pomiaru (§7.6) | KOD |
| | 53EBC2CE-344C-4C5D-9D65-4740AA4660CD | write | sterowanie pomiarem; apka wysyła `01` po błędzie timeout | KOD |
| | 598040AF-4DE1-45F2-853F-9ABA929FCFD2 | write | **reset fabryczny**, nie dotykać | KOD (nazwa) |
| 180A Device Information | 2A24 / 2A26 / 2A28 / 2A29 / 2A25 / 2A23 | read | model, firmware (np. `1.0.14/A01.003`), software, producent `Kaz USA, Inc`, numer seryjny, System ID | KOD+HA |
| 180F Battery | 2A19 | read, notify | W kodzie apki: **to nie procent** (0x80 pusta, 0x81 słaba, 0x82 dobra). Na egzemplarzu [DIAG] każdy odczyt zwrócił `00` — kodowania nie potwierdzono, nie pokazuj jako 0%. | KOD / DIAG niejasne |
| F000FFC0-0451-4000-B000-000000000000 (TI OAD) | F000FFC1 / F000FFC2 | write, notify | aktualizacja firmware, **nie dotykać** | KOD+HA |

- **Standard 0x1810 / 0x2A35 nie jest używany jako usługa.** Pakiet pomiaru ma jednak układ wzorowany na 0x2A35 (§5). [KOD+HA]
- Pliki: `kaz/bpmandroid/utils/BLEUtils.java` (wszystkie UUID), `BluetoothManager.java` (metoda `doNextCharacteristicOperations`, która rozdziela zdarzenia według usługi).

## 4. Połączenie, bonding i PIN

- `connectGatt(autoConnect = false, TRANSPORT_LE)`, potem `requestMtu(256)` i `discoverServices()`. [KOD] Na egzemplarzu [DIAG] po prośbie o większe MTU wynegocjowano **MTU=23**. Nie zakładaj 256; 19-bajtowy rekord i 8-bajtowy zegar mieszczą się w 20 B ładunku ATT.
- Po discovery apka włącza CCCD (0x2902) na **wszystkich** charakterystykach notify/indicate oprócz baterii. Notify dostaje 0x0001, indicate 0x0002. Kolejka zapisów idzie jeden po drugim. Następnie apka czyta wszystkie odczytywalne charakterystyki **spoza** usługi BB647F01 (czyli DIS i 56484AAE). [KOD]
- Zapisy idą jako `WRITE_TYPE_DEFAULT`, czyli z odpowiedzią. Między krokami apka robi przerwy 200–500 ms. [KOD]
- **Bonding:** aplikacja **nigdzie nie woła `createBond()`** (w żadnym pliku dex nie ma tego wywołania) ani nie obsługuje `ACTION_PAIRING_REQUEST`. HA nie zaobserwowało żadnej prośby o bonding ani PIN-u na BUA6350. **Wniosek: BUA6350 nie wymaga bondingu BLE ani PIN-u.** [KOD+HA+DIAG] 6-cyfrowy PIN z opisu integracji HA dotyczy termometrów ThermoScan (inny protokół). Jeśli Twój egzemplarz jednak poprosi o PIN, Android pokaże systemowe okno parowania i to wystarczy.
- „Parowanie” w sensie Brauna to **zapis 24-bitowego hasha telefonu do slotu A/B** (§7.3). To warstwa aplikacji, a nie bonding BLE.
- Urządzenie samo zrywa połączenie. [HA] pisało o ~60 s po pomiarze. [DIAG]: GATT status **19** także bez świeżego pomiaru (sesja 1: ~56 s po pierwszym CONNECTED, w trakcie odczytu liczników) oraz ~10 s po zakończeniu pobierania pamięci / ~22 s po CONNECTED (sesja 3). Timeout jest krótki i zmienny; ponawiaj sesję, nie polegaj na długim połączeniu.
- Status 133 przy łączeniu: apka ponawia połączenie. [KOD] Pliki: `MainBluetoothAdapter.java` (`connect`, `updateDescriptors`, `readCharacteristics`), `MainBluetoothAdapter$connect$gattCallback$1$1.java`.

## 5. Format pakietu pomiaru (2DB34480 i 991DEE0F)

Little-endian, typowo 19 bajtów. Offsety są **stałe**: apka czyta puls z bajtów 14–15 niezależnie od flagi czasu. [KOD+HA]

| Bajty | Pole | Uwagi |
|---|---|---|
| 0 | flagi | bit0: 1 = kPa, 0 = mmHg; bit1 = jest czas; bit2 = jest puls; bit3 = jest ID użytkownika; bit4 = jest status. Typowo `0x1E` |
| 1–2 | skurczowe | uint16 (HA traktuje to jako SFLOAT; przy wykładniku 0 to ta sama wartość) |
| 3–4 | rozkurczowe | jw. |
| 5–6 | „MAP” (średnie) w układzie 0x2A35 | Na fw 1.0.14 [DIAG] wartości `1` i `0` przy 169/104 i 166/100 — **nie zapisuj jako MAP**. Heurystyka: użyj tylko gdy ściśle między DIA a SYS (tak było w zrzucie HA: 90 przy 116/73). Zawsze zostaw `rawHex`. |
| 7–8 | rok | uint16 **little-endian**. W rekordzie pomiaru kolejność to rok, miesiąc, dzień, godz, min, sek — **inaczej niż w CHAR zegara** (§7.2). [KOD+HA+DIAG] |
| 9 | miesiąc | bity 0–6 = miesiąc; **bit 7 = zegar nieustawiony** (apka wtedy wylicza czas z „uptime”) [KOD] |
| 10 / 11 / 12 / 13 | dzień / godz / min / sek | czas lokalny urządzenia, bez strefy |
| 14–15 | puls | uint16 |
| 16 | ID użytkownika | 0 = A, 1 = B. Apka **odrzuca** pakiet, gdy ID ≠ wybrany użytkownik [KOD] |
| 17–18 | status | uint16, patrz niżej |

**Status, czyli rozbieżność:** oficjalna apka traktuje **bit 0** jako „irregular pulse”. [KOD] Standard 0x2A35 (i HA) nazywa bit 0 „ruchem ciała”, a nieregularny puls to bit 2. **POTWIERDZONE na BUA6350 fw 1.0.14 (2026-12-03): bit 0 = nieregularny rytm serca** — rekord z bit0=1 to ten, przy którym ciśnieniomierz pokazał serduszko arytmii. Zgodne z oficjalną apką, niezgodne ze standardem 0x2A35 (tam bit 0 = ruch). Pozostałe bity nieznane; zapisuj surowe 16 bitów.

Przykład z HA: `1e 7400 4900 5a00 ea07 0a 0b 0f 0f 00 5b00 00 0100` → 116/73, MAP 90, 2026-10-11 15:15:00, puls 91, użytkownik A, status 0x0001.

Pliki: `BluetoothManager.java` (metody `returnMeasurementData`, `getReadingDateWithAllValidTimeFormat`, `isValidTimestamp`).

## 6. Szyfrowanie warstwy aplikacji (tylko nowsze firmware)

- Włącza się, gdy model = 3 **i** firmware (część przed `/` z 0x2A26) jest **ściśle nowszy** niż `1.0.14`. Porównanie w apce zwraca `false` przy równości. **Fw 1.0.14 nie szyfruje**, co potwierdzają jawne pomiary w HA oraz rekordy i liczniki [DIAG] (4 B jawne, odszyfrowanie AES daje bzdury). [KOD+HA+DIAG]
- Algorytm to **AES-128, pojedynczy blok, ECB, bez IV**. Własna implementacja Brauna daje wyniki identyczne ze standardowym `AES/ECB/NoPadding` (sprawdzone na 1000 losowych bloków). Klucz jest **stały**: `2b7e151628aed2a6abf7158809cf4f3c`. To publicznie znany przykładowy klucz z FIPS-197 / NIST SP 800-38A. [KOD]
- **Komendy wysyłane:** payload dopełniony bajtami `0xFF` do 16 B i zaszyfrowany. Dotyczy: zegara, żądania rekordu, kasowania. **Parowanie (DEFFE5DE) nie jest szyfrowane.** Imię (18 B) apka próbuje zaszyfrować, ale funkcja przyjmuje tylko 16 B, więc w praktyce idzie jawnie z dopełnieniem `0xFF`. [KOD]
- **Dane odbierane:** pomiar ma odszyfrowany blok z bajtów **1..16**, a bajt 0 (flagi) i 17–18 (status) zostają jawne. Liczniki 25775D68 mają odszyfrowane bajty 0..15. [KOD]
- [NIEZNANE] Na urządzeniu z fw > 1.0.14 nikt publicznie tego nie sprawdzał.

Pliki: `kaz/bpmandroid/ble/aes/BUA6350/AES128EncryptionHelper.java`, `.../AES128CustomCipher.java`, `BLEUtils.java` (`minFmVersionAES128Encryption`, `createPaddedPayload`, `isFirmwareVersionAtLeast`), `BluetoothManager.java` (`decodeReceivedDeviceInfo`).

## 7. Komendy

### 7.1 Imię (FCE1BE76)
`[user, zapis?(1/0), ASCII imienia…, 0x00]`, długość max(len, 17) + 3. Dla ExactFit 5 apka wysyła `zapis = 0` dla użytkownika 0. Notyfikacja z FCE1BE76 jest sygnałem, żeby przejść do ustawienia zegara. [KOD] Dla samego odczytu pomiarów ten krok jest **opcjonalny** [WNIOSEK].

### 7.2 Zegar (6114AC81)
Zapis: `[miesiąc, dzień, rok_lo, rok_hi, godz, min, sek, 12h?]`, gdzie ostatni bajt według kodu apki to 1 dla formatu 12h i 0 dla 24h. [KOD] Odczyt ma **ten sam układ** (miesiąc, dzień, rok LE, …). **To nie jest układ znacznika czasu w rekordzie pomiaru** (§5: rok LE, miesiąc, dzień, …). [DIAG]

Bit 7 miesiąca w kodzie apki oznacza zegar nieustawiony (liczy od 2017-01-01 00:00). [KOD] Na egzemplarzu [DIAG] zegar fabryczny był `01 01 d0 07 01 30 00 03` → **2000-01-01 01:48:00, bez bitu 7**. Traktuj rok ≤ 2000 (albo bit 7) jako zegar nieustawiony i ustaw go przy połączeniu. Ostatni bajt przy stanie fabrycznym to `0x03` (nie tylko 0/1) — znaczenie [NIEZNANE].

HA odczytało `0a 0b ea07 0f 30 06 2f`, czyli 2026-10-11 15:48:06. [HA] Zapis na tym egzemplarzu: `0c 03 ea 07 10 00 05 00` status=0, odczyt identyczny → 2026-12-03 16:00:05. **Akceptacja zapisu potwierdzona [DIAG].**

### 7.3 Parowanie aplikacji (DEFFE5DE)
`[user (0/1), 0x00, h2, h1, h0]`, czyli hash 24-bitowy big-endian. Oficjalna apka losuje go jako CRC32 losowego UUID obcięty do 24 bitów (`& 0xFFFFFF`) i trzyma w bazie. Przy każdej synchronizacji wysyła ten sam hash. [KOD] Po zapisie apka od razu czyta liczniki 25775D68. [KOD] Czy urządzenie przyjmuje hash także poza trybem parowania: [NIEZNANE]. Na egzemplarzu [DIAG] **pobieranie pamięci zadziałało bez jakiegokolwiek zapisu na DEFFE5DE** (hashe w reklamie były zerowe). Parowania nie testowano. Tryb parowania to menu Bluetooth na urządzeniu; flaga 0x10/0x20 w reklamie pokazuje, czy jest aktywny.

### 7.4 Liczniki (25775D68)
`[liczba_użytkowników, max_rekordów_na_użytkownika, rekordy_A, rekordy_B]`, na fw 1.0.14 **4 bajty jawne**. HA: `02 3c 00 06` (A=0, B=6). [DIAG]: `02 3c 00 00` (pusto), `02 3c 02 00` (A=2, B=0, max 60). [KOD+HA+DIAG]

### 7.5 Pobranie historii
Dla i = 0..N−1: zapis `[user, i]` do D4A0C8C3, potem notyfikacja 991DEE0F w formacie §5. **Potwierdzone [DIAG] na fw 1.0.14, bez parowania:** po `00 00` przyszedł starszy rekord (~93 ms), po `00 01` nowszy (~84 ms). Pamięci nie kasowano. To jest **główna, działająca ścieżka synchronizacji** na tym egzemplarzu. Powiadomienie na żywo (`2DB34480`) nie zostało zaobserwowane.

Na końcu oficjalna apka **kasuje** pamięć zapisem `[user, 0, N]` do 2DF251D7. [KOD] Własna apka **nie może** kasować w ścieżce domyślnej. Przy kolejnej synchronizacji obowiązkowa jest deduplikacja (§9).

### 7.6 Błędy (BC305904)
Bajt 0 może przyjąć: 0 błąd pomiaru, 1 pompowanie, 2 wynik, 3 czas pompowania, **4 timeout** (apka odpowiada zapisem `01` do 53EBC2CE), 254 sprzęt, 255 brak kalibracji. [KOD] HA nie dostało nic przy błędzie, a odczyt dał „Read Not Permitted”. [HA]

## 8. Sekwencja (oficjalna apka, ExactFit 5)

```mermaid
sequenceDiagram
    participant A as Aplikacja
    participant M as BUA6350
    M-->>A: Reklama (usługa 56484AAE, mfr: model=3, flagi, hashA, hashB)
    A->>M: connectGatt(LE) + requestMtu(256) + discoverServices
    A->>M: CCCD=0x0001/0x0002 na wszystkich notify/indicate (bez 2A19)
    A->>M: read 2A24 (model), 2A26 (firmware) ... DIS
    Note over A: fw > 1.0.14 ⇒ AES-128 ECB
    A->>M: write FCE1BE76 [user,0,imię,0]
    M-->>A: notify FCE1BE76
    A->>M: write 6114AC81 [mies,dzień,rok LE,h,m,s,12h]
    A->>M: write DEFFE5DE [user,0,h2,h1,h0]
    A->>M: read 25775D68
    M-->>A: [nUsers,max,nA,nB]
    loop i = 0..n-1
        A->>M: write D4A0C8C3 [user,i]
        M-->>A: notify 991DEE0F (pakiet §5)
    end
    A->>M: write 2DF251D7 [user,0,n] (kasowanie, opcjonalne u Ciebie)
    Note over M: Na fw 1.0.14 [DIAG] historia działa bez parowania i bez kasowania;
    Note over M: notify 2DB34480 (na żywo) niezaobserwowany — zostaw CCCD, nie polegaj na nim
    M-->>A: notify 2DB34480 (pakiet §5) [KOD+HA; na tym egzemplarzu niepotwierdzone]
    M--xA: rozłączenie, GATT status 19, timeout krótki i zmienny [DIAG]
```

Pliki: `BleOperationService.java` (`onConnect`, `onSetTime`, `onReadyForPair`), `BluetoothManager.java` (`decodeReceivedBpmCharacterisitc`, `pairDevice`, `readNumberOfStoredReadings`, `prepareToGetTheHistoryData`, `deleteReadingsInRange`).

## 9. Przypadki brzegowe

- **Zegar nieustawiony:** bit 7 miesiąca w kodzie apki [KOD] **albo** rok ≤ 2000 nawet bez tego bitu [DIAG]. Czas rekordu może być wtedy względny. Odczytaj zegar (6114AC81) i telefon, policz `czas = teraz_telefon − (zegar_urządzenia − czas_rekordu)`. Najlepiej ustawić zegar przy pierwszym połączeniu (zapis potwierdzony).
- **Czas lokalny bez strefy:** zapisuj `LocalDateTime` i strefę telefonu z chwili synchronizacji.
- **Duplikaty** (gdy nie kasujesz): klucz = (adres MAC, user, rok-…-sek, sys, dia, puls).
- **Pakiet innego użytkownika** (bajt 16 ≠ wybrany): oficjalna apka go odrzuca. Ty możesz go zapisać pod drugim profilem.
- **Pomiar zakończony błędem** nie daje pakietu na 2DB34480. [HA]
- **Krótki pakiet** bez części pól (flagi): parser sprawdza długość.
- **Bateria**: w kodzie apki 0x80/0x81/0x82 to stan, nie procent. [DIAG] zwraca `00` — nie pokazuj procentu, kodowanie [NIEZNANE].
- **Rozłączenie (status 19) w trakcie albo po operacji**: nowa sesja, ponów od pierwszego brakującego indeksu; deduplikacja sprawia, że to nic nie kosztuje.

## 10. Porównanie z publicznymi źródłami

- **Gadgetbridge (BPW4500):** ta sama usługa 56484AAE i charakterystyka 2DB34480, pakiet 19 B LE. To się zgadza, bo apka używa jednego parsera dla modeli 1–3. GB nie pobiera historii („urządzenie wysyła zapisane pomiary przed końcem discovery”), co wygląda na zachowanie iCheck. W BUA6350 historia idzie przez D4A0C8C3/991DEE0F (z kodu).
- **HA (cedhuf):** potwierdza UUID, układ pakietu, liczniki, zegar, baterię i brak PIN-u. Nie zidentyfikowało komendy historii; ten dokument ją opisuje (§7.5), a [DIAG] ją potwierdza.
- **DIAG (ten egzemplarz, 2026-12-03):** potwierdza DIS, brak AES na 1.0.14, układ zegara i jego zapis, liczniki 4 B, pobieranie pamięci bez parowania, dwa konkretne rekordy 19 B, MTU 23, rozłączenie status 19. Precyzuje: bajty 5–6 nie są wiarygodnym MAP; zegar fabryczny to rok 2000 bez bitu 7; układ czasu w rekordzie ≠ układ CHAR zegara; bateria `00`. Potwierdza bit 0 = arytmia (symbol na ekranie przy rekordzie 0). Nie potwierdza pomiaru na żywo, parowania, kasowania ani kodowania baterii.
