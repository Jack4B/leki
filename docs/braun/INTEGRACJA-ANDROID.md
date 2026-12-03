# Integracja Braun ExactFit 5 Connect (BUA6350) z własną aplikacją Android (Kotlin)

Protokół jest opisany w `PROTOKOL-BUA6350.md`, a gotowy kod leży w `kotlin/`. Pakiet `com.example.braunbp` zmień na swój.

## 1. Pliki do skopiowania

| Plik | Rola |
|---|---|
| `kotlin/src/main/kotlin/com/example/braunbp/BpMeasurementParser.kt` | UUID-y, parser pomiaru, liczników, zegara i reklamy, AES, budowanie komend. Czysty Kotlin, testowalny na JVM |
| `kotlin/src/main/kotlin/com/example/braunbp/BraunBpClient.kt` | `BraunBpScanner` (skan jako `Flow`) i `BraunBpSession` (GATT na korutynach: kolejka operacji, notyfikacje, historia) |
| `kotlin/src/test/kotlin/com/example/braunbp/BpMeasurementParserTest.kt` | 12 testów jednostkowych (wszystkie przechodzą) |

Zależności Gradle (moduł app):
```kotlin
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
testImplementation(kotlin("test"))
// opcjonalnie Room:
implementation("androidx.room:room-runtime:2.7.1"); implementation("androidx.room:room-ktx:2.7.1")
ksp("androidx.room:room-compiler:2.7.1")
```
Parser używa `java.time`. Przy minSdk ≥ 26 nie trzeba desugaringu. Ty masz minSdk 28, więc wszystko działa.

## 2. Uprawnienia (AndroidManifest.xml)

```xml
<!-- Android 12+ (API 31+) -->
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<!-- Android 11 i starsze -->
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />
<uses-feature android:name="android.hardware.bluetooth_le" android:required="true" />
```
- W runtime na API 31+ poproś o `BLUETOOTH_SCAN` i `BLUETOOTH_CONNECT`, a na API 28–30 o `ACCESS_FINE_LOCATION`. Na starszych wersjach musi być też włączona lokalizacja w systemie, inaczej skan nic nie zwróci.
- Flaga `neverForLocation` jest tu w porządku, bo filtrujemy po UUID usługi. Uwaga: przy tej fladze Android może odfiltrować część beaconów, ale to nas nie dotyczy.
- Do synchronizacji w tle potrzebujesz `FOREGROUND_SERVICE` i `FOREGROUND_SERVICE_CONNECTED_DEVICE` (API 34+) oraz usługi z `foregroundServiceType="connectedDevice"`.

## 3. Skan

```kotlin
val found = BraunBpScanner(context).scan()
    .filter { it.adv?.modelCode == 3 || it.name?.startsWith("BUA") == true }
    .first()                       // pierwszy BUA6350 w zasięgu
```
- Filtr skanu to usługa `56484AAE-…-A8EA6373E05A`. Urządzenie reklamuje się, gdy włączysz je do pomiaru.
- Ogranicz skan czasem, np. `withTimeout(60_000)` jak oficjalna apka. Android blokuje aplikację, która uruchamia więcej niż 5 skanów w ciągu 30 s.
- `found.adv?.isPairingMode` mówi, czy urządzenie jest w menu parowania (slot A albo B).
- Zapamiętaj `found.device.address`. Następnym razem możesz połączyć się bez skanu przez `adapter.getRemoteDevice(addr)`, ale urządzenie musi być włączone.

## 4. Połączenie i gotowość

```kotlin
val s = BraunBpSession.connect(context, found.device)  // 3 próby, 5 s przerwy (status 133)
s.awaitReady()   // MTU 256 → discovery → CCCD (0x2902) na wszystkich notify → odczyt DIS (model/firmware)
Log.i("BP", "model=${s.modelNumber} fw=${s.firmwareRevision} aes=${s.aes != null}")
```
- `awaitReady()` sam włącza notyfikacje (zapis 0x0001 lub 0x0002 do CCCD 0x2902) dla każdej charakterystyki notify/indicate oprócz baterii, tak jak oficjalna apka. Operacje GATT idą pojedynczo, bo Android nie obsługuje równoległych.
- Szyfrowanie (`s.aes`) włącza się samo, gdy model to BUA6350 i firmware jest **nowszy niż 1.0.14**.

