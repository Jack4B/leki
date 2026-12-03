# UX: skromne odświeżenie interfejsu Asystenta leków

Makiety (390 × 844 px, 2×): `docs/ux/makiety/`. Źródło HTML: `docs/ux/makiety.html`. Dane na makietach są zmyślone (Jan Testowy, daty 2030, Lek A/B/C).

To nie jest nowa marka. Zostaje paleta „Calm Clinical Sage” z 0.17.0-preview (`Theme.kt`). Celem jest czytelność (także dla starszych osób), mniej stuknięć przy codziennych czynnościach i wpięcie przepływu Braun, bez ruszania modelu danych.

Wdrożenie dopiero po działającej warstwie BLE (kamień M-UX w `docs/braun/PROMPT-ANTIGRAVITY.md`). Zmiany ekran po ekranie, funkcje zostają, `AppState` i kopia v3 bez zmian semantyki.

---

## 1. Problemy w obecnym UI (przegląd `app/.../ui`, stan 0.17.0)

Ekrany: `MainActivity.kt` (szkielet, dolny pasek, nagłówek), `MedsScreen.kt` (plan dnia i lista leków), `BpScreen.kt`, `ReportScreen.kt`, `SettingsScreen.kt` (już ma hub z podstronami), `Components.kt`, `Theme.kt`.

| Problem | Gdzie | Skutek |
|---|---|---|
| Ciało 15 sp, etykiety 11–12,5 sp | `Theme.kt`, `Hint` | za drobno przy większej czcionce systemowej i na wąskim ekranie |
| `FitText` zmniejsza napis nawet do 11 sp | `Components.kt`, przyciski, pasek | „Weź porę”, podpisy zakładek stają się nieczytelne |
| Przełącznik osoby `widthIn(max = 150.dp)` | `MainActivity.kt` | długie imię ściska tytuł (częściowo poprawione w 0.17, nadal ciasno) |
| Plan dnia: podsumowanie, pasek dni, woda, zapasy, kilka CTA naraz | `MedsScreen.kt` | hierarchia rozmyta; „Weź porę” nie zawsze jest oczywistym pierwszym gestem |
| Lista leków schowana za „Wszystkie leki” | `MedsScreen.kt` / nawigacja wewnętrzna | dodatkowe stuknięcie codziennej edycji zapasu |
| Ciśnienie: formularz i wykres konkurują, brak miejsca na synchronizację | `BpScreen.kt` | po dodaniu Brauna ekran się zapcha, jeśli tylko dopiszemy przycisk |
| Raport: dwa tryby i dużo wyborów na jednym widoku | `ReportScreen.kt` | trudno zacząć od „przygotuj PDF” |
| Ustawienia są już podzielone na strony — dobrze | `SettingsScreen.kt` | zostaw hub; dopracuj typografię i opisy |
| Cele 48 dp są w przyciskach i `IconAction`, ale nie wszędzie (małe `small = true`, segmenty) | `Components.kt` | ryzyko pudłowania |
| Kontrast akcentu `#0B6E59` na bieli jest dobry (~7:1); `ink3` `#5A6D65` na `#F3F6F4` jest na granicy 4,5:1 | `Theme.kt` | podpowiedzi mogą być za blade — nie osłabiaj `ink3` |

Co zostaje: brak internetu, motywy jasny/ciemny, TalkBack (role, nagłówki), pasek 4 zakładek + koło zębate, istniejące progi i ostrzeżenia 180/110, formularz ręczny i widżet ciśnienia, wariant `obok`.

---

## 2. Tokeny (mapowanie do `Theme.kt` / `Palette`)

Nie wymyślaj nowej palety. Ewentualne korekty to typografia i rytm, nie kolory.

| Token | Jasny | Ciemny | Użycie |
|---|---|---|---|
| `bg` | `#F3F6F4` | `#0B1210` | tło ekranu |
| `surface` | `#FFFFFF` | `#131E1A` | karty |
| `sunken` | `#E7EEEA` | `#1B2924` | wklęsłe tła, segmenty |
| `ink` | `#111E19` | `#E8F0EC` | tytuły, wartości |
| `ink2` | `#3E524A` | `#B5C5BD` | treść |
| `ink3` | `#5A6D65` | `#8EA199` | podpowiedzi (nie schodź poniżej ~4,5:1) |
| `line` | `#DCE5DF` | `#23332E` | obramowania 1 dp |
| `accent` | `#0B6E59` | `#4CC9AB` | CTA, zakładka aktywna |
| `accentSoft` | `#DAEEE6` | `#16352D` | tonalne przyciski, kapsuła osoby |
| `warn` / `warnBg` | `#8A5200` / `#FDF2DF` | jak w `Theme.kt` | zapas, nieregularny rytm (nie jako diagnoza) |
| `danger` | `#B3261E` | `#F48982` | ≥180/110, błędy |

**Typografia (propozycja, nie zmniejszaj względem tego):**
- Ciało: 16 sp / interlinia 24 (dziś 15/21).
- Tytuł ekranu: 22–23 sp, SemiBold/Bold.
- Wartość ciśnienia (bohater): 36–40 sp, `tnum`, SemiBold.
- Wiersz listy SYS/DIA: 18–20 sp, `tnum`.
- Podpowiedź: 14 sp (nie 12,5). Zakaz `FitText` poniżej 13 sp na przyciskach głównych.
- Krój: systemowy bezszeryfowy (makiety używają Source Sans 3 tylko jako podgląd; w aplikacji nie dodawaj zależności fontu bez uzasadnienia).

