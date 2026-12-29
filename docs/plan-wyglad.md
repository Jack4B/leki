# Plan: nowocześniejszy wygląd i wygoda (propozycja do decyzji)

Stan na 0.26.0. Ten dokument to propozycja, nie zakres wydania. Każdy etap jest osobnym PR z testami (`core`) i zrzutami (Paparazzi), a na telefonie sprawdza się go według listy z README.

## Ograniczenia, które decydują o wyborze bibliotek

- **Bez sieci.** Aplikacja nie ma uprawnienia INTERNET: czcionki, ikony i animacje muszą być w APK (bez Google Fonts na żywo, bez Lottie z sieci, bez analityki).
- **compileSdk 35 i AGP 8.7.3.** Trzymają nas przy nich Health Connect (`connect-client` 1.1.0-beta01; nowsze wymagają compileSdk 36 i AGP 8.9.1) i obecny Compose BOM 2024.12.01 (Material 3 1.3.x). Najnowsze komponenty Material 3 (Expressive) i nowsze Health Connect wymagają najpierw przejścia na compileSdk 36. To jest **etap 0** poniżej.
- **Druk i raporty** powstają w `core` jako HTML/SVG (bez zależności od Androida); to zostaje, bo działa offline, ma testy i drukuje się wektorowo.
- **Dostępność:** duża czcionka (130%), TalkBack, kontrast WCAG AA (paleta Kobalt i Łupek już go spełnia).

## Zasady dla kolejnych etapów (decyzja właściciela, 0.30)

1. **Najpierw makiety, potem kod.** Każdy etap zmieniający wygląd (2b, 3, 4, 5) zaczyna się od makiet na zmyślonych danych: motyw jasny i ciemny, a gdzie ma to sens, także poziomo i z czcionką 130%. Kod powstaje dopiero po akceptacji makiet.
2. **Najnowsze biblioteki** Compose i Jetpack (Material 3 Expressive, Glance, `SharedTransitionLayout`), w wersjach zgodnych z `compileSdk` i AGP projektu.
3. **Efektowny wygląd ze szkłem (Glass):** rozmycie treści pod paskiem nawigacji, nagłówkiem, arkuszami i dymkiem wykresu. Kandydat: **Haze** 2.3.0 (`dev.chrisbanes.haze`, Apache-2.0, minSdk 24, compileSdk 37, bez sieci, ok. 0,7 MB przed R8). Rozmycie działa od Androida 12; na starszych telefonach tło jest kryjące.
4. **Granice efektów:** pod dawkami, wynikami i ostrzeżeniami zostaje tło, które daje kontrast WCAG AA. Animacje i rozmycie respektują ograniczenie ruchu w ustawieniach telefonu. Wydruki są bez efektów.
5. Bez uprawnienia INTERNET.

## Etap 0: aktualizacja narzędzi (warunek reszty)

**Etap 0b zrobiony w 0.28:** AGP 9.5.3 (Kotlin wbudowany w AGP), Gradle 9.9.4, Kotlin 2.4.21, compileSdk 37.1, Compose BOM 2026.12.00 (UI 1.13, Material 3 1.5), core 1.20, lifecycle 2.11, fragment 1.9, Paparazzi 2.0.0-alpha06; wygląd bez zmian (zrzuty). Zostaje targetSdk 36 jako osobny krok.

**Etap 0a zrobiony w 0.27:** AGP 8.13.2, Kotlin 2.3.21, compileSdk 36 (targetSdk 35), Compose BOM 2026.06.00 (Compose UI 1.11, Material 3 1.4), Health Connect 1.1.0, activity 1.13, core 1.18, lifecycle 2.10, Paparazzi 2.0.0-alpha02. **Etap 0b (osobno):** AGP 9.1+ (nowa wtyczka Kotlin wbudowana w AGP, Gradle 9), compileSdk 37, Compose BOM 2026.07+ (Material 3 1.5, Compose UI 1.13), core 1.19+, lifecycle 2.11+, nowszy Paparazzi; potem targetSdk 36 (Android 16: obowiązkowe edge-to-edge, przewidywany gest Wstecz, ograniczenia orientacji na dużych ekranach) jako osobny krok z testami na telefonie. Plan poniżej to stan sprzed 0a.