## 5. Bonding / PIN

- Według kodu oficjalnej aplikacji i testów HA **BUA6350 nie wymaga bondingu BLE ani PIN-u**. Aplikacja nigdy nie wywołuje `createBond()`.
- Jeśli Twój egzemplarz mimo to wyśle Security Request, Android pokaże **systemowe** okno z PIN-em lub potwierdzeniem. Wpisz PIN z wyświetlacza i nic więcej nie trzeba programować. Jeśli wolisz wywołać to sam, użyj `device.createBond()` przed `connect` i poczekaj na `ACTION_BOND_STATE_CHANGED` = `BOND_BONDED`.
- „Parowanie” Brauna to zapis 24-bitowego hasha telefonu do slotu A lub B na urządzeniu (patrz §6). Dzięki temu urządzenie wie, który telefon synchronizuje którego użytkownika.

## 6. Handshake i odczyt

### Wariant A: tylko pomiary na żywo (najprostszy, potwierdzony przez HA)
```kotlin
scope.launch {
    s.liveMeasurements.collect { m -> repo.save(m, s) }   // przyjdzie ok. 40–60 s po włączeniu
}
s.state.first { it == BraunBpSession.State.DISCONNECTED }   // urządzenie samo się rozłącza ~60 s po pomiarze
```

### Wariant B: historia z pamięci (z kodu apki, do weryfikacji na Twoim urządzeniu)
```kotlin
val prefs = context.getSharedPreferences("braun", 0)
val hash = prefs.getLong("hash", 0).takeIf { it != 0L }
    ?: BraunCommands.newPairingHash().also { prefs.edit().putLong("hash", it).apply() }

// 1) Pierwszy raz: włącz na ciśnieniomierzu menu parowania Bluetooth dla użytkownika A/B,
//    potem: s.pair(userIndex = 0, hash24 = hash)
// 2) Kolejne razy: znajdź swój slot po reklamie
val user = found.adv?.userIndexFor(hash) ?: 0

runCatching { s.setClock() }                        // opcjonalnie: ustaw zegar (czas lokalny telefonu)
val history = s.downloadHistory(user, pairingHash = hash, deleteAfter = false)
history.forEach { repo.save(it, s) }
s.close()
```
- `deleteAfter = false` jest ustawione domyślnie, bo oficjalna apka **kasuje** pamięć po pobraniu. Zostawiając pamięć, nie stracisz danych, jeśli Twoja apka ma błąd. W zamian musisz deduplikować (§7).
- Nie zapisuj do `598040AF` (reset fabryczny) ani do usług OAD (`F000FFC0…`, `D874AEA1…`, `BDF86A20…`), bo to aktualizacja firmware.

## 7. Zapis (Room)

```kotlin
@Entity(tableName = "bp", indices = [Index(value = ["deviceAddr","user","measuredAt","sys","dia","pulse"], unique = true)])
data class BpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceAddr: String,
    val user: Int,               // 0 = A, 1 = B
    val measuredAt: String,      // LocalDateTime.toString() z urządzenia
    val zoneId: String,          // strefa telefonu w chwili synchronizacji
    val sys: Double, val dia: Double, val map: Double, val pulse: Double?,
    val unit: String,
    val statusRaw: Int?,         // surowe bity, interpretację można zmienić później
    val clockNotSet: Boolean,
    val rawHex: String,          // surowy pakiet, przydatny do debugowania
)
@Dao interface BpDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(e: BpEntity): Long
    @Query("SELECT * FROM bp ORDER BY measuredAt DESC") fun all(): kotlinx.coroutines.flow.Flow<List<BpEntity>>
}
```
- Unikalny indeks i `IGNORE` dają deduplikację przy wariancie B bez kasowania pamięci.
- Gdy `clockNotSet == true`, przelicz czas: odczytaj `s.readClock()` i policz `teraz − (zegarUrządzenia − czasRekordu)`. Potem ustaw zegar przez `s.setClock()`.
- Opcjonalnie eksportuj do Health Connect jako `BloodPressureRecord` i `HeartRateRecord`.

