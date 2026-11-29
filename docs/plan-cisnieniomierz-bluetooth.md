# Konspekt: pomiary z ciśnieniomierza przez Bluetooth

Stan: konspekt (nic nie jest jeszcze zrobione). Przykładowe urządzenie: ciśnieniomierz naramienny z Bluetooth (np. Braun ExactFit 5 Connect, BUA6350). Wszystkie dane w przykładach i testach mają być zmyślone.

## Cel

Pomiar z ciśnieniomierza trafia do zakładki Ciśnienie bez przepisywania: skurczowe, rozkurczowe, tętno, data i godzina, ewentualnie znacznik nieregularnego rytmu. Osoba widzi pomiary przed zapisem i decyduje, które wpisać.

## Zasady, których integracja nie może złamać

- **Bez internetu.** Bluetooth Low Energy działa lokalnie między telefonem a ciśnieniomierzem; uprawnienie INTERNET nadal nie istnieje (sprawdza CI). Żadnych kont, chmury producenta ani zewnętrznych bibliotek z siecią.
- **Bez obchodzenia zabezpieczeń producenta.** Integrujemy tylko standard Bluetooth SIG (Blood Pressure Profile). Jeśli urządzenie używa własnego, zamkniętego protokołu, nie odtwarzamy go (inżynieria wsteczna, ryzyko prawne i błędnych odczytów); zostaje ścieżka zastępcza (niżej).
- **Aplikacja zapisuje, nie ocenia.** Oznaczenia progów jak dotąd; znacznik nieregularnego rytmu z urządzenia pokazujemy jako informację „urządzenie zgłosiło”, bez diagnozy.
- **Logika w `core` z testami**, w `app` tylko Bluetooth i UI. Format kopii v3: nowe pola z wartościami domyślnymi w `Backup.normalize()`.

## Krok 0: sprawdzenie urządzenia (rozstrzyga, czy integracja jest możliwa)

Publiczne materiały o BUA6350 (karty produktu, instrukcja, dokumenty FCC) mówią tylko, że łączy się z aplikacją producenta przez Bluetooth; **nie podają, czy używa standardowej usługi ciśnienia**. Sprawdzenie zajmuje kilka minut po zakupie:

1. Zainstaluj darmową aplikację do podglądu BLE (np. nRF Connect), nie paruj ciśnieniomierza z aplikacją producenta.
2. Zrób pomiar; po nim urządzenie zwykle nadaje przez chwilę. Wyszukaj je w skanerze i połącz się.
3. Szukaj usługi **Blood Pressure (0x1810)** z charakterystyką **Blood Pressure Measurement (0x2A35)**. Dodatkowo przydatne: Device Information (0x180A), Current Time (0x1805) lub Date Time (0x2A08).
4. Zrób zrzut listy usług (bez danych osobowych) i podeślij.

Wynik:
- **Jest 0x1810/0x2A35** → pełna integracja (etapy 1–4).
- **Tylko nieznane usługi 128-bitowe** → protokół własny producenta: integracji Bluetooth nie robimy, zostaje ścieżka zastępcza.

Jeśli zakup nie jest jeszcze przesądzony, warto wybrać model, którego producent deklaruje zgodność ze standardowym Blood Pressure Profile (np. certyfikat Continua lub opis usługi 0x1810 w dokumentacji); przed zakupem warto to potwierdzić w specyfikacji.

## Wybór urządzenia (research, listopad 2026)

Kryteria: ramię (nie nadgarstek), standardowa usługa Bluetooth 0x1810/0x2A35 (bez aplikacji i konta producenta), walidacja kliniczna, dostępność w Polsce. Źródła to dokumentacja producentów, listy zgodności niezależnych aplikacji i baza Medaval; zgodność ze standardem i tak potwierdza krok 0.