| Co | Z | Na | Po co |
| --- | --- | --- | --- |
| AGP / compileSdk | 8.7.3 / 35 | 8.9+ / 36 (targetSdk bez zmian na początek) | nowsze biblioteki AndroidX |
| Compose BOM | 2024.12.01 | aktualny stabilny 2025.x | Material 3 1.4 (Expressive), poprawki wydajności list |
| Health Connect | 1.1.0-beta01 | aktualny 1.1.x | poprawki odczytu, mniej obejść |
| Kotlin | 2.0.21 | 2.1.x / 2.2.x | szybsza kompilacja Compose |

Ryzyko: średnie (zmiany w API Compose, lint). Sprawdzenie: CI (build, zrzuty), pełna lista „Do sprawdzenia na telefonie” w skrócie.

## Etap 1: szkielet i nawigacja

**Zrobione w 0.29:** wszystkie cztery punkty poniżej. Nawigacja: pionowo niski pasek dolny Material 3 Expressive, poziomo (≥ 600 dp) pasek boczny, a gdy zakładki nie mieszczą się w wysokości (duża czcionka), niski pasek dolny z ikoną obok etykiety (biblioteka nie przewija paska bocznego). Gest Wstecz z podglądem w pełnoekranowych oknach (`FullScreenBody`); wykres na cały ekran ma na razie zwykły gest Wstecz.

- **`material3-adaptive-navigation-suite`** (`NavigationSuiteScaffold`): jedna deklaracja zakładek, a biblioteka sama wybiera dolny pasek, pasek boczny (poziomo, tablet) albo szufladę. Zastępuje ręczną logikę z 0.25 (`rail` w `MainActivity`).
- **Przewidywany gest Wstecz (predictive back)** w pełnoekranowych oknach (edycja leku, wykres na cały ekran): podgląd poprzedniego ekranu w trakcie gestu.
- **`core-splashscreen`**: spójny ekran startowy z ikoną (zamiast białego mignięcia przy zimnym starcie).
- **Kolory z tapety (Material You)** jako opcja obok palety Kobalt: Ustawienia → Wygląd → „Kolory z tapety (Android 12+)”. Raporty zostają w palecie Kobalt (spójny wydruk).

## Etap 2: ekran „Dziś” i karty

**Etap 2a zrobiony w 0.30:** karta „Do załatwienia”, przesuwanie dawek (w prawo: wzięte lub cofnięcie, w lewo: pominięcie z powodem), haptyka przy odhaczaniu, `MotionScheme.expressive()`, a dodatkowo aktualizacja z poziomu aplikacji.

**Etap 2b-1 (zrobione, 0.31):** wariant A „Łuk dnia” wybrany z makiet: łuk, oś czasu, szkło na nawigacji, pigułce i komunikatach (Haze 2.3.0).

**Etap 2b-2 (zrobione, 0.32):** szklany arkusz pominięcia, edytor leku z nagłówkiem i przejściem z karty, czcionka Inter.

**Pierwotny zakres etapu 2b:** oś dnia, szkło na pasku nawigacji, nagłówku i arkuszach, przejście karta leku → edytor, grupy przycisków, czcionka w APK. Czcionka wymaga najpierw wspólnego komponentu tekstu: prawie 300 miejsc tworzy własny `TextStyle` bez rodziny czcionki, a domyślnej czcionki w Compose nie da się podmienić globalnie.