## 8. Retry i timeouty (wartości z oficjalnej apki w nawiasach)

| Krok | Timeout | Retry |
|---|---|---|
| Skan | 60 s (60 s) | po 5 s (5 s) |
| `connectGatt` | 20 s | 3× co 5 s; typowy błąd to status 133 |
| Każda operacja GATT | 10 s | rzuca `BraunBleException` |
| Discovery | 15 s | |
| Przerwy między krokami | 200 ms (200–500 ms) | |
| Rekord historii | 5 s | 3× na rekord |

- Przy rozłączeniu w trakcie historii uruchom ją ponownie. Deduplikacja w Room sprawia, że to nic nie kosztuje.
- Po `DISCONNECTED` nie używaj starej sesji, tylko utwórz nową przez `connect`.

## 9. Testowanie na prawdziwym urządzeniu

### 9.1 nRF Connect (bez kodu)
1. Włącz ciśnieniomierz i w nRF Connect wejdź w **Scanner**. Sprawdź, czy widać `BUA6350` z UUID `56484aae-…` i dane producenta (zapisz bajty).
2. **Connect**, potem **Device Information**. Zapisz Firmware Revision. Jeśli wersja jest nowsza niż 1.0.14, dane będą szyfrowane.
3. W usłudze `56484aae` włącz notyfikacje (potrójna strzałka) na `2db34480` i wykonaj pomiar. Pakiet powinien mieć 19 B i zaczynać się od `1E`.
4. W usłudze `bb647f01` włącz notyfikacje na `991dee0f`. Odczytaj `25775d68`, a potem zapisz do `d4a0c8c3` wartość `00 00` (użytkownik A, rekord 0) jako *Request* (z odpowiedzią). Sprawdź, czy przyszła notyfikacja na `991dee0f`. Jeśli nie, najpierw zapisz hash do `deffe5de` (`00 00 12 34 56`) w trybie parowania i spróbuj ponownie.
5. Zrób zrzuty ekranu albo eksport logu i porównaj bajty z §5 protokołu.

### 9.2 HCI snoop log (ruch oficjalnej apki)
1. Ustawienia → Opcje programisty → **Włącz dziennik HCI Bluetooth** (Bluetooth HCI snoop log). Potem wyłącz i włącz Bluetooth.
2. Sparuj i zsynchronizuj w Braun Healthy Heart, z pomiarem i historią.
3. `adb bugreport bug.zip`. W archiwum: `FS/data/misc/bluetooth/logs/btsnoop_hci.log` (albo `btsnooz` w `bugreport-*.txt`, rozpakuj skryptem `btsnooz.py`).
4. Wireshark z filtrem `btatt`. Kolejność zapisów powinna odpowiadać diagramowi w §8 protokołu: `fce1be76`, `6114ac81`, `deffe5de`, odczyt `25775d68`, `d4a0c8c3` i `991dee0f` w pętli, na końcu `2df251d7`.
5. Pozycje [WNIOSEK] i [NIEZNANE] do potwierdzenia: czy `deffe5de` działa poza trybem parowania, bit statusu dla arytmii, format odpowiedzi `6114ac81` po zapisie, czy w ogóle pojawia się prośba o PIN.

### 9.3 Testy jednostkowe
`./gradlew test`. Test zawiera bajty z publicznego zrzutu BUA6350 (repozytorium HA), wektor NIST dla AES i przypadki syntetyczne, każdy opisany w komentarzu. Kiedy złapiesz własne pakiety, dopisz je jako kolejne przypadki.
