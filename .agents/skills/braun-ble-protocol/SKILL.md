---
name: braun-ble-protocol
description: "Fakty o protokole BLE ciśnieniomierza Braun ExactFit 5 Connect (BUA6350, firmware 1.0.14): UUID-y, format rekordu 19 B, zegar, liczniki, pobranie pamięci, wektory testowe. Użyj przy pisaniu parsera, sesji GATT, importu pomiarów lub testów dotyczących Brauna."
---

# Protokół BUA6350 (potwierdzony na sprzęcie, fw 1.0.14/A01.003)

Pełny opis: `docs/braun/PROTOKOL-BUA6350.md`. Handoff z decyzjami: `docs/braun/konspektBraun.md`. Referencyjny parser i testy: `docs/braun/kotlin-reference/` (22 testy, zielone, wektory syntetyczne). **Sesję GATT sprawdzoną na prawdziwym urządzeniu** masz w `docs/braun/diag-ble-tested/` (`DiagGatt.kt`: kolejka operacji, blokada zapisów; `DiagViewModel.kt`: kolejność kroków). Nie kopiuj kodu aplikacji Braun; ten protokół odtworzono samodzielnie.

## Ścieżka synchronizacji (jedyna wymagana w v1)
1. Połącz `TRANSPORT_LE`, discovery (7 usług). Brak PIN-u i bondingu. MTU zostaje 23 (rekord 19 B się mieści; `requestMtu` opcjonalne, nie czekaj na nie).
2. CCCD (`01 00`) na notify `991DEE0F-75C1-4C7C-93ED-78FEF7F8E6DB`.
3. Opcjonalnie ustaw zegar (`6114AC81-2A71-4ACC-ADA5-555B63E8C5E1`), zwłaszcza gdy `looksUnset` (rok ≤ 2000 albo bit 7 miesiąca).
4. Odczyt liczników `25775D68-EB3F-4EE5-961A-5312516CB0CA` (4 B jawnie): `[liczbaUserów, max=0x3c, A, B]`.
5. Dla `i in 0 until A`: zapis `D4A0C8C3-6387-4ACA-BFAB-21AC412E5BE8` = `[user, i]`; w ~100 ms NOTIFY 19 B na `991DEE0F`. Indeks 0 = najstarszy. Słuchaj **zanim** wyślesz żądanie. Timeout 5 s, 3 próby na rekord.
6. Rozłącz. **Nie** zapisuj do kasowania/resetu/OAD.

Łącze samo pada (GATT status 19) po ~10–60 s: zaplanuj krótką sesję i ponowienie. Deduplikacja jest obowiązkowa, bo pamięci nie kasujemy.

## Rekord 19 B (little-endian)
| bajty | znaczenie |
|---|---|
| 0 | flagi (typowo `0x1E`; bit 0 = kPa) |
| 1–2 / 3–4 | SYS / DIA |
| 5–6 | **nie MAP**, zachowaj tylko surowo (bywa 0 albo 1) |
| 7–8 rok LE, 9 mies, 10 dzień, 11 godz, 12 min, 13 sek | czas rekordu |
| 14–15 | puls |
| 16 | użytkownik (0 = A, 1 = B) |
| 17–18 | status; **bit 0 = nieregularny rytm serca** (potwierdzone ikoną na wyświetlaczu) |

## Dwa układy czasu (częsty błąd)
- Rekord: `[rok LE, miesiąc, dzień, godz, min, sek]`.
- Charakterystyka zegara: `[miesiąc, dzień, rok LE, godz, min, sek, flaga]`. Fabryczny `01 01 d0 07 01 30 00 03` = 2000-01-01 01:48:00 (nieustawiony).

## Pozostałe UUID-y
Usługa pomiaru `56484AAE-A8EB-4A97-AC19-A8EA6373E05A` (filtr skanu; reklama: manufacturer id `0x0203`, model 3). Usługa sterowania `BB647F01-D352-48DE-9015-D055B1355D7B`. Pomiar na żywo `2DB34480…` (w logach brak pakietów: zbieraj jeśli przyjdą, nie opieraj na tym nic). Mankiet `77AB1C51…`, kody błędów `BC305904…`: ignoruj w v1. Parowanie `DEFFE5DE…` (nie wymagane w v1).

## Czego NIE wolno
Patrz rule `braun-bezpieczenstwo` (reset `598040AF`, OAD `F000FFC*`, kasowanie `2DF251D7`, zdalny start `53EBC2CE`, MAP z bajtów 5–6). AES włączaj tylko dla firmware **ściśle nowszego** niż 1.0.14 (`requiresAes`); niesprawdzone na sprzęcie, na 1.0.14 liczniki są jawne.

## Wektory testowe
Użyj wektorów z `docs/braun/kotlin-reference/test/BpMeasurementParserTest.kt` (syntetyczne, daty 2030, plus publiczny zrzut z cedhuf/ha-braun-ble). **Nie wklejaj do repo prawdziwych rekordów, adresu MAC ani numeru seryjnego z `docs/braun/konspektBraun.md` czy `docs/braun/logs/`.**
