---
name: android-ble-gatt
description: "Bezpieczny wzorzec Android BLE w Kotlinie (uprawnienia Android 8–16, skan, kolejka operacji GATT na korutynach, ponawianie po statusie 19/133, usługa pierwszoplanowa connectedDevice). Użyj przy kodzie Bluetooth w module app."
---

# Android BLE: wzorzec dla tego projektu

## Uprawnienia (minSdk 26, target 35)
```xml
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" android:maxSdkVersion="30" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" />
<uses-feature android:name="android.hardware.bluetooth_le" android:required="false" />
```
- Runtime: API 31+ → `BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT`; API 26–30 → `ACCESS_FINE_LOCATION` **i** włączona lokalizacja systemowa (inaczej skan pusty: napisz to w UI). Prośba dopiero po wyjaśnieniu użytkownikowi, po naciśnięciu „Synchronizuj”; odmowa nie psuje reszty aplikacji.
- Nie dodawaj `INTERNET`. Przed uruchomieniem skanu sprawdź, czy Bluetooth jest włączony i uprawnienia są.
- Adnotacja `@SuppressLint("MissingPermission")` tylko w klasach, które same sprawdzają uprawnienia przed użyciem.

## Skan
`ScanFilter` po usłudze `56484AAE-A8EB-4A97-AC19-A8EA6373E05A`, limit 60 s (`withTimeout`), zawsze `stopScan` w `awaitClose`. Android blokuje >5 startów skanu w 30 s. Urządzenie reklamuje się tylko włączone. Po pierwszej synchronizacji możesz łączyć po zapamiętanym adresie bez skanu (`getRemoteDevice`).

## GATT: zasady
- **Jedna operacja naraz** (Mutex + `CompletableDeferred` na wynik callbacku), timeout na każdą (typowo 10 s; connect 20 s; discovery 15 s).
- API 33+: `writeCharacteristic(c, value, type)` / `writeDescriptor(d, value)` zwracają kod; poniżej: stare `c.value = …` (gałąź `Build.VERSION.SDK_INT`). Callbacki odczytu/notify mają dwa warianty (API 33+ i starsze): zaimplementuj oba, jak w `docs/braun/diag-ble-tested/DiagGatt.kt`.
- Notify: `setCharacteristicNotification` + zapis CCCD `0x2902`. Przy oczekiwaniu na odpowiedź: **najpierw zacznij słuchać** (`async(start = UNDISPATCHED)`), potem wyślij żądanie.
- Pauzy ~100–300 ms między operacjami są OK (apka producenta też je robi).
- `connectGatt(context, false, cb, TRANSPORT_LE)`; błąd 133 → `close()` i ponów (3 próby, 5 s przerwy). Zawsze `gatt.close()` po rozłączeniu (wyciek zasobów to częsty bug).
- Status **19** (REMOTE_USER_TERMINATED) to normalne zachowanie tego ciśnieniomierza: sesja ma być krótka, a import idempotentny. Ponów całą sesję (limit prób, np. 3, z odstępem), nie wchodź w pętlę nieskończoną.
- **Twarda blokada zapisów** (`WriteBlocklist` jak w `DiagGatt.kt`) wywoływana w jednym miejscu, przez które idą wszystkie zapisy. Dodaj test jednostkowy listy w `core` (UUID jako stałe tekstowe), jeśli to możliwe.
- Nie loguj wartości ciśnienia, pełnego MAC ani surowych bajtów w wersji release.

## Usługa pierwszoplanowa (faza 3)
`foregroundServiceType="connectedDevice"`, wymaga uprawnień `FOREGROUND_SERVICE_CONNECTED_DEVICE` i (API 34+) wcześniej przyznanego `BLUETOOTH_CONNECT`. Startuj ją z widocznej aktywności (ograniczenia startu FGS z tła od Androida 12/14). Powiadomienie: `VISIBILITY_PRIVATE`, bez wartości pomiaru na zablokowanym ekranie. Zatrzymaj usługę zaraz po zakończeniu sesji.

## Testowanie
Logika (parser, orkiestracja kroków jako czysta funkcja stanu, deduplikacja) w `:core` z testami JVM. Sam GATT sprawdza się tylko na telefonie: opisz scenariusze w README („Do sprawdzenia na telefonie”): Bluetooth wyłączony, odmowa uprawnień, urządzenie wyłączone, rozłączenie w trakcie, druga synchronizacja bez nowych pomiarów (same duplikaty), Android 11− z lokalizacją, Realme/Xiaomi (oszczędzanie baterii).