| Model | Standard 0x1810 | Walidacja | Uwagi |
|---|---|---|---|
| **Beurer BM 81 easyLock** | tak (lista zgodnych urządzeń BloodPressureDB; aplikacja Health Devices testowana na BM 81) | pieczęć Deutsche Hochdruckliga (wg producenta i sprzedawców) | 2 użytkowników × 120 pomiarów; parowanie kodem 6 cyfr; każdy pomiar wysyłany **raz** (aplikacja musi czekać na transmisję po pomiarze). **Pierwszy wybór.** |
| A&D UA-651BLE | certyfikat Continua (standard medyczny), usługa 0x1810 do potwierdzenia | rodzina UA-651 dobrze zwalidowana (ESH-IP 2010, Medaval 5★); wersja BLE przez równoważność | słabiej dostępny w Polsce |
| Beurer BM 54 | tak (BloodPressureDB, projekt open source) | brak potwierdzenia | tańszy; mieszane opinie (problem z połączeniem na jednym z telefonów Samsung) |
| Braun ExactFit 5 Connect (BUA6350) | **nieznane** (brak na listach zgodności) | brak niezależnego potwierdzenia | ryzyko protokołu własnego |
| Omron (Evolv, M7 itp.), Withings, Medisana MTX connect, Beurer BM 95 | **nie** (protokół własny lub chmura) | — | integracja tylko przez inżynierię wsteczną: odrzucamy |

## Ścieżka zastępcza (działa z każdym ciśnieniomierzem)

**Odczyt wyświetlacza ze zdjęcia** (OCR, już używany w Badaniach): zdjęcie ekranu ciśnieniomierza → trzy duże liczby (SYS, DIA, PUL) → podgląd do sprawdzenia → zapis. Bez Bluetooth, bez uprawnień. Wyświetlacze 7-segmentowe są dla OCR trudniejsze niż druk, więc wynik zawsze do potwierdzenia, a pola są wstępnie wypełnione w zwykłym formularzu pomiaru.

## Etap 1: logika w `core` (bez Androida)

- `BleBp.parse(bytes: ByteArray): BleBpReading?`: dekodowanie charakterystyki 0x2A35 według specyfikacji Bluetooth SIG:
  - bajt flag: jednostka (mmHg / kPa → przeliczenie na mmHg), obecność znacznika czasu, tętna, identyfikatora użytkownika, statusu pomiaru;
  - wartości w formacie IEEE-11073 **SFLOAT** (16 bitów: wykładnik 4 bity, mantysa 12 bitów; wartości specjalne NaN, NRes, +/−INF odrzucane);
  - znacznik czasu (rok, miesiąc, dzień, godzina, minuta, sekunda);
  - status: ruch ciała, źle założony mankiet, **nieregularny rytm**, zakres tętna, pozycja.
- Walidacja tymi samymi zakresami co formularz (skurczowe 60–260, rozkurczowe 30–160, tętno 20–250, skurczowe > rozkurczowe); odczyt poza zakresem trafia do podglądu z ostrzeżeniem, nie do zapisu automatycznego.
- `BleBp.toBp(...)`: zamiana na `Bp` z porą (rano/wieczór/inne jak w formularzu) i notatką z urządzenia.
- **Duplikaty:** urządzenia zwykle wysyłają całą pamięć po każdym połączeniu (BUA6350: 2 użytkowników po 60 pomiarów). Pomiar jest duplikatem, gdy istnieje wpis z tą samą datą i godziną (±2 min) i tymi samymi wartościami. Test na ponowne wysłanie tej samej pamięci.
- **Zegar urządzenia:** jeśli rozbieżność z zegarem telefonu > 10 min albo brak znacznika czasu, podgląd pokazuje ostrzeżenie i proponuje czas odbioru; jeśli urządzenie ma zapisywalny Current Time, aplikacja może je zsynchronizować.
- **Użytkownik w urządzeniu → osoba w aplikacji:** mapowanie „użytkownik 1 → Jan, użytkownik 2 → Ola” w ustawieniach urządzenia (osobno dla każdej osoby aplikacji).
- Model i kopia: `Bp` dostaje opcjonalne pola `src` (np. `"ble"`, domyślnie puste = ręcznie) i `flags` (np. nieregularny rytm, ruch, mankiet), zapisywane tylko gdy niepuste. Stare kopie wczytują się bez zmian (fixtures).
- Testy (`BleBpTest`): ramki zbudowane ręcznie według specyfikacji (z i bez czasu, tętna, użytkownika, w kPa, wartości specjalne SFLOAT, ucięta ramka), duplikaty, mapowanie użytkowników, zgodność kopii.

## Etap 2: Bluetooth w `app`

- **Uprawnienia** (tylko na czas parowania i pobierania, z wyjaśnieniem przed prośbą):
  - Android 12+: `BLUETOOTH_SCAN` (z `neverForLocation`) i `BLUETOOTH_CONNECT`;
  - Android 8–11: `BLUETOOTH`, `BLUETOOTH_ADMIN` i `ACCESS_FINE_LOCATION` (wymóg systemu do skanowania; lokalizacji nie używamy);
  - `uses-feature android.hardware.bluetooth_le required=false` (aplikacja działa bez Bluetooth).