- **Oś dnia:** pory jako pionowa oś czasu z dużymi przyciskami „Wzięte” (cel dotyku ≥ 48 dp), przesunięcie karty w prawo = odhacz, w lewo = pomiń z powodem; licznik postępu na górze (jest `ProgressRing`).
- **Skrzynka „Do załatwienia”:** jedna karta zbierająca zapas, terminy ważności i recepty (0.26), kopię zapasową i spóźnione dawki, z akcjami w jednym dotyku („Kupione: uzupełnij zapas”, „Nowa recepta”, „Zrób kopię”).
- **Przejścia współdzielonych elementów** (Compose `SharedTransitionLayout`, stabilne od 1.7): karta leku płynnie przechodzi w edytor.
- **Kształty i ruch Material 3 Expressive** (po etapie 0): `MotionScheme` (sprężyste przejścia), większe zaokrąglenia przycisków głównych, grupy przycisków (`ButtonGroup`) zamiast rzędów pigułek tam, gdzie wybór jest jeden.
- **Haptyka:** krótkie potwierdzenie przy odhaczeniu dawki i przy „Cofnij”.
- **Czcionka w APK:** zmienna czcionka Inter albo Roboto Flex (licencja OFL, w `res/font`, ok. 300–800 KB) z cyframi o stałej szerokości do tabel; dziś używamy czcionki systemowej, która na Realme/Oppo bywa inna niż na Pixelu.

## Etap 3: wykresy w aplikacji (zrobiony w 0.33, wariant A „Kobaltowa scena”)

Zrobione: kobaltowe pole z wykresem na ekranie Ciśnienie i w danych z zegarka, celownik ze szklanym dymkiem i haptyką, puste kółka dla wartości na progu lub powyżej, romby dawek, płynne przejścia między poziomami, pełny ekran, opis z porównaniem dla TalkBack. Własny `ZoomChart` został, bez biblioteki Vico. Poniżej pierwotny opis etapu.

**Najpierw makiety** (ciśnienie i zegarek, jasny i ciemny, na cały ekran). Dymek celownika jako szkło nad wykresem.

Proponuję **zostać przy własnym `ZoomChart`** (gesty, poziomy szczegółowości, krzywa monotoniczna i testy w `ChartMath`) zamiast przechodzić na bibliotekę, i dopracować wygląd:

- gradient pod krzywą zanikający do przezroczystości, zaokrąglone górne rogi słupków, cieńsze linie siatki,
- **celownik z dymkiem** przy przytrzymaniu palca (wartość, godzina, dawki w oknie ±60 min) z wyczuwalnym „skokiem” na punkt (haptyka),
- animacja przejścia między poziomami (dzień → tydzień → miesiąc) zamiast przeskoku,
- puste kółko dla wartości poza zakresem (jak w raportach od 0.26), żeby kolor nie był jedynym nośnikiem informacji,
- opis wykresu dla TalkBack z trendem („średnio 131/83, w ostatnim tygodniu spadek o 4 mmHg”).

Alternatywa: biblioteka **Vico** (Apache-2.0, natywna dla Compose, bez sieci). Mniej własnego kodu rysowania, ale trzeba by od nowa zrobić przybliżanie, poziomy i znaczniki leków, a rozmiar APK wzrośnie o kilkaset KB. Warto tylko, gdyby doszło dużo nowych typów wykresów.

## Etap 3b: sekcja Cykl (zrobiony w 0.34, wariant B „Fala”)

Osadzona strona WWW zastąpiona ekranami Compose: szklane menu na górze, krzywa szansy poczęcia z celownikiem, kalendarz z ciągłymi pasami, zapis dnia na szklanym arkuszu, wykresy i dane. Logika prognoz jest w `core`, z testem porównującym wyniki z dawnym modułem TypeScript. Bez zmian zostały format danych, progi FIGO i STRAW+10, okno płodne i zastrzeżenia.

## Etap 4: widżety (zrobiony w 0.35, wariant A „Łuk dnia”)

**Najpierw makiety** w kilku rozmiarach. Widżety rysuje system, więc prawdziwego rozmycia tła nie ma; odpowiednikiem szkła jest półprzezroczyste tło (ostatecznie kryjące, dla czytelności na każdej tapecie).

- **`glance-appwidget`**: przepisanie widżetu ciśnienia na Compose (Glance) i nowy **widżet „Dzisiejsze dawki”** z odhaczaniem pory z ekranu głównego (to samo co „Wzięte” w powiadomieniu, z „Cofnij”).
- Wygląd widżetów dopasowany do motywu (jasny, ciemny, kolory z tapety).

Różnice względem makiety: teksty bez odliczania minut („spóźnione” zamiast „spóźnione o 1 h 20 min”), bo system nie odświeża widżetu na bieżąco; „Cofnij” dotyczy dawek odhaczonych z widżetu; linia ciśnienia ma dwie serie (skurczowe i jaśniejsze rozkurczowe).