**Siatka:** 4/8 dp. Karta `20–22` dp promienia (jak `CardShape`). Odstęp sekcji 12–16 dp. Krawędzie ekranu 16 dp. Cel dotyku **≥ 48 × 48 dp**. Dolny pasek i nagłówek uwzględniają bezpieczne strefy.

**Komponenty:**
- Jeden główny CTA na widok (`btn` wypełniony). Drugi — tonalny.
- Wiersz listy: min. 56 dp wysokości, cała powierzchnia klikalna, etykieta nie tylko ikona.
- Kapsuły statusu: „z urządzenia”, „nieregularny rytm”, „mało”, „teraz” — krótki tekst, nie sama barwa.
- Arkusz urządzenia: modal od dołu, nie nowa zakładka.
- Teksty po polsku, zdania, bez żargonu BLE. Etykieta rytmu dokładnie: „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)” — na makiecie skrót na wąskiej kapsule, w UI pełne brzmienie w szczegółach / pod listą.

---

## 3. Ekrany i pliki Compose

### 3.1 Plan dnia — `MedsScreen.kt`, szkielet `MainActivity.kt`
Makieta `01-plan-dnia.png`. Pasek dni, karta postępu (N z M dawek, „teraz: pora”), bieżąca pora z dużym „Weź porę (N)”, kolejne pory poniżej. Woda i zapasy nie konkurują z tym gestem (niżej albo za linkiem). Koło zębate zostaje w nagłówku.

### 3.2 Lista leków — `MedsScreen.kt` (ekran listy)
Makieta `02-leki.png`. Osobny, łatwy do osiągnięcia widok: „Dodaj lek” + „Skanuj opakowanie”, wiersze z dawką, porami, zapasem, flagą „mało” i „na ciśnienie” (`Med.bpRelated`). Bez dodatkowego zagłębiania, jeśli da się to zrobić jednym stuknięciem z planu (link „Wszystkie leki” zostaje, ale lista musi być pełnowymiarowa).

### 3.3 Dziennik ciśnienia — `BpScreen.kt`
Makieta `03-cisnienie.png`. Kolejność: ostatni pomiar (duże SYS/DIA, źródło, tętno, próg, powiązana dawka) → **Synchronizuj** + **Dodaj pomiar** → status ostatniej synchronizacji → wykres → lista. Formularz ręczny zostaje pod „Dodaj pomiar” (jak dziś, zwijany). Widżet i uśrednianie 2 pomiarów bez zmian zachowania. Brak MAP. Wpis z urządzenia ma dyskretną etykietę; bit 0 — kapsuła ostrzegawcza, nie diagnoza.

### 3.4 Arkusz urządzenia — nowy `BpDeviceSheet.kt`
Makieta `04-cisnienie-urzadzenie.png`. Uprawnienia, stan połączenia, model/firmware, mapowanie slotu, instrukcja (najpierw pomiar na urządzeniu; Healthy Heart kasuje pamięć), postęp pobierania, „Zapomnij urządzenie” (tylko dane telefonu). Bez przycisku kasowania pamięci i bez zdalnego startu pomiaru.

### 3.5 Podgląd przed zapisem — nowy widok / arkusz po synchronizacji
Makieta `05-cisnienie-wyniki.png`. Nowe vs już zapisane, pola wyboru, pełna etykieta rytmu, powiązanie z dawką ±60 min, „Zapisz zaznaczone (N)” i „Anuluj” (albo „Cofnij” po autoimporcie — decyzja właściciela, domyślnie podgląd).

### 3.6 Raport — `ReportScreen.kt`
Makieta `06-raport.png`. Najpierw wybór „Dla lekarza” / „Dla AI”, okres, krótkie „w pakiecie”, jeden CTA „Przygotuj PDF”. Szczegółowe pickery (EKG, badania) schowane pod pozycjami listy. W PDF: źródło, bez MAP i `rawHex`.

### 3.7 Ustawienia — `SettingsScreen.kt`
Makieta `07-ustawienia.png`. Hub jak dziś, większe wiersze (56 dp+), jednozdaniowe opisy, bez ściany przełączników na pierwszej stronie.

---

## 4. Zasady wdrożenia dla agenta

1. Najpierw tokeny typografii w `Theme.kt` (ciało 16, zakaz ściskania głównych CTA poniżej 13 sp) — zmiana globalna, potem ekrany.
2. Kolejność ekranów: `BpScreen` + arkusz + podgląd (nowa funkcja), potem plan dnia, lista leków, raport, ustawienia.
3. Edycje punktowe, bez przepisywania całych plików. Sygnatura `BpScreen(state, store, …)` zostaje (Paparazzi).
4. Po każdym ekranie: zrzuty / `:app:test` jeśli są, oraz sprawdzenie wąskiego 320 dp i dużego fontu.
5. Ciemny motyw: te same tokeny, sprawdź kontrast osobno.
6. Nie zmieniaj progów, tekstów medycznych, WebView Cykl, kryptografii ani formatu kopii.