- **Parowanie:** skanowanie z filtrem usługi 0x1810, lista znalezionych urządzeń, wybór, powiązanie (bonding; wiele ciśnieniomierzy wymaga go przed wysłaniem danych). Zapamiętujemy adres urządzenia i nazwę w ustawieniach (nie w raportach).
- **Pobieranie:** połączenie GATT → włączenie wskazań (indications) na 0x2A35 → odbiór ramek do zakończenia transmisji lub limitu czasu → rozłączenie. Wszystko w `ViewModel`/korutynie z limitem czasu; bez stałego połączenia w tle.
- **Tylko na żądanie** (przycisk), bez usługi w tle: prostsze, oszczędne dla baterii i odporne na ograniczenia Realme/Oppo/Xiaomi. Na później: `CompanionDeviceManager` do automatycznego pobierania po zbliżeniu urządzenia.
- **Konflikt z aplikacją producenta:** ciśnieniomierz może być powiązany tylko z jednym telefonem lub aplikacją naraz; w instrukcji opisujemy, że do naszej aplikacji parujemy bez aplikacji producenta (albo zdejmujemy jej powiązanie).

## Etap 3: interfejs

- **Ustawienia → Urządzenia:** „Dodaj ciśnieniomierz”, stan (sparowany, ostatnie pobranie), mapowanie użytkowników urządzenia na osoby, „Usuń urządzenie”.
- **Ciśnienie:** przycisk „Pobierz z ciśnieniomierza” obok „Dodaj pomiar” (tylko gdy urządzenie jest sparowane).
- **Podgląd przed zapisem:** lista odebranych pomiarów z polami wyboru; duplikaty wyszarzone i domyślnie odznaczone; ostrzeżenia (zegar urządzenia, poza zakresem, ruch, mankiet); znacznik „urządzenie zgłosiło nieregularny rytm” jako informacja. „Zapisz zaznaczone (N)” z „Cofnij”.
- **Na liście pomiarów:** mała ikona Bluetooth przy pomiarach z urządzenia; edycja jak przy ręcznych.
- **Raporty:** w raporcie dla lekarza przy pomiarze z urządzenia znacznik źródła (opcjonalnie) i informacja o nieregularnym rytmie zgłoszonym przez urządzenie; w tekście dla AI to samo jako dane, z zastrzeżeniem, że to komunikat urządzenia, a nie rozpoznanie.

## Etap 4: dokumentacja i testy na telefonie

- README (funkcja, uprawnienia, prywatność: Bluetooth lokalnie, bez internetu), CHANGELOG, wersja.
- Do sprawdzenia na telefonie: parowanie i ponowne połączenie, pobranie pamięci (2 użytkowników), duplikaty po ponownym pobraniu, zegar urządzenia, Android 12+ i starszy, Realme/Xiaomi (oszczędzanie baterii), odmowa uprawnień, wyłączony Bluetooth, TalkBack.

## Ryzyka i otwarte pytania

- **Główne ryzyko:** protokół własny producenta zamiast standardu (rozstrzyga krok 0). Wtedy tylko ścieżka zastępcza.
- Różne interpretacje standardu przez producentów (np. brak znacznika czasu, wysyłanie tylko ostatniego pomiaru, dane tylko kilka sekund po pomiarze).
- Powiązanie urządzenia z jednym telefonem lub aplikacją naraz.
- Uprawnienie lokalizacji na starszych Androidach (wymóg systemu) może budzić wątpliwości: wyjaśnienie w interfejsie i README.
- Rozmiar zmian: Bluetooth to nowa część aplikacji z kodem zależnym od wersji Androida; bez nowych zależności zewnętrznych (API systemowe wystarcza).

## Szacunek kolejności

1. Krok 0 (po zakupie, kilka minut).
2. Etap 1 (`core`, parser i testy) niezależnie od wyniku kroku 0 można zacząć od specyfikacji.
3. Etapy 2–3 po potwierdzeniu 0x1810.
4. Ścieżka zastępcza (OCR wyświetlacza) jako osobna, mniejsza zmiana, przydatna niezależnie od urządzenia.