## Etap 4b: ustawienia wyglądu (zrobiony w 0.36, wariant A)

Na prośbę właściciela: Ustawienia → Wygląd z podglądem na żywo, pięcioma kolorami, kolorami z tapety i suwakami szkła. Granice przezroczystości wynikają z kontrastu WCAG AA i są w testach (`LookTest`).

## Etap 5: raporty (zrobiony w 0.37, wariant A)

**Najpierw makiety** strony „w skrócie” w kolorze i w druku czarno-białym. Szkło może być tylko na ekranie raportu w aplikacji, nie na wydruku.

Zrobione w 0.26: wyróżnianie kształtem i kreską (czytelne w odcieniach szarości), tryb **druku czarno-białego** dla drukarki laserowej, w tekście dla AI „Najważniejsze liczby” z porównaniem z poprzednim okresem i sekcja „Wnioski i plan”.

Zrobione w 0.37 (strona „w skrócie”, układ oszczędny, nowy ekran Raport); wspólny styl wykresów w pełnym układzie zrobiony w 0.41:

- **Strona tytułowa „w skrócie”** (jedna strona A4): najważniejsze liczby, alerty, leki z porami, z miejscem na notatki lekarza; reszta raportu jako załącznik.
- **Tryb oszczędny** (mniej stron): tabele pomiarów jako dni z min/max zamiast każdego pomiaru, gdy okres jest długi.
- **Wspólny styl wykresów** w raporcie i w aplikacji (te same proporcje, opisy osi, oznaczenia).

## Po etapie 5: przegląd wyglądu (0.38) i dalsze kroki

Zrobione w 0.38: szklane komunikaty z odliczaniem, wspólne okna dialogowe, przyciski w jednym kształcie, spokojne usuwanie w listach, czytelny pasek normy w Badaniach.

Zrobione w 0.39 (makiety zaakceptowane): **Badania** z wynikami na wspólnej osi normy (wariant A) i **Ustawienia** ze stanem aplikacji i kafelkami. Wszystkie zakładki mają kobaltowe pole.

Zrobione w 0.40 (makieta zaakceptowana, wariant A): **wykres parametru** z celownikiem, normą każdego wyniku i „Rok temu”.

Zrobione w 0.41 (makieta zaakceptowana: wariant A z zegarkiem z wariantu B): **wspólny styl wykresów w pełnym raporcie**, z liczbami pod osią.

## Przypomnienia i powiadomienia (dalsze kroki po 0.26)

- Akcje w powiadomieniu o zapasie: „Kupione” (otwiera uzupełnianie zapasu) i „Przypomnij jutro”.
- Akcja w powiadomieniu o recepcie: „Mam nową receptę” (otwiera datę w edycji leku).
- Grupowanie powiadomień kilku osób (jedno zbiorcze z podziałem na osoby).
- Przeniesienie automatycznej kopii do WorkManagera (już na liście uwag z przeglądu).

## Czego nie proponuję

- Bibliotek wymagających sieci (czcionki z Google Fonts na żywo, Lottie z URL, crashlytics, analityka).
- Przepisywania raportów na PDF generowany natywnie (np. iText): HTML/SVG z `core` drukuje się wektorowo, ma testy i działa bez Androida.
- Zmiany palety bez kontroli kontrastu (WCAG AA) i bez zrzutów jasny/ciemny.

## Kolejność i szacunek

| Etap | Zakres | Ryzyko | Szacunek |
| --- | --- | --- | --- |
| 0 | narzędzia i biblioteki | średnie | 1 PR |
| 1 | nawigacja, wstecz, ekran startowy, kolory z tapety | niskie | 1–2 PR |
| 2 | ekran „Dziś”, skrzynka „Do załatwienia”, czcionka, ruch | średnie | 2–3 PR |
| 3 | wykresy w aplikacji | niskie | 1–2 PR |
| 4 | widżety Glance | średnie | 1 PR |
| 5 | strona „w skrócie” w raporcie, tryb oszczędny | niskie | 1 PR |
