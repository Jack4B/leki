# Asystent leków

Wersja **0.19.0 (preview)**. Natywna aplikacja na Androida (Kotlin, Jetpack Compose), bez internetu, kont i analityki.

Dziennik **leków, ciśnienia, wyników badań, EKG z zegarka i (opcjonalnie) cyklu** dla jednej lub kilku osób. Dane zostają **tylko na telefonie**: w manifeście nie ma uprawnienia INTERNET (sprawdza to CI), a kopie zapasowe są plikami, które zapisujesz sam, najlepiej zaszyfrowanymi hasłem. Aplikacja zapisuje i porządkuje to, co wpiszesz, oznacza wartości poza zakresem i przygotowuje raport dla lekarza. **Nie stawia diagnoz, nie leczy i nie zastępuje lekarza.**

Aplikacja startuje **pusta**: nie ma w niej żadnych leków, danych ani imienia. Dodajesz je w Ustawieniach, wczytujesz z kopii zapasowej albo z plików przykładowych (patrz niżej).

## W skrócie

| Obszar | Do czego służy | Jak liczy / co oznacza |
|---|---|---|
| **Leki** | plan dnia z porami, odhaczanie z godziną, pominięcia z powodem, zapas, przypomnienia | zapas liczony z odhaczonych dawek i planu (ostrzeżenie przy ≤7 dniach), zgodność z planem w raporcie, przypomnienia alarmami (także po restarcie) |
| **Ciśnienie** | pomiary ręczne i **synchronizacja Bluetooth z ciśnieniomierza Braun ExactFit 5 Connect (BUA6350)**, wykres 7 dni – rok, średnie, powiązanie z dawkami leków (±60 min), historia | progi „podwyższone” 135/85 i „niskie” 90/60 (zmienisz w Ustawieniach); stałe ostrzeżenie od **180/110** i dla bardzo niskiego z wskazówką, kiedy dzwonić pod 112; sygnalizacja nieregularnego rytmu z urządzenia (nie diagnoza) |
| **Badania** | wyniki z zakresami odniesienia, wykresy, mapa, porównanie dni, skan zdjęcia lub PDF (OCR na telefonie) | flaga „poza zakresem” według zakresu z wyniku lub parametru; zmiana „istotna” od 10% zakresu, tendencja od 3 wyników; odczyt OCR zawsze do sprawdzenia |
| **EKG z zegarka** | odczyt wydruku PDF/obrazu (25 mm/s, 10 mm/mV), tętno, odstępy RR, trend | wykrywanie załamków R, tętno, RMSSD/SDNN/pNN50, wskazówki o nieregularności, przerwach i przedwczesnych uderzeniach; **orientacyjny pomiar QT/QTc** z uśrednionego uderzenia (z bramką jakości i wskazówką, kiedy iść do lekarza), **bez oceny ST**; zapis słabej jakości nie jest oceniany |
| **Raport** | PDF dla lekarza, tekst dla AI, „Przygotuj na wizytę” | sekcje do wyboru, ukryte moduły nie wchodzą do raportu; wpisy intymne tylko na życzenie |
| **Cykl** (opcjonalny) | dziennik cyklu, kalendarz, prognoza, wykresy, raport | okno płodne z prawdopodobieństwa (Wilcox 1995) i metody kalendarzowej od 6 cykli (najkrótszy − 18 do najdłuższy − 11); FIGO 2018 (24–38 dni, ≤8 dni krwawienia, regularność wg wieku), STRAW+10, pasma wieku do 50+ i tryby prognoz; **nie jest antykoncepcją** |
| **Kilka osób** | do 8 osób, osobne dane, wspólny motyw i blokada | kopia całości lub wybranych osób, dopisywanie z pliku, moduły do ukrycia per osoba |

**Prywatność i bezpieczeństwo:** blokada biometryczna (opcjonalna), kopie szyfrowane (PBKDF2-HMAC-SHA256 600 000 iteracji, AES-GCM), brak kopii do chmury Google, moduł Cykl w WebView bez sieci, lokalny Bluetooth bez internetu i z twardą blokadą zapisów serwisowych/kasujących. Szczegóły: sekcja „Prywatność”.

## Zrzuty ekranów

Zrzuty pochodzą z automatycznych testów renderowania (wydanie [zrzuty-ekranow](https://github.com/Jack4B/leki/releases/tag/zrzuty-ekranow), odświeżane przy każdym buildzie). Pierwsze dwa wiersze pokazują pustą aplikację, trzeci — nowy motyw **Kobalt i Łupek** (jasny i ciemny) oraz ekran Ciśnienia z kartą ciśnieniomierza Braun na **zmyślonych danych testowych**.

<table>
<tr>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_lekiPuste_leki-puste-1.png" width="190" alt="Leki"><br><sub>Leki (puste)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_cisnieniePuste_cisnienie-puste-1.png" width="190" alt="Ciśnienie"><br><sub>Ciśnienie (puste)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_badaniaPuste_badania-puste-1.png" width="190" alt="Badania"><br><sub>Badania (puste)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_raportPuste_raport-puste-1.png" width="190" alt="Raport"><br><sub>Raport (puste)</sub></td>
</tr>
<tr>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_ustawieniaPuste_ustawienia-puste-1.png" width="190" alt="Ustawienia"><br><sub>Ustawienia</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_ustawieniaModulyPuste_ustawienia-moduly-puste-1.png" width="190" alt="Moduły aplikacji"><br><sub>Moduły aplikacji</sub></td>
<td align="center"><img src="docs/zrzuty/cykl-dzis-puste-jasny.png" width="190" alt="Cykl, jasny"><br><sub>Cykl (jasny)</sub></td>
<td align="center"><img src="docs/zrzuty/cykl-dzis-puste-ciemny.png" width="190" alt="Cykl, ciemny"><br><sub>Cykl (ciemny)</sub></td>
</tr>
<tr>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_cisnienieBraun_cisnienie-braun-1.png" width="190" alt="Ciśnienie z Braunem, jasny"><br><sub>Ciśnienie + Braun (jasny)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_cisnienieBraunCiemny_cisnienie-braun-ciemny-1.png" width="190" alt="Ciśnienie z Braunem, ciemny"><br><sub>Ciśnienie + Braun (ciemny)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_lekiCiemny_leki-ciemny-1.png" width="190" alt="Leki, motyw ciemny"><br><sub>Leki (ciemny)</sub></td>
<td align="center"><img src="https://github.com/Jack4B/leki/releases/download/zrzuty-ekranow/pl.asystent.leki_ScreenshotTest_ustawieniaOgolne_ustawienia-ogolne-2.png" width="190" alt="Motyw Systemowy / Jasny / Ciemny"><br><sub>Motyw Systemowy / Jasny / Ciemny</sub></td>
</tr>
</table>

## Dane przykładowe do wczytania

W katalogu [`przyklady/`](przyklady) są **zmyślone** pliki do wypróbowania aplikacji (osoby „Jan Przykładowy” i „Ola Przykładowa”, leki „Lek A/B/C”, dane z okresu 02–10.2026). Ściągnij plik na telefon i wczytaj go w Ustawienia → Kopie zapasowe i dane → **Wczytaj kopię z pliku** (okno zapyta, czy dopisać osoby, czy zastąpić dane; na pustej aplikacji wystarczy „Wczytaj kopię”). W raporcie wybierz okres obejmujący dane (np. „Wszystko”).

| Plik | Zawartość |
|---|---|
| `przyklad-jedna-osoba.json` | pełna kopia jednej osoby: 3 leki (w tym zmiana dawki i zapas), ok. 84 dni odhaczeń i pominięć, ~80 pomiarów ciśnienia (z jednym wysokim po wysiłku), wyniki badań w trzech terminach, kontrole |
| `przyklad-dwie-osoby.json` | dwie osoby: druga ma włączony moduł Cykl z dziennikiem (9 cykli), ukryte Ciśnienie, własne leki i wyniki |
| `przyklad-dziennik-cyklu.json` | sam dziennik cyklu do importu w module (Ustawienia → Moduł Cykl → Wczytaj plik z dziennikiem) |
| `przyklad-wyniki-badan.json` | plik wyników badań do dołączenia (Badania → import wyników) |

Pliki generuje test `SampleDataTest` (zmiana generatora wymaga odtworzenia plików: `WRITE_SAMPLES=1 ./gradlew :core:test --tests '*SampleDataTest*'`), więc zawsze zgadzają się z formatem kopii.

## Funkcje

- **Wygląd i czytelność:** paleta **Kobalt i Łupek** (wysoki kontrast WCAG AA w obu motywach, kontrast obramowań kontrolek ≥ 3:1, tekst podstawowy 16 sp, etykiety przycisków ≥13 sp, opisy pól dla TalkBack), wybór motywu **Systemowy / Jasny / Ciemny** (Ustawienia → Ogólne), układ dostosowany do wąskich ekranów (320 dp) i powiększonej czcionki (130%).
- **Leki:** plan dnia z kołem postępu i porami (śniadanie, obiad…), odhaczanie pojedynczych dawek lub całej pory jednym dotknięciem („Weź porę” z opcją „Cofnij”), **leki doraźne („w razie potrzeby”)** z szybkim przyciskiem **„Wzięto”** (z odliczaniem zapasu, wiązaniem z ciśnieniem ±60 min i sekcją w raportach), pomijanie dawek z powodem, zmiany dawkowania w czasie z zachowaniem historii (po przeniesieniu leku do innej pory, np. nowej „przed jedzeniem”, odhaczenia z dni od daty zmiany przechodzą do nowej pory, więc dawka nie liczy się podwójnie; usunięcie pory nie zmienia wstecz zapasu ani wykresów), oznaczenie **„Lek na ciśnienie”** w edytorze, szybkie presety dni tygodnia, zamiana leku na inny, stoper po dawce, ergonomiczny licznik wody (`−`/`+1`), notatka dnia.
- **Ciśnienie:** widok z ostatnim pomiarem, opcjonalnym (ukrytym domyślnie) **paskiem synchronizacji Bluetooth dla ciśnieniomierza Braun ExactFit 5 Connect (BUA6350)** (z szybką synchronizacją przyrostową i filtrem „Tylko nowe”), podsumowaniem okresu i **przewijanym wykresem w czasie** (7, 30, 90 dni, rok lub wszystko) od razu na pierwszym planie, rozwijany formularz pomiaru z podglądem progu na żywo, **szybkimi tagami kontekstu** i opcjonalnym uśrednianiem 2 pomiarów, **edycja zapisanych pomiarów**, **powiązanie pomiaru z dawkami leków (±60 min, w tym doraźnych)**, średnie Rano/Wieczór, oznaczenia progów ustawianych przez użytkownika, historia podzielona na dni, tygodnie i miesiące (tak samo lista EKG). Opcjonalnie (ukryte domyślnie) **tętno z zegarka przez Health Connect** (OnePlus Watch/OHealth, Garmin i inne): dzienne podsumowania w karcie i w raportach. Szczegóły niżej.
- **Badania:** dziennik wyników z zakresami odniesienia (parametru albo własnym z danego badania) i **wizualnymi paskami zakresu normy**, **wyszukiwarka parametrów**, wykresy, przegląd z poprzednim wynikiem, zmianą i tendencją, **mapa wyników** (wszystkie dni badań w jednej tabeli), porównanie dni, widok według parametrów (grupami, alfabetycznie albo od ostatnio badanych, stan na wybrany dzień oraz **porównanie wyników z kilku dni** w tabeli) i dat (dzielony na dni, tygodnie i miesiące), kontrole z polem na wynik (kontrola przestaje czekać na wpis, gdy wynik tego parametru z tego samego dnia wczytasz z pliku lub zdjęcia albo wpiszesz w Badaniach; bez dubli), import wyników z pliku JSON **z kontrolą zgodności jednostek**, **dodawanie wyników ze zdjęcia lub PDF (OCR)** (z obsługą liczb w nazwach badań i wielu zakresów odniesienia w jednym wierszu) oraz **analiza EKG z zegarka** (wydruk PDF). **Badania opisowe i obrazowe** (zakładka Opisowe): USG, tomografia, rezonans i inne z opisem, wnioskami i zdjęciami, wybierane do raportów (szczegóły niżej).
- **Raport dla lekarza:** wybór okresu i sekcji, podgląd, druk lub zapis do PDF z menu Androida, w spójnej palecie **Kobalt i Łupek**. Wydruk jest ułożony tak, żeby nie było luk ani pojedynczych wierszy na stronie: nagłówki trzymają się z treścią, długie tabele (w tym tabele AI i Cyklu) dzielą się na równe grupy wierszy z powtarzanym nagłówkiem, długie opisy badań łamią się naturalnie między stronami, a wykresy, blok wyniku badania i zapis EKG nie są rozrywane między strony; wykres ciśnienia ma progi wyróżnione na osi, czerwone punkty na progu lub powyżej (osobno skurczowe i rozkurczowe), zaznaczone przerwy w pomiarach i szerokość strony w każdym okresie (także >120 dni). Do raportu można dołączyć **odpowiedź AI** (wklejoną albo wczytaną z pliku Markdown, z konwersją ułamków LaTeX `\frac{a}{b}`) jako uzupełnienie.
- **Raport dla AI:** gotowy tekst (Markdown) z poleceniem i danymi z aplikacji, do wklejenia w dowolny model AI. Szczegóły niżej.
- **Przypomnienia o dawkach:** powiadomienia o porach z planu, także przy zamkniętej aplikacji i po restarcie telefonu.
- **Ręczne poprawianie odczytu OCR:** w edytorze leku rozpoznane wiersze wstawiasz dotknięciem do pola Nazwa, Substancja lub Wskazówka (wybranego przełącznikiem albo ostatnio dotkniętego), a „Zaznacz na zdjęciu” pozwala dotknąć napisu lub narysować prostokąt, który jest odczytywany jeszcze raz z powiększeniem. Przy wynikach badań ze zdjęcia, gdy odczyt nic nie znalazł, jest „Zaznacz tabelę na zdjęciu”. Zdjęcia (leki i wyniki) są czytane dwa razy (oryginał i wzmocniony kontrast), a lepszy wynik wygrywa.
- **Dodawanie leku ze zdjęcia opakowania** (Ustawienia → Leki → „Ze zdjęcia”): nazwa, moc, substancja czynna, jednostka i liczba sztuk w opakowaniu (od razu zapas) odczytywane na telefonie z tekstu na opakowaniu; wynik to propozycja w edytorze leku do sprawdzenia, a dawkowanie ustawiasz sam. Bez bazy leków i bez internetu, więc aplikacja niczego nie dopowiada.
- **Zapas leków:** w edycji leku wpisujesz, ile zostało w opakowaniu; aplikacja odlicza odhaczone dawki, pokazuje przy leku „zostało N, starczy na około M dni”, ostrzega bannerem i powiadomieniem, gdy zapasu starczy na kilka dni (próg w Ustawieniach → Przypomnienia, domyślnie 7). Stan zapasów widać na liście leków w Ustawienia → Leki (nazwa, stan i pasek: niebieski gdy wystarcza, pomarańczowy poniżej progu ostrzeżenia, czerwony przy krytycznie małym zapasie; dotknięcie leku otwiera uzupełnianie), a ekran Leki ma odnośnik „Sprawdź zapasy leków” i ostrzeżenie, gdy coś się kończy. Liczba w edycji oznacza stan „teraz”: dawki odhaczone dziś są już w niej uwzględnione.
- **Przypomnienie o kopii zapasowej:** powiadomienie, gdy ostatnia kopia jest starsza niż 30 dni (próg do zmiany lub wyłączenia). Działa niezależnie od przypomnień o dawkach.
- **Blokada aplikacji:** odcisk palca, twarz albo blokada ekranu telefonu (system pyta o PIN, wzór lub hasło; aplikacja ich nie widzi). Ustawienia → Blokada aplikacji: włączenie wymaga potwierdzenia, można wybrać opóźnienie (zaraz, 30 s, 5 min) i opcjonalnie ukryć aplikację w ostatnich aplikacjach oraz zablokować zrzuty ekranu. Ustawienia blokady są tylko na tym telefonie i **nie trafiają do kopii zapasowej**.
- **Eksport CSV** do arkusza (Ustawienia → Kopie zapasowe i dane): ciśnienie (z kolumnami **Źródło**, **Status urządzenia** i czytelną kolumną **Nieregularny rytm (urządzenie)**), wyniki badań, dawki z ostatnich 90 dni, podsumowanie EKG. Format polski: separator średnik, przecinek dziesiętny, UTF-8 z BOM; tekst zaczynający się od `=`, `+`, `-`, `@`, `\t` lub `|` (także po wiodących spacjach) dostaje apostrof (ochrona przed wykonaniem jako formuły).
- **Szybsza obsługa:** przyciski **„Wzięte” i „Odłóż o 15 min” w powiadomieniu** o dawkach, **„Cofnij”** po usunięciu pojedynczej pozycji (pomiar, EKG, wynik, analiza, kontrola) oraz po imporcie pomiarów z ciśnieniomierza, **„Przygotuj na wizytę”** w raporcie, **udostępnianie odpowiedzi AI do aplikacji** („Udostępnij → Asystent leków”, „Otwórz w” dla .md) oraz **automatyczna kopia do wybranego folderu** (opcjonalnie szyfrowana hasłem).
- **Szybkie dodanie pomiaru ciśnienia:** skrót na ikonie aplikacji (przytrzymaj ikonę) oraz widżet na ekran główny; oba otwierają ekran dodawania pomiaru. Widżet pokazuje tylko, kiedy był ostatni pomiar (bez wartości, bo ekran główny widzą też inni).
- **Trend tętna z zapisów EKG** nad listą zapisów (od dwóch zapisów; zakres 30 dni, 90 dni, rok lub wszystko, przewijany w bok) i **czerwone punkty na wykresie ciśnienia** dla pomiarów na progu podwyższonego ciśnienia lub powyżej.
- **Kopie zapasowe:** plik JSON albo plik zaszyfrowany hasłem (AES-256-GCM, PBKDF2), zapis do pliku lub przez systemowe „Udostępnij”.

Aplikacja tylko zapisuje i porządkuje dane wpisane przez użytkownika. Nie ocenia wyników i nie zastępuje lekarza. Dawkowanie zmieniaj zgodnie z jego zaleceniami.

## Raport dla AI

> **Odpowiedź AI w stałym formacie.** Polecenie zawiera sekcję „Format odpowiedzi”: ustalone nagłówki, tabele, ramki `> **Pilne:**`, `> **Do omówienia:**`, `> **Informacja:**` i znaczniki `[WYSOKIE]`/`[ŚREDNIE]`/`[NISKIE]`. Wklejona odpowiedź jest w raporcie dla lekarza stylowana (kolorowe ramki, plakietki, tabele, wyróżnione karty Podsumowania, Spraw pilnych i Pytań do lekarza). Szczegółowość (krótko lub szczegółowo) wybierasz w Raport → Dla AI. Gdy model nie trzyma się formatu, tekst wyświetla się po prostu zwykłym Markdownem.

W zakładce **Raport** jest sekcja **Raport dla AI**. Generuje ona jeden tekst w Markdown, który kopiujesz, udostępniasz jako plik `.md` albo wklejasz do wybranego modelu (ChatGPT, Claude, Gemini i inne).

Tekst składa się z dwóch części:

1. **Polecenie dla modelu:** analiza interakcji lek–lek, interakcji z jedzeniem i napojami, doboru pór dnia i odstępów między lekami, duplikatów substancji i nietypowych dawek, powiązań z wynikami badań i ciśnieniem, systematyczności przyjmowania oraz lista pytań do lekarza. Model ma podawać pewność wniosków, oddzielać sprawy pilne i nie zalecać samodzielnych zmian dawek.
2. **Dane:** leki z dawkowaniem i wskazówkami, harmonogram dnia (co jest brane razem), zmiany dawkowania, zgodność z planem (pominięte, spóźnione i nieodhaczone dawki, średnia godzina przyjęcia względem pory), ciśnienie, wyniki badań z zakresami, kontrole i notatki.

Do raportu można dołączyć zapisy EKG z zegarka z wybranego okresu (pigułka „EKG z zegarka”; bez wyboru 5 najnowszych, a przy ręcznym wyborze tylko zaznaczone, tak samo jak w raporcie dla lekarza): wskaźniki, wyniki analizy i odstępy RR w milisekundach, bez surowego przebiegu, a polecenie dla modelu dostaje wtedy dodatkowy punkt o EKG z zakazem oceny QT i ST. Okres jest ten sam co w raporcie dla lekarza. Możesz wybrać sekcje i wpisać kontekst medyczny (wiek, płeć, choroby, alergie, leki bez recepty, godziny posiłków), co mocno poprawia analizę. Imię i nazwisko jest domyślnie pomijane. **Wiek, masa ciała i wzrost** (Ustawienia → Ogólne, opcjonalne, osobne dla każdej osoby) trafiają do sekcji „Pacjent” tekstu dla AI (pigułka „Wiek, masa, wzrost” do wyłączenia) z BMI jako zwykłą liczbą; nie ma ich w raporcie dla lekarza. Polecenie każe modelowi działać jak lekarz (internista, w razie potrzeby kardiolog lub nefrolog) i farmaceuta kliniczny, oprzeć się na aktualnych wytycznych i normach dla wieku pacjenta i napisać wprost, gdy nie ma pewności, co jest aktualne; to nadal analiza pomocnicza. Tekst powstaje na urządzeniu i opuszcza je dopiero, gdy go skopiujesz lub udostępnisz. Odpowiedź AI nie jest poradą medyczną.

## EKG z zegarka

W zakładce **Badania → EKG** przycisk **Dodaj EKG z pliku PDF** wczytuje wydruk EKG wyeksportowany z aplikacji zegarka lub opaski (jedno odprowadzenie, zwykle 30 s w trzech pasach po 10 s).

1. Aplikacja renderuje stronę na telefonie i odtwarza przebieg z obrazu: czerwona linia na siatce, wydruk w standardzie 25 mm/s i 10 mm/mV, strona pionowa (pasy obrócone o 90°) lub pozioma.
2. Tekst nagłówka (OCR na urządzeniu) daje datę, godzinę, tętno i ocenę rytmu zegarka. Imię, płeć, wiek, wzrost i waga z wydruku **nie są odczytywane ani zapisywane**. Datę i resztę możesz poprawić przed zapisem.
3. Z przebiegu aplikacja liczy tętno, odstępy RR i ich zmienność, rozpoznaje zakłócenia ruchowe (są pomijane) i wskazuje kandydatów do omówienia z lekarzem: tętno poniżej 50 lub powyżej 100/min, wyraźnie nieregularny rytm, przedwczesne uderzenia z dłuższą przerwą po nich, długie przerwy.
4. Zapisy EKG można **usuwać prosto z listy** (przycisk „Usuń” przy zapisie; komunikat ma przycisk „Cofnij”). W podglądzie można przebieg **powiększać i przesuwać** (jeden palec przesuwa, dwa powiększają wokół punktu dotyku, przyciski „Całość, 10 s, 5 s, 2 s”, a **mapa zapisu** pod wykresem pokazuje okno i zdarzenia, a przeciągnięcie po niej przeskakuje w dane miejsce; gdy po ręcznym przesunięciu zaznaczone zdarzenie wypadnie poza widok, pojawia się przycisk „Wróć do zdarzenia”), z siatką jak na papierze. Położenie okna jest stanem (`EcgViewport` w `core`), więc dotknięcie nieprawidłowości zawsze ustawia ją na środku widoku. Zapis można **wyeksportować do PDF** (przycisk „Eksport PDF” w edytorze albo „PDF” przy zapisie w zakładce Raport): jedna strona A4 poziomo, przebieg w skali papieru (25 mm/s i 10 mm/mV, drukuj w 100%), wskaźniki, zdarzenia z czasem i opis metody; miejsca zdarzeń (przedwczesne uderzenia, przerwy, zakłócenia) są na przebiegu **numerowane**, z pomarańczowym pasem dla przedwczesnych uderzeń i przerw, a numery odpowiadają liście. Pod wykresem jest **lista nieprawidłowości** (przedwczesne uderzenia, przerwy, zakłócenia, wyniki dotyczące całego zapisu) z opisem; dotknięcie pozycji powiększa wykres i pokazuje to miejsce.
5. Zapis (przebieg w 250 próbkach na sekundę, zapisany wektorowo: ok. 4,5 KB na 30 s) jest w kopii zapasowej, a raport dla lekarza może zawierać sekcję „EKG z zegarka” z przebiegiem i wskaźnikami. **Które zapisy wchodzą do raportów, wybierasz w zakładce Raport** (lista zapisów z okresu z polami wyboru, osobno przycisk „PDF” przy zapisie): bez wyboru do raportu dla lekarza trafia 6 najnowszych zapisów z okresu, a do raportu dla AI 5; zaznaczenie zapisów daje wybór ręczny (np. tylko te najgorsze), wspólny dla obu raportów, a „Automatycznie (najnowsze)” go zeruje.

**Jak to jest liczone (algorytmy).** Obliczenia robi sama aplikacja na telefonie, bez bibliotek zewnętrznych, internetu i modeli AI (kod: `core/.../Ecg.kt`, opis w `EcgInfo.kt` i w aplikacji pod „Jak to jest liczone”):
1. **Odtworzenie przebiegu:** strona PDF jest renderowana do obrazu (300 dpi, a przy braku pamięci 200 dpi), piksele czerwonej linii zamieniane na przebieg (wiersz obrazu = chwila, odległość od mediany linii = napięcie), skala 25 mm/s i 10 mm/mV. Strona nie jest trzymana jako duża bitmapa: od razu powstaje z niej maska jednobajtowa (czwarta część pamięci), a bitmapa jest zwalniana; do odczytu nagłówka (OCR) służy osobny, mały render 200 dpi. Przebieg jest potem przeliczany do 250 próbek/s i zapisywany wektorowo (punkt 9).
2. **Dryf linii podstawowej** usuwany ruchomą medianą z okna 0,6 s.
3. **Uderzenia (QRS):** metoda energii pochodnej w duchu algorytmu Pana i Tompkinsa (1985), uproszczona: kwadrat różnicy próbek wygładzony oknem 60 ms, próg 25% mediany maksimów z okien 1,5 s, odstęp refrakcji 250 ms, punkt R jako maksimum w ±70 ms, kierunek QRS według większości uderzeń.
4. **Zakłócenia:** pomijane fragmenty ±0,35 s wokół wychyleń ponad 2,5 amplitudy R, wychyleń przeciwnych do QRS o amplitudzie co najmniej 0,9 R i skoków o energii pochodnej ponad 4 razy większej niż QRS. Wychylenie tego samego kierunku co QRS z zespołem o stromości zwykłego QRS w pobliżu (±0,10 s; od połowy do 4 razy typowej energii, amplituda co najmniej 0,5 mV) to nie zakłócenie, tylko duże lub szerokie uderzenie (np. komorowe) i zostaje do oceny. Skoki w przeciwną stronę zostają zakłóceniem.
5. **Wskaźniki:** tętno = 60 / RR (mediana, średnia, zakres), SDNN, RMSSD, pNN50 (różnice kolejnych odstępów większe niż 50 ms).
6. **Wzorzec losowej nieregularności (z samych odstępów RR):** RMSSD/średni RR co najmniej 0,12, odsetek punktów zwrotnych w ciągu od 55% do 82% (losowy ciąg ma ok. 67%, gładka zmienność oddechowa mniej, bigeminia 100%) i entropia próbkowa (m = 1, r = 0,2 SD) co najmniej 1,0; wszystkie trzy naraz i co najmniej 20 odstępów dają oznaczenie „odstępy jak przy migotaniu przedsionków”. Progi dobrano na sygnałach syntetycznych, bez walidacji na prawdziwych zapisach z migotaniem.
7. **Kształt uderzeń i szerokość QRS:** szablon to mediana czystych uderzeń; korelacja z szablonem ocenia jakość; szerokość QRS mierzona na stromych zboczach (próg 15% maksymalnego nachylenia, rozdzielczość jednej próbki, 4 ms przy 250 Hz) służy do porównań. Przedwczesne uderzenie dostaje opis „kształt odmienny (możliwe komorowe)” (korelacja poniżej 0,75 albo QRS o ponad 30% szerszy) albo „zbliżony (możliwe przedsionkowe lub nadkomorowe)”.
8. **Reguły oznaczeń:** wolne tętno (mediana poniżej 50/min), szybkie (powyżej 100/min), rytm wyraźnie nieregularny (co najmniej 35% odstępów odbiega o ponad 15% od mediany i współczynnik zmienności powyżej 0,1), przedwczesne uderzenie (odstęp poniżej 80% mediany, po nim powyżej 110%), przerwa (odstęp powyżej 1,6 mediany i powyżej 1,8 s; odstępy 3–10 s też są przerwami, ale nie wchodzą do SDNN i RMSSD, które liczą odstępy 0,25–3,0 s). Zapis słabej jakości (zakłócenia w ponad 35% czasu albo korelacja kształtu poniżej 0,6) dostaje oznaczenie „Zapis słabej jakości” zamiast „Rytm regularny”. Do oceny potrzeba co najmniej 8 uderzeń.

9. **Zapis wektorowy (mały rozmiar bez utraty wierności):** zamiast równych próbek zapisywane są tylko punkty załamania linii (uproszczenie Ramera, Douglasa i Peuckera z błędem pionowym do 0,02 mV, czyli ok. 2 piksele wydruku w 300 dpi), jako różnice indeksów i wartości w zmiennej długości, base64. Odtworzenie przez interpolację liniową różni się od przebiegu o najwyżej 0,02 mV, a szczyty R zostają zachowane (są wierzchołkami). Przebieg w pamięci jest sprowadzany do punktu stałego zapisu, więc wielokrotne zapisywanie nie powoduje dryfu. Na zmierzonym wydruku (30 s): równe próbki 250 Hz w poprzednim zapisie ok. 9,9 KB, zapis wektorowy ok. 4,5 KB (1657 punktów z 7410), pierwotna lista liczb ok. 93 KB.

10. **Odstęp QT (orientacyjnie, od 0.24, `core/.../EcgQt.kt`):** opis niżej.

To zwykła heurystyka, a nie zatwierdzony algorytm medyczny; nie była walidowana klinicznie.

### Odstęp QT (orientacyjnie)

W edytorze zapisu EKG, pod wynikami rytmu, jest karta **„Odstęp QT (orientacyjnie)”**. Ma podpowiedzieć, **kiedy pokazać zapis lekarzowi**, a nie zastąpić badanie.

- **Co widać:** QTc (wzór Fridericii, dla porównania też Bazetta), QT, tętno i dokładność pomiaru (np. ±15 ms), a pod spodem **uśrednione uderzenie** ze znacznikami: niebieski to początek zespołu QRS, pomarańczowy to koniec załamka T. Znaczniki można **przeciągnąć palcem** albo przesuwać przyciskami „wcześniej / później” (krok 4 ms, dostępne też dla TalkBack); wynik jest wtedy oznaczony jako ręczny, a „Przywróć propozycję aplikacji” wraca do pomiaru automatycznego. Ręczne znaczniki zapisują się razem z EKG (kopia: pola `qtOn`, `qtEnd`, tylko gdy ustawione).
- **Jak liczone:** mediana zwykłych uderzeń z surowego przebiegu (bez przedwczesnych, następnych po nich i zakłóceń; co najmniej 8), wyrównana do odcinka PR; początek QRS z nachylenia, koniec T **metodą stycznej** (Lepeschkin i Surawicz 1952), jako środek między przecięciem z linią odcinka PR i odcinka TP. Niepewność to rozrzut między tymi liniami i między połówkami zapisu.
- **Kiedy nie ma wyniku (bramka jakości):** zapis słabej jakości, tętno powyżej 100/min, załamek T niższy niż 0,08 mV, uderzenia za bardzo różne w okolicy T albo niepewność ponad 30 ms. Aplikacja pisze wtedy, dlaczego, i jak zrobić lepszy zapis; przy niskim T można ustawić znaczniki ręcznie.
- **Wskazówki (dla laika, bez rozpoznań):** QTc poniżej 450 ms: „poniżej progu” (z zastrzeżeniem, że to nie wyklucza problemu); blisko progu (wynik plus niepewność sięga 450 ms): „pokaż lekarzowi przy najbliższej wizycie”; **450–499 ms**: powtórz zapis, pokaż wynik lekarzowi, powiedz o wszystkich lekach, nie odstawiaj leków samodzielnie; **500 ms i więcej**: kontakt z lekarzem w ciągu 1–2 dni, EKG w gabinecie, potas i magnez, przy omdleniu lub silnym kołataniu 112; **wzrost o 60 ms i więcej** względem mediany 5 wcześniejszych zapisów z wynikiem: powtórz zapis i pokaż oba lekarzowi lub farmaceucie (np. po nowym leku). Progi: Rautaharju i wsp., Circulation 2009 (450/460 ms), Drew i wsp., Circulation 2010 (500 ms, wzrost o 60 ms). Aplikacja nie zna płci, więc używa niższego progu 450 ms.
- **Rozwijany opis „Co to jest QT i co zrobić z wynikiem”** tłumaczy prostym językiem, czym jest QT, co go wydłuża (niektóre leki, niski potas lub magnez), jak dokładny jest wynik z zegarka, jak zrobić dobry zapis i kiedy dzwonić pod 112.
- **Raporty:** raport dla lekarza i PDF zapisu mają wynik z rysunkiem uśrednionego uderzenia i znacznikami (do sprawdzenia przez lekarza) albo powód braku pomiaru; tekst dla AI dostaje wynik z poleceniem, by nie stawiać na jego podstawie rozpoznania i wskazać pełne EKG przy QTc ≥ 450 ms, wzroście o 60 ms lub lekach wydłużających QT; CSV ma kolumny QT, QTc i sposób pomiaru.
- **Dokładność:** sprawdzone na sygnałach syntetycznych o znanym końcu T (testy `EcgQtTest`) i na kilku prawdziwych zapisach z zegarka (poza repozytorium): czyste zapisy w spoczynku dają powtarzalny wynik (±10–20 ms), zaszumione są odrzucane. Przetwarzanie w aplikacji (300 dpi, 250 Hz, zapis wektorowy) zmienia wynik o kilka ms względem obrazów pasów w pełnej rozdzielczości. Badania zegarków pokazują, że pojedynczy pomiar z jednego odprowadzenia różni się od EKG 12-odprowadzeniowego zwykle o kilkadziesiąt ms (np. Mannhart i wsp., Front Cardiovasc Med 2022).
- **Skąd dane:** aplikacja zegarka nie udostępnia przebiegu EKG innym aplikacjom (Health Connect nie ma typu danych EKG), więc źródłem zostaje eksport PDF; jego rozdzielczość wystarcza do pomiaru QT.

**Wierność odtworzenia przebiegu.** Zmierzono ją na jednym wydruku z zegarka, porównując odtworzenie z obrazu strony z natywnymi obrazami pasów zapisanymi w PDF (454 ppi, czyli jeden piksel to ok. 2,2 ms i 0,006 mV). Wzorzec nie jest „prawdą” o sercu, tylko najlepszą dostępną kopią tego, co narysował zegarek:

| Rozdzielczość renderowania | Błąd średniokwadratowy | R (amplituda) | Tętno z odtworzenia |
|---|---|---|---|
| 200 dpi (do wersji 0.6.3) | 0,12 mV | o ok. 2–3% większa | różnica poniżej 0,3/min |
| 300 dpi (obecnie w aplikacji) | 0,05 mV | o ok. 2–3% większa | różnica poniżej 0,3/min |
| 400 dpi | 0,03–0,04 mV | o ok. 2–3% większa | różnica poniżej 0,3/min |

Zapis wektorowy (punkt 9) nie pogarsza tego istotnie: błąd średniokwadratowy względem wzorca wynosi 0,050 mV tak samo jak dla równych próbek (0,049 mV), bo o błędzie decyduje rastrowa kopia linii w PDF, a nie sposób zapisu. Największe odchylenia (do ok. 1–2 mV) są w miejscach zakłóceń ruchowych, gdzie linia na wydruku ma strome skoki. Zawyżenie amplitudy R o 2–3% wynika z grubości linii na obrazie. Tętno, liczba uderzeń i odstępy RR zgadzają się z wzorcem, co jest najważniejsze dla analizy rytmu; **drobne szczegóły kształtu (np. początek i koniec załamków) nie są odwzorowane dokładnie** i nie nadają się do pomiarów.

**Ograniczenia, które trzeba znać:**
- To narzędzie pomocnicze do rozmowy z lekarzem, a nie diagnoza ani wyrób medyczny. Brak oznaczeń nie wyklucza choroby serca.
- Aplikacja **nie ocenia odcinka ST** i nie rozpoznaje niedokrwienia ani zawału. **Odstęp QT mierzy tylko orientacyjnie** (patrz „Odstęp QT” wyżej): jedno odprowadzenie zegarka różni się od EKG 12-odprowadzeniowego zwykle o kilkadziesiąt ms, więc dobry wynik nie wyklucza problemu. Przy lekach wydłużających QT albo zaburzeniach potasu potrzebne jest pełne EKG z gabinetu.
- Skala czasu i napięcia wynika z faktycznej rozdzielczości obrazu strony (jedna skala dla obu osi, także dla A4 poziomo w 300 dpi). Gdy tętno z przebiegu różni się od tętna z zegarka o ponad 15%, edytor ostrzega o możliwym błędzie odczytu. Uderzenia o amplitudzie poniżej 35% typowej są pomijane (tętno może wyjść zaniżone). Wykres w raporcie pokazuje pierwsze 30 s zapisu, analiza obejmuje całość.
- Odtworzenie z obrazu jest przybliżone (rozdzielczość czasowa około 5 ms). Przed zaufaniem analizie porównaj przebieg na ekranie z wydrukiem.
- Algorytm sprawdzono na jednym prawdziwym wydruku z zegarka i na sygnałach syntetycznych. Inne marki i formaty wydruków mogą nie działać (aplikacja zgłosi, że nie znalazła przebiegu). Nie ma walidacji klinicznej.
- Przy bólu w klatce piersiowej, duszności, omdleniu lub kołataniu serca nie czekaj na analizę: skontaktuj się z lekarzem lub zadzwoń pod 112.

## Długie listy: dni, tygodnie, miesiące

Lista **Zapisane pomiary** (Ciśnienie), lista zapisów **EKG** (Badania → EKG), widok **Daty** w Badaniach oraz historia jednego parametru (powyżej 12 wyników) nie rosną w nieskończoność. Przełącznik nad listą ma trzy widoki:

- **Lata:** karty lat (zwinięte), przydatne przy wieloletniej historii.
- **Dni:** ostatnie 7 dni rozwinięte dzień po dniu, starsze pozycje w zwiniętych kartach tygodniowych.
- **Tygodnie** (od poniedziałku): same karty tygodni, najnowszy rozwinięty.
- **Miesiące:** same karty miesięcy, wszystkie zwinięte.

Karta okresu pokazuje podsumowanie (liczba pozycji, średnie ciśnienie i tętno albo zakres tętna z EKG, liczba pozycji do uwagi); dotknięcie rozwija ją i pokazuje pozycje pogrupowane dniami, z przyciskiem „Usuń”. Przycisk **Tylko podwyższone** (ciśnienie), **Tylko z oznaczeniami** (EKG) albo **Tylko poza zakresem** (badania) zostawia na liście pozycje na progu lub powyżej, albo z oznaczeniami do omówienia z lekarzem. Lista pokazuje wszystkie pomiary niezależnie od zakresu wykresu. Logika grupowania i podsumowań jest w `core/.../History.kt`.

## Badania w czasie: przegląd, mapa, porównanie

Badania mają cztery widoki: **Przegląd | Mapa | Daty | EKG**. Zostały zaprojektowane tak, żeby po latach badań łatwo było zobaczyć, co się zmieniło; część elementów pojawia się dopiero wtedy, gdy jest dość danych.

- **Przegląd:** parametry z ostatnim wynikiem, **poprzednim wynikiem**, zmianą (liczba i procent) oraz **tendencją** (od trzech wyników: „rośnie od 4 badań”, „maleje od 3 badań”, „stabilnie”, „bez wyraźnej tendencji”). Zmiana jest istotna (pogrubiona), gdy wynosi co najmniej 10% zakresu odniesienia (bez zakresu: 10% poprzedniej wartości); tendencja liczy kolejne kroki większe niż 4% zakresu w tę samą stronę. To opis liczb, nie ocena zdrowotna. Sortowanie: Grupami (w grupie alfabetycznie), A–Z, Najnowsze. Filtry: Poza zakresem, Zmienione od poprzedniego, Przypięte. Lista **„Wyniki z dnia”** pokazuje stan na wybrany dzień (ostatni wynik z tego dnia lub wcześniejszy), a „Tylko wyniki z tego dnia” tylko parametry zbadane wtedy. Gdy badania obejmują ponad rok, miniwykresy mają okno: Rok, 3 lata, Wszystko.
- **Mapa:** parametry w wierszach, dni badań w kolumnach (od najstarszego, przewijane w bok); kolor pola to ocena względem zakresu. Dotknięcie otwiera historię parametru.
- **Porównaj dni** (w Przeglądzie): skróty „Ostatnie i poprzednie”, „Ostatnie i sprzed roku”, „Ostatnie 4” albo do 4 wybranych dni; tabela ze zmianą pod nazwą parametru i filtrem „Tylko zmienione”.
- **Parametr (szczegóły):** wykres z oknem Rok | 3 lata | Wszystko, „Nałóż rok temu” (ten sam okres z poprzedniego roku jaśniejszą linią), zdanie o tendencji i o wyniku sprzed roku, przypinanie (★/☆), historia (do 12 wyników lista, dłuższa dzielona na dni, tygodnie, miesiące i lata).
- **Zakres odniesienia przy wyniku:** laboratoria i wiek zmieniają normy, dlatego wynik może mieć własny zakres (edycja wyniku → „Zakres z tego badania”; skan zapisuje go, gdy różni się od zakresu parametru). Taki wynik jest oceniany według własnego zakresu, pozostałe według zakresu parametru.
- **Daty:** wyniki według dni badań, dzielone na dni, tygodnie, miesiące i lata; w widoku „Dni” rozwinięte jest ostatnie 90 dni.

## Wykres ciśnienia w czasie

W aplikacji (od 0.23) wykres ciśnienia jest tym samym wykresem z przybliżaniem co dane z zegarka (`ui/ZoomChart.kt`, dane w `core/.../BpChart.kt`, testy `BpChartTest`). Zakres wybierasz przyciskami **7 dni, 30 dni, 90 dni, Rok, Wszystko**, a w nim przybliżasz dwoma palcami, podwójnym dotknięciem albo przyciskami −/+, przesuwasz palcem w poziomie, przyciskami ‹ › albo suwakiem z podglądem całego okresu pod wykresem. Dotknięcie punktu pokazuje pomiar (data, godzina, ciśnienie, tętno) albo średnią z okresu.

- **Szczegółowość dobiera się sama:** gdy pomiarów w widoku jest mało, każdy pomiar jest punktem; po oddaleniu linia pokazuje średnie dnia, tygodnia albo 30 dni (w podpisie także zakres skurczowego i liczba pomiarów). Pod wykresem widać, co aktualnie pokazuje linia.
- **Krzywa albo słupki** (przełącznik nad wykresem): gładkie linie skurczowego i rozkurczowego z zacienionym polem między nimi albo słupek od rozkurczowego do skurczowego dla każdego pomiaru lub okresu.
- **Progi i oznaczenia:** przerywane linie to progi podwyższonego ciśnienia z Ustawień, z wartością przy osi. Czerwony jest **pomiar na progu lub powyżej**, osobno dla skurczowego (pełny punkt) i rozkurczowego (czerwona obwódka); przy średnich: średnia na progu lub powyżej. W słupkach czerwony jest cały słupek.
- **Przyjęte leki:** pasek nad wykresem pokazuje przyjęte dawki z godziną przyjęcia (także doraźne); bliskie dawki łączą się w znacznik z liczbą, a dotknięcie pokazuje listę z godzinami i linie przez wykres. Jeśli któryś lek ma zaznaczone „Lek na ciśnienie”, pokazywane są tylko takie leki.
- **Przerwy w pomiarach:** od 3 dni bez pomiaru (`Trend.GAP_DAYS`) linia się urywa, żeby wykres nie sugerował równego przebiegu w dniach bez danych.
- **W raporcie do druku** wykres jest cięty na segmenty o szerokości strony (ok. 58, 100 lub 156 dni zależnie od długości okresu), a pod nim jest zestawienie tygodniowe (powyżej ok. 6 miesięcy: miesięczne) ze średnimi, zakresami, tętnem i liczbą pomiarów podwyższonych i niskich. Pełna lista każdego pomiaru jest tylko w raportach do 45 dni, żeby roczny wydruk miał kilka stron, a nie kilkadziesiąt.

## Ciśnieniomierz Braun ExactFit 5 Connect (Bluetooth)

Zakładka **Ciśnienie** potrafi pobierać pomiary bezpośrednio z ciśnieniomierza naramiennego **Braun ExactFit 5 Connect (BUA6350)** przez lokalny Bluetooth Low Energy (BLE) — bez konta, bez internetu i **bez kasowania pamięci urządzenia**. Karta ciśnieniomierza jest **domyślnie ukryta** (osoby bez tego modelu nie widzą dodatkowego paska); włącza się ją per osoba w **Ustawienia → Moduły aplikacji → Ciśnieniomierz Bluetooth (Braun)**.

- **Konfiguracja i szybka synchronizacja przyrostowa:** po włączeniu w Ustawieniach dotknij **Urządzenie** w karcie „Ciśnieniomierz Bluetooth”, włącz przesyłanie na ciśnieniomierzu i wybierz znalezione urządzenie (skan trwa do 60 s). Urządzenie mieści maksymalnie **60 pomiarów na użytkownika** (120 łącznie w pamięciach A i B). Zwykła synchronizacja czyta rekordy **od najnowszych** i kończy pobieranie wcześnie po napotkaniu 3 kolejnych już zapisanych wpisów (zamiast odczytywać całą pamięć za każdym razem); gdy potrzebny jest pełny odczyt, w arkuszu „Urządzenie” dostępny jest przycisk **„Pobierz całą pamięć”**. Synchronizacja nie wymaga parowania kodem ani bondingu w systemie Android; w razie rozłączenia GATT (status 19) ponawia próbę do 3 razy. Podczas pobierania działa usługa pierwszoplanowa (`connectedDevice`) z prywatnym powiadomieniem bez wartości ciśnienia ani adresu MAC oraz przyciskiem „Anuluj”.
- **Podgląd przed zapisem i deduplikacja:** przed dopisaniem do dziennika aplikacja pokazuje listę pobranych pomiarów z polami wyboru. Wcześniej zaimportowane pomiary są rozpoznawane po niezmiennym kluczu urządzenia (`originKey`) i odznaczone domyślnie (także jeśli wcześniej poprawiono notatkę lub porę pomiaru). Po zapisie dostępny jest przycisk „Cofnij”.
- **Dwie pamięci urządzenia (A i B):** w arkuszu „Urządzenie” można przypisać slot A i slot B do wybranych osób w aplikacji. Slot B ma domyślne ustawienie **„Pytaj przy synchronizacji”**, aby pomiary drugiej osoby nie dopisywały się po cichu do niewłaściwego profilu.
- **Powiązanie z dawkami leków:** przy ostatnim pomiarze i na liście pomiarów aplikacja pokazuje odhaczone dawki z okna **±60 min** (leki oznaczone w edytorze jako **„Lek na ciśnienie”** mają pierwszeństwo).
- **Nieregularny rytm serca i raporty:** bit 0 statusu urządzenia jest zapisywany jako sygnalizacja nieregularnego rytmu z etykietą **„wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)”** i trafia do listy pomiarów, podsumowania oraz szczegółów w raporcie PDF (także >45 dni) i tekście dla AI, razem z etykietą `Braun (A/B)`, znacznikiem „czas przybliżony” przy nieustawionym zegarze oraz powiązanymi dawkami leków (±60 min). Eksport CSV zawiera dodatkowe kolumny **Źródło**, **Status urządzenia** (`0xXXXX`) oraz **Nieregularny rytm (urządzenie)**. Bajty 5–6 rekordu urządzenia nie są wyświetlane ani raportowane jako ciśnienie średnie (MAP), a surowe bajty (`rawHex`) nigdy nie trafiają do raportów.
- **Bezpieczeństwo sprzętowe (`WriteBlocklist`):** aplikacja ma twardą blokadę zapisu do niebezpiecznych charakterystyk GATT — nigdy nie wysyła poleceń resetu fabrycznego, aktualizacji firmware (TI OAD / OTA), kasowania pamięci urządzenia ani zdalnego uruchamiania pomiaru.
- **Uwaga o aplikacji Braun Healthy Heart:** oficjalna aplikacja producenta kasuje pamięć ciśnieniomierza po pobraniu i może zajmować jego połączenie Bluetooth. Jeśli chcesz synchronizować pomiary tutaj, nie uruchamiaj w tym samym czasie Healthy Heart.
- **Uprawnienia Bluetooth:**
  - **Android 12 i nowszy (API 31+):** wymagane są wyłącznie uprawnienia urządzeń w pobliżu (`BLUETOOTH_SCAN` z flagą `neverForLocation` oraz `BLUETOOTH_CONNECT`), bez dostępu do lokalizacji.
  - **Android 8–11 (API 26–30):** system Android wymaga do skanowania BLE uprawnienia lokalizacji (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) oraz włączonej usługi lokalizacji w systemie (aplikacja nie odczytuje ani nie zapisuje położenia GPS).
  - Aplikacja nadal nie ma uprawnienia `INTERNET` — cała komunikacja odbywa się wyłącznie lokalnie między telefonem a ciśnieniomierzem.

## Tętno z zegarka (Health Connect)

Aplikacja może pobrać **tętno z zegarka** z Health Connect, systemowego magazynu danych zdrowotnych na Androidzie (wbudowany od Androida 14; na starszych to osobna aplikacja). Działa z każdym zegarkiem, którego aplikacja zapisuje tętno do Health Connect, np. **OnePlus Watch** (aplikacja OHealth) i **Garmin** (Garmin Connect, od wersji 5.14.1 i Androida 14). Karta jest **domyślnie ukryta**; włącza się ją per osoba w **Ustawienia → Moduły aplikacji → Tętno z zegarka (Health Connect)**, a potem na ekranie Ciśnienia dotyka **„Pobierz dane z zegarka”**.

- **Przygotowanie:** w aplikacji zegarka włącz zapis do Health Connect (OHealth: Profil → Health Connect; Garmin Connect: Ustawienia → Połączone aplikacje → Health Connect) i zezwól jej na zapis „Tętno” i „Tętno spoczynkowe”. Przy pierwszym pobraniu Asystent leków poprosi o **odczyt** tętna, tętna spoczynkowego i (gdy telefon to obsługuje) historii starszej niż 30 dni.
- **Co jest zapisywane:** tylko **dzienne podsumowania** dla każdego dnia i każdej aplikacji źródłowej: najniższe, średnie i najwyższe tętno, liczba odczytów i tętno spoczynkowe (jeśli aplikacja zegarka je zapisuje). Surowe odczyty (setki na dobę) nie są przechowywane. Dwa zegarki noszone tego samego dnia dają dwa osobne podsumowania. Kolejne pobranie odczytuje dane od dnia przed ostatnim zapisanym i zastępuje ten dzień (domyka niepełny dzień); pierwsze pobranie sięga 30 dni wstecz albo roku, gdy jest zgoda na historię.
- **Gdzie widać:** karta na ekranie Ciśnienia (ostatnie 7 dni dla każdego źródła i mały trend), raport dla lekarza i tekst dla AI w części o ciśnieniu (podsumowanie okresu i tabela do 31 ostatnich dni, z adnotacją, że tętno z nadgarstka jest orientacyjne). Aplikacja niczego nie ocenia i nic nie zapisuje do Health Connect.
- **Prywatność:** tylko odczyt, lokalnie na telefonie, bez internetu (uprawnienia INTERNET nadal nie ma). Podsumowania są w danych osoby i w kopii zapasowej (pole `hr`, zapisywane tylko gdy są dane; stare kopie bez zmian). Dostęp cofasz w Health Connect → Uprawnienia aplikacji; pobrane dane usuwa przycisk „Usuń pobrane dane” (z „Cofnij”). Ekran wyjaśnień (`HealthPrivacyActivity`) jest wymagany przez Health Connect do pokazania okna zgody.
- **Biblioteka:** `androidx.health.connect:connect-client` 1.1.0-beta01 (Apache 2.0, bez sieci). Nowsze wersje wymagają `compileSdk 36` i nowszej wtyczki Androida; aktualizacja razem z podniesieniem SDK.
- **Saturacja, HRV i oddech:** jeśli aplikacja zegarka je zapisuje (OHealth tak), pobierane są też dzienne podsumowania **saturacji (SpO₂)** z liczbą odczytów poniżej 90%, **zmienności rytmu serca (HRV, RMSSD)** i **częstości oddechu** (`core/.../Vitals.kt`, pole kopii `vitals`). W karcie i raportach są jako „Inne parametry z zegarka”, z adnotacją, że zegarek nie jest urządzeniem do rozpoznawania bezdechu; w tekście dla AI jest też tabela saturacji z ostatnich dni.
- **Widok „Dane z zegarka”:** na ekranie Ciśnienia jest kompaktowy kafelek (kilka liczb z 7 dni i liczba odchyleń); dotknięcie otwiera widok z zakładkami Przegląd, Wykresy (7/30/90 dni) i Źródła. Po otwarciu nowe dni dociągają się same, gdy zgoda już jest; przycisk „Pobierz” robi to ręcznie. W Źródłach można usunąć dane jednej aplikacji i pomijać ją przy pobieraniu (np. odinstalowany Braun Healthy Heart, którego wpisy zostają w Health Connect).
- **Odchylenia i możliwe przyczyny:** przy wartości poza typowym zakresem albo wyraźnej zmianie względem własnej średniej (tętno spoczynkowe +5/min, HRV −10%) widać listę możliwych przyczyn ze źródłem (Mayo Clinic: Bradycardia, Tachycardia, Hypoxemia; American Lung Association; Harvard Health), z dopiskiem „do omówienia z lekarzem”. To wiedza ogólna, nie rozpoznanie.
- **Doba i przybliżanie:** zakładka „Doba” pokazuje surowe odczyty tętna z Health Connect z dnia, 3 albo 7 dni (pobierane na żywo, niezapisywane) w przedziałach dobieranych do przybliżenia (od 1 minuty do 2 godzin), z pomiarami ciśnienia (◆) i przyjętymi dawkami leków (●) w pasku nad wykresem (bliskie zdarzenia łączą się w znacznik z liczbą), statystykami (noc i dzień, najniższe 30 minut, czas powyżej 100 i poniżej 50/min) i tętnem z zegarka w chwili każdego pomiaru ciśnienia. Wykresy w „Dobie” i „Trendach” przybliża się dwoma palcami, podwójnym dotknięciem albo przyciskami +/−, przesuwa palcem w poziomie, przyciskami ‹ › albo suwakiem z podglądem całego okresu pod wykresem; dotknięcie pokazuje wartość. Przełącznik **Krzywa / Słupki** nad wykresem: gładka krzywa średnich z gradientem (monotoniczna, przechodzi przez prawdziwe wartości i nie dorysowuje górek) albo słupki od najniższej do najwyższej wartości z kreską średniej. Trendy z 90 dni i roku grupują się w tygodnie i okresy 30-dniowe, a po przybliżeniu pokazują pojedyncze dni. „Doba” otwiera się na godzinach z odczytami i zdarzeniami, „Całość” pokazuje cały okres. Okno, podziałkę osi i szczegółowość liczy `core/.../ChartMath.kt` (testy `ChartMathTest`). Przegląd liczy też zależność ciśnienia skurczowego i tętna spoczynkowego z 30 dni (korelacja Pearsona, konwencja Cohena; korelacja nie oznacza przyczyny).
- **Analiza i wykresy:** widok (oraz raport dla lekarza i tekst dla AI) porównuje ostatnie 7 dni z typowymi zakresami dla dorosłych ze źródłami (tętno spoczynkowe 60–100/min, Mayo Clinic; saturacja 95–100%, poniżej 90% niska, Mayo Clinic; oddech 12–20/min, American Lung Association) i z własną średnią z 4 poprzednich tygodni, opisuje rozbieżność między zegarkami i pokazuje wykresy z pasmem typowego zakresu (`core/.../WatchAnalysis.kt`). Średnie tętno dobowe i HRV nie mają jednej normy, więc dla nich jest tylko porównanie z własną średnią. To opis liczb z kontekstem, nie rozpoznanie.
- **Tekst dla AI:** gdy w okresie są dane z zegarka, tekst ma tabelę „dzień po dniu” (ciśnienie obok tętna, saturacji, oddechu i HRV), spostrzeżenia z możliwymi przyczynami (oznaczone **ODCHYLENIE**), zasadę dla modelu (dane orientacyjne; szukaj zależności z ciśnieniem i lekami, wskaż badania do rozważenia z lekarzem, bez rozpoznań) i nagłówek odpowiedzi `## Dane z zegarka`.
- **Bezdech:** Health Connect nie ma typu danych na bezdech ani ocenę jego ryzyka, więc ta informacja z OHealth nie trafia do aplikacji (zostaje w aplikacji zegarka).
- **Na później:** Garmin zapisuje też wagę i tkankę tłuszczową; ich odczyt to osobna zmiana.

## Kilka osób w jednej aplikacji

Pod nazwą aplikacji w nagłówku jest wybór osoby (kółko z inicjałem i imię). Dotknięcie pokazuje listę osób, „Dodaj osobę” i „Zarządzaj osobami” (Ustawienia → Osoby). Każda osoba ma **osobne** leki, odhaczenia, ciśnienie, badania, EKG, analizy AI, ustawienia raportów, kontrole i dziennik cyklu, więc raporty (dla lekarza i dla AI), badania i wszystkie wykresy zawsze dotyczą wybranej osoby. Wspólne są tylko wygląd (motyw), blokada aplikacji i ustawienia automatycznej kopii. Do 8 osób.

- **Kopie zapasowe** (zwykła, zaszyfrowana hasłem, „Kopiuj JSON”, automatyczna do folderu) domyślnie zawierają wszystkie osoby. W Ustawienia → Kopie zapasowe i dane można wybrać **tylko niektóre osoby** (np. żeby przenieść dane jednej osoby na jej telefon); wtedy wspólny dziennik cyklu jest dołączany do osoby, która z niego korzysta. Automatyczna kopia do folderu zawsze obejmuje wszystkich.
- **Wczytywanie kopii na innym telefonie:** zainstaluj aplikację, wybierz Ustawienia → Kopie zapasowe i dane → „Wczytaj kopię z pliku” (pasuje do kopii wszystkich albo wybranych osób, także zaszyfrowanej). Na świeżej aplikacji jest jedno „Wczytaj kopię”. Gdy w aplikacji już ktoś jest, okno wylicza osoby z pliku i daje wybór: **„Dodaj osoby z pliku”** (niczego nie usuwa; powtórzone imię dostaje dopisek „(z pliku)”, limit 8 osób, po dodaniu otwiera się dodana osoba, a jej przypomnienia o lekach działają od razu na tym telefonie) albo **„Zastąp wszystkie dane”** (usuwa osoby z telefonu; można to od razu wycofać przyciskiem „Cofnij”, po cofnięciu aktywna jest pierwsza osoba). Starsza wersja aplikacji wczyta z kopii pierwszą osobę. **Uwaga:** „Zapisz JSON” i „Kopiuj JSON” nie szyfrują danych. Plik, który wysyłasz komuś albo do chmury, rób jako zaszyfrowaną kopię, a hasło przekaż osobno. Nazwy plików nie zawierają imion (JSON: `leki-kopia-RRRR-MM-DD[-wybrane].json`).
- **Przypomnienia** działają dla wszystkich osób; przy więcej niż jednej osobie tytuł powiadomienia zaczyna się od imienia.
- **Wspólny dziennik cyklu:** Ustawienia → Moduł Cykl → „Czyj dziennik”: osoby mogą współdzielić jeden dziennik (wpisy zmieniane przez jedną są widoczne u drugiej). Dane są zapisane u osoby-właściciela; raporty i „Podsumowanie cyklu” korzystają z dziennika wspólnego. Działa w jednej aplikacji na jednym telefonie; między dwoma telefonami nie ma synchronizacji (aplikacja nie ma sieci), można przenosić plik dziennika lub kopię zapasową.
- **Przeniesienie dziennika cyklu:** Ustawienia → Osoby → „Przenieś do: …” (gdy wybrana osoba ma dziennik, a inna go nie ma).
- **Widżet ciśnienia** pokazuje ostatni pomiar wybranej w tej chwili osoby. **Powrót do starszej wersji aplikacji** (sprzed obsługi osób) pokazuje tylko pierwszą osobę (plik `state.json`); dane pozostałych osób zostają w plikach i wracają po ponownej aktualizacji.
- **Pamięć:** dane każdej osoby w osobnym pliku w pamięci aplikacji (`state.json` dla pierwszej, `state-p2.json`… dla kolejnych, lista w `profiles.json`); przy pierwszym uruchomieniu powstaje zapas `state.przed-osobami.json`. Uszkodzony plik osoby jest odkładany obok jako `*.uszkodzony.json`, osoba startuje pusta, a jej pustego stanu nie zapisują zmiany automatyczne; automatyczna kopia zapasowa czeka na decyzję (wczytanie kopii albo „Zaczynam od nowa” na ekranie Leki). Wczytanie kopii zapisuje najpierw nowe pliki i listę osób, a stare pliki osób kasuje dopiero na końcu (zapas `state.przed-osobami.json` zostaje do usunięcia pierwszej osoby albo „Usuń wszystkie dane”). Logika magazynu osób (odczyt z odtwarzaniem, wczytanie kopii, dopisywanie osób) jest w `core` (`Profiles`) z testami.
- **Prywatność:** dane zdrowotne (także osób trzecich) nigdy nie trafiają do repozytorium; do GitHuba idzie tylko kod i zmyślone dane testowe. Kopie zapasowe szyfruj hasłem.

## Moduł „Cykl” (opcjonalny)

Ustawienia → **Moduł Cykl** → Widoczny pokazuje zakładkę **Cykl** na dolnym pasku (domyślnie moduł jest ukryty; ukrycie nie kasuje danych). To dziennik cyklu: szybkie zapisy dnia, kalendarz, prognoza następnego okresu i okna płodnego (statystyczna, nie jest antykoncepcją ani diagnozą), wykresy długości cykli, raport tekstowy dla lekarza lub AI.

- **Jak jest zrobiony:** gotowa strona HTML bez zależności (`cykl/`, ze źródłami, testami i opisem) otwierana w WebView bez dostępu do sieci. Plik wchodzący do APK to `app/src/main/assets/cykl/cykl.html` (wynik `npm run build` w `cykl/`; CI sprawdza zgodność ze źródłami). Dołożone są `host.js` (most do aplikacji) i `host.css` (wygląd aplikacji).
- **Dane:** baza (`entries`, `cycles`, `settings`) jest w pamięci aplikacji i **wchodzi do kopii zapasowej** (sekcja `cykl`), także zaszyfrowanej i automatycznej. Raport CSV **nie zawiera** danych cyklu, a raporty dla lekarza i AI tylko opcjonalne „Podsumowanie cyklu” (domyślnie wyłączone, bez wpisów intymnych). Dane zdrowotne nie opuszczają telefonu.
- **Import z pliku:** najpewniej w Ustawienia → Moduł Cykl → **Wczytaj plik z dziennikiem (JSON)** (systemowy wybór pliku, wybór Połącz / Zastąp, Cofnij); to samo można w module (Dane → Import): wybór pliku JSON (np. kopia z poprzedniej aplikacji do cyklu o tym samym formacie) albo wklejenie; potem „Połącz” (dodaje nowe wpisy) lub „Zastąp wszystko” (poprzednia wersja zostaje jako zapas). Plik przykładowy z zmyślonymi danymi: `core/src/test/resources/fixtures/cykl-przyklad.json`.
- **Eksport całej bazy:** Ustawienia → Moduł Cykl → **Zapisz całą bazę do pliku (JSON)** albo w module Dane → Pobierz kopię (JSON); system pyta, gdzie zapisać plik. Kopia całej aplikacji z lekami i cyklem: Ustawienia → Kopie zapasowe i dane.
- **Wpisy intymne:** „Stosunek”, „Zabezpieczone” i „Solo — partner/ka” są tylko w dzienniku i w kopii zapasowej. Wpisy solo nigdy nie trafiają do raportów (ani do raportu w module, ani do raportu dla lekarza czy AI w aplikacji); raport tekstowy w module zawiera informacje o stosunkach (liczbę i daty) **tylko po zaznaczeniu** „Dołącz informacje o stosunkach” (domyślnie wyłączone). Nie trzeba osobnej osoby do takich zapisów: prowadzi się je w dzienniku danej osoby.
- **Raport dla lekarza z wykresami cyklu:** opcja „Podsumowanie cyklu” w Raporcie dodaje sekcję z tabelą ostatnich 12 cykli i trzema wykresami do druku (długość cyklu na tle zakresu 24–38 dni, czas krwawienia, zmiana względem poprzedniego cyklu); skrót w Ustawieniach → Moduł Cykl. Zakresy odniesienia są tylko oznaczeniem, bez rozpoznania.
- **W raportach:** opcjonalne „Podsumowanie cyklu” (raport dla lekarza i dla AI, domyślnie wyłączone): długości cykli, mediana, rozrzut, ostatni początek okresu, choroby i leki wpisane w module. Wpisy intymne nie wchodzą do raportów.
- **Okno płodne w kalendarzu:** okno płodne to ok. 6 dni kończących się w dniu owulacji (plemniki żyją do 5 dni, komórka jajowa ok. doby; Wilcox i wsp., NEJM 1995, BMJ 2000; Dunson i wsp. 2002). Kolor dnia: **wysokie ryzyko (szczyt okna)** = co najmniej 50% prawdopodobieństwa, że dzień jest w oknie; **okno płodne (możliwe)** = 20–50% albo dzień z zakresu **metody kalendarzowej**; reszta „okno mało prawdopodobne” (poczęcie nigdy nie jest wykluczone). Metoda kalendarzowa (od 6 zapisanych cykli, jak w wytycznych: najkrótszy cykl − 18 do najdłuższy − 11, np. Mayo Clinic, Family Planning Handbook; przy cyklach 26–32 dni dni 8–19 metody dni standardowych) liczy się od ostatniego startu okresu i oznacza dni jako co najmniej „możliwe”: **przy nieregularnych cyklach obejmuje większość cyklu, bo wytyczne nie pozwalają wtedy wskazać bezpiecznych dni** (w jednym z badań tylko ok. 30% kobiet miało okno w „typowych” dniach 10–17). Wysokość słupka w pasku 21 dni to względna szansa poczęcia przy stosunku w danym dniu. Bez historii (mniej niż 3 cykle) i bez testu LH szczyt okna nie jest pokazywany jako „wysokie ryzyko”. W okołomenopauzie (46+) owulacja i ciąża nadal są możliwe, a metody oparte na kalendarzu są wg wytycznych (CDC US MEC) „z ostrożnością”: prognoza jest wtedy mniej pewna, a progu ryzyka nie obniżamy. Prognoza nie jest antykoncepcją.
- **Moduły aplikacji (Ustawienia → Moduły aplikacji):** każda osoba może ukryć zakładki Ciśnienie, Badania i Cykl (Leki i Raport są zawsze). Ukrycie niczego nie kasuje, a ukryty moduł nie wchodzi do raportów dla lekarza i AI (także podsumowanie Cyklu), a eksport CSV ukrytego modułu jest tylko, gdy są w nim dane; widżet pokazuje wtedy „Moduł ukryty w Ustawieniach”.
- **Szczegóły dnia** (dotknięcie dnia w kalendarzu, „Więcej…”) otwierają się jako osobna strona z paskiem „‹ Wróć / Zapisz” u góry, a nie arkusz przypięty do dołu (na telefonie widać było tylko wąski pasek).
- **Wiek i tryb prognoz (Wykresy → Wiek; Dane → Tryb prognoz):** pasma 18–25, 26–41, 42–45, **46–50** i **powyżej 50 lat**. Do 45. roku życia obowiązują progi FIGO 2018 (regularność ≤7 dni w wieku 26–41, ≤9 dni w 18–25 i 42–45). **Po 45. roku życia regularność nie jest oceniana**, bo duża zmienność cykli jest wtedy częsta (okołomenopauza); rozkłady długości cyklu i fazy lutealnej są szersze, a pewność prognozy ograniczona (46–50: najwyżej średnia, po 50.: niska). Wskazówka STRAW+10 (wczesna faza przejściowa: powtarzająca się różnica ≥7 dni między cyklami; późna: przerwa ≥60 dni; menopauza: brak miesiączki ponad 12 miesięcy) pojawia się jako kryterium dla osób od 42 lat, u młodszych jako neutralny opis częstych przyczyn (PCOS, tarczyca, stres, masa ciała, leki). **Krwawienie po ponad 12 miesiącach bez miesiączki** zawsze trafia do listy „do gabinetu”. Tryby: „Antykoncepcja hormonalna” wyłącza prognozy płodności i wskazówkę STRAW (okresy są nadal prognozowane), „Ciąża, połóg lub karmienie” wyłącza wszystkie prognozy i flagi braku miesiączki. W wieku 46+ ekran Dziś przypomina, że poczęcie jest nadal możliwe i że antykoncepcję zwykle zaleca się do 12 miesięcy bez miesiączki po 50. roku życia (do 24 miesięcy przed 50.): do omówienia z lekarzem.
- **Algorytmy po przeglądzie medycznym:** poziomy w kalendarzu wynikają z prawdopodobieństwa, że dzień należy do okna płodnego i z metody kalendarzowej (patrz „Okno płodne” wyżej); „pewność wysoka” dopiero od 6 cykli; „Okres się spóźnia” liczone od końca własnego 80% zakresu cykli (nie od mediany), a przy teście LH od prognozy opartej na owulacji; gdy historia nie ma tak długich cykli, jest „Brak prognozy” zamiast sztucznej prognozy; test LH liczy się, jeśli nie wypada w trakcie miesiączki i tuż po niej ani w ostatnich 9 dniach cyklu (przy kilku seriach: ostatnia seria). FIGO: pojedynczy cykl poza 24–38 dni nie jest flagą (dopiero 2 z ostatnich 6 albo mediana poza zakresem), regularność oceniana od 6 cykli, dane z ostatnich 12 miesięcy, plamienia poza okresem dopiero gdy powtarzają się w różnych cyklach, obfite krwawienie to obfitość 4–5 przez co najmniej 2 dni albo skrzepy w co najmniej 2 miesiączkach, dodatni test ciążowy liczy się 100 dni, zaprzeczenie „brak anemii” nie jest anemią. Trend (wydłużanie/skracanie) pokazywany dopiero od 6 cykli i po teście Manna–Kendalla. Wszystkie ekrany przypominają, że prognoza nie jest antykoncepcją ani dowodem ciąży lub jej braku.
- **Nowe cykle poniżej 15 dni** (podwójny wpis startu) są scalane z pierwszym, jak w raporcie z aplikacji.
- **Wyłączenie:** Ustawienia → Moduł Cykl → Ukryty (dane zostają) albo „Usuń dane modułu Cykl”.
- **Zmiany w module:** edytuj `cykl/src`, uruchom `npm test` (Node ≥ 22.18), skopiuj `cykl/dist/cykl.html` do `app/src/main/assets/cykl/cykl.html`.

## Automatyczna kopia do folderu

Ustawienia → Kopie zapasowe i dane → **Automatyczna kopia do folderu**. Wybierasz folder przez systemowe okno (aplikacja nie dostaje uprawnień do całej pamięci, a nadal nie ma uprawnienia INTERNET). Po zmianie danych, gdy minął wybrany odstęp (codziennie albo co tydzień), w tle powstaje plik `asystent-lekow-kopia-RRRR-MM-DD.json` (z szyfrowaniem: `….zaszyfrowana.json`); zostaje 7 ostatnich. Zalecane jest szyfrowanie hasłem: w folderze synchronizowanym z chmurą leżą dane zdrowotne. Hasło jest przechowywane na telefonie zaszyfrowane kluczem z Android Keystore (poza kopią i plikiem); jeśli je zgubisz, plik nie otworzy się nigdzie. Plik wczytujesz tak jak każdą inną kopię (Wczytaj kopię z pliku). Ustawienia tej funkcji są tylko na tym telefonie i nie trafiają do kopii. Gdy zapis się nie powiedzie (np. folder usunięty, brak miejsca), ekran pokazuje komunikat, a przycisk „Zrób teraz” próbuje jeszcze raz.

## Analiza AI jako uzupełnienie raportu dla lekarza

Odpowiedź modelu AI na „Raport dla AI” (patrz wyżej) możesz wkleić do aplikacji i dołączyć do raportu dla lekarza.

0. Najkrócej: w aplikacji AI wybierz **Udostępnij → Asystent leków** (albo otwórz zapisany plik `.md` przez „Otwórz w”), a edytor analizy otworzy się z gotowym tekstem.
1. W zakładce **Raport → Dla lekarza** włącz pigułkę **Analiza AI** i wybierz **Wklej odpowiedź AI** (albo link pod raportem w karcie „Dla AI”). Przycisk **Wklej ze schowka** wstawia tekst, a **Wczytaj z pliku** wczytuje odpowiedź zapisaną jako plik **Markdown (.md)** albo tekstowy (.txt), do 1 MB. Aplikacja rozpoznaje kodowanie (UTF-8 z BOM lub bez, UTF-16, a w razie potrzeby Windows-1250 ze starszych edytorów), ujednolica znaki końca linii i podpowiada tytuł (pierwszy nagłówek `# …` albo nazwa pliku). Pliki binarne i kopie zapasowe są odrzucane z wyjaśnieniem, a gdy w polu jest już tekst, aplikacja pyta, czy go zastąpić. Tekst można też wpisać lub poprawić ręcznie.
2. Wzory LaTeX i Markdown (nagłówki, listy, tabele, pogrubienia, cytaty) są w raporcie porządkowane do zwykłego tekstu, np. `$2{,}8\text{ mmol/l}$` wychodzi jako „2,8 mmol/l”.
3. **Skracanie:** tekst jest dzielony na sekcje według nagłówków; każdą można wyłączyć. Przy długim tekście aplikacja od razu zostawia tylko sekcje o podsumowaniu, sprawach pilnych, wnioskach, zaleceniach i pytaniach do lekarza. Przyciski „Tylko podsumowanie i pytania” oraz „Całość” przełączają to jednym ruchem.
4. W raporcie analiza jest na końcu, z nagłówkiem „Uzupełnienie: analiza lekarsko-farmaceutyczna (AI)” i adnotacją, że to tekst wygenerowany przez AI na podstawie danych z aplikacji, a nie ocena lekarska.
5. Analizy zapisują się **w kopii zapasowej** (także zaszyfrowanej) razem z pozostałymi danymi. Można mieć kilka (np. z różnych dat) i wybierać, która trafia do raportu. **Usuwanie:** przycisk **Usuń** przy analizie na liście w Raporcie (albo „Usuń tę analizę” na dole okna edycji); komunikat ma „Cofnij”. Lista jest widoczna także przy wyłączonej pigułce „Analiza AI”. Starsze kopie bez analiz wczytują się normalnie.

## Badania opisowe i obrazowe

W **Badania → Opisowe** zapisujesz badania, których wynikiem jest opis słowny, i zdjęcia z nich: USG, tomografię, rezonans, RTG, endoskopię, echo serca i inne. Pola: rodzaj, data, tytuł, miejsce, opis, wnioski, do 8 zdjęć. **Wczytaj opis ze zdjęcia lub PDF** odczytuje tekst wyniku na telefonie (bez sieci); tekst jest porządkowany: wiersze są układane w kolejności czytania (także przy lekko pochylonym zdjęciu), sklejane w akapity, „Wnioski” trafiają do osobnego pola, znikają nagłówek placówki, podpis lekarza i wiersze z numerem PESEL, a tytuł, rodzaj i data badania są uzupełniane z nagłówka w nowym badaniu. To heurystyka i OCR może mylić znaki, więc **sprawdź tekst przed zapisem**; opisy zapisane wcześniej poprawisz przyciskiem „Uporządkuj podział wierszy”. Zdjęcia z galerii są domyślnie **poprawiane automatycznie** (znalezienie ciemnych kadrów badania na jasnym tle, wyprostowanie, przycięcie do kadrów z marginesem, rozciągnięcie kontrastu; przełącznik w edytorze, a dla zapisanego zdjęcia przycisk „Przytnij i wyprostuj automatycznie”), a potem pomniejszane (dłuższy bok 1280 px, JPEG) i zapisywane w aplikacji oraz w kopii zapasowej (do ok. 4,5 MB na osobę i ok. 7,5 MB dla wszystkich osób razem, żeby kopia całości dała się wczytać); **nie dodawaj zdjęcia strony z imieniem i PESEL**, bo zdjęcia nie są czyszczone. Badanie można **edytować** (dotknięcie albo „Edytuj” na liście: wszystkie pola, dodawanie i usuwanie zdjęć, podpisy) i **usunąć** („Usuń” na liście albo na dole edytora; komunikat ma „Cofnij”, które przywraca też wybór do raportów).

- **Raport dla lekarza** (Raport → pigułka „Badania opisowe i obrazowe”): opis, wnioski i zdjęcia jako miniatury, z adnotacją, że to opisy osoby, a nie ocena aplikacji.
- **Tekst dla AI** (ta sama pigułka w karcie „Dla AI”): sam opis i wnioski, bez zdjęć, z informacją o liczbie zdjęć; polecenie mówi modelowi, że obrazów nie widzi i nie ma stawiać rozpoznań. Numery PESEL są z tekstu zawsze usuwane, a gdy imię nie ma trafić do tekstu dla AI, znikają też wiersze „Pacjent:” i imię z nazwiskiem osoby (także odmienione).
- **Wybór:** lista z polami wyboru, wspólna dla obu raportów. Bez wyboru do raportu trafia do 5 najnowszych badań z okresu; po zaznaczeniu tylko zaznaczone, niezależnie od daty. Pigułki są domyślnie wyłączone.
- Aplikacja niczego nie ocenia ani nie interpretuje (ani opisów, ani obrazów). Konspekt i decyzje: `docs/plan-badania-opisowe.md`.

## Dodawanie wyników ze zdjęcia lub PDF

W zakładce **Badania** przycisk **Skanuj wyniki** otwiera wybór źródła: **aparat**, **galeria** (jedno lub kilka zdjęć albo zrzutów ekranu) albo **plik PDF** (także skany w PDF, do 12 stron).

1. Aplikacja rozpoznaje tekst na telefonie (ML Kit, model dołączony do aplikacji). Zdjęcia i pliki są przetwarzane w pamięci, nie są zapisywane ani nigdzie wysyłane, a aplikacja nie ma uprawnienia INTERNET.
2. Z położenia tekstu składa wiersze tabeli i odczytuje nazwę badania, wynik, jednostkę i zakres odniesienia. Obsługuje układ tabeli, listy („Potas: 4,2 mmol/l (3,5 - 5,1)”) i „nazwa nad wynikiem”. Rozpoznaje datę pobrania (pomija datę urodzenia) i dopasowuje parametry do tych z aplikacji: zna polskie nazwy i skróty (np. Potas, K, Sód, Na, HGB, WBC, TSH, CRP, cholesterol HDL i LDL), a nieznane proponuje jako nowe parametry razem z zakresem z dokumentu. Gdy OCR przekręci nazwę, parametr jest zgadywany po jednostce i zakresie odniesienia i oznaczany do sprawdzenia.
3. **Ekran sprawdzania** pokazuje każdy wynik z oryginalnym wierszem. Możesz poprawić wartość, zmienić parametr, odznaczyć wiersz i ustawić datę. Aplikacja ostrzega, gdy jednostka różni się od zapisanej w aplikacji (np. mg/dl zamiast mmol/l: taki wynik jest domyślnie odznaczony), gdy wynik z tego dnia już istnieje, gdy zmiana względem poprzedniego wyniku jest podejrzanie duża (pomyłka w przecinku) i gdy w wyniku jest „<” lub „>”.
4. Dopiero po kliknięciu **Zapisz** wyniki trafiają do dziennika (z dopiskiem „ze skanu”). Istniejący wynik z tego samego dnia jest zastępowany.

Wskazówki: cała tabela w kadrze, tekst poziomo, bez cienia i odblasków. PDF pobrany z laboratorium daje zwykle lepszy rezultat niż zdjęcie. Na ekranie sprawdzania zawsze porównaj wartości z oryginałem: rozpoznawanie tekstu bywa niedokładne. Jeśli coś się nie rozpoznaje, w sekcji „Rozpoznany tekst” można skopiować to, co aplikacja zobaczyła.

## Pobranie APK z GitHuba

Najnowszy APK jest w zakładce **Releases** repozytorium, w wydaniu **Asystent leków <wersja> (kompilacja N)** (sekcja **Assets**: plik `asystent-lekow-<wersja>.apk` i suma kontrolna `.sha256`). Wydanie testowe (prerelease) z tagiem `v<wersja>-b<N>` powstaje przy wypchnięciu na gałąź domyślną albo tag `v*`, a z gałęzi roboczej (`feat/`, `fix/`) tylko na żądanie: **Actions → Zbuduj APK → Run workflow**, wybierz gałąź i zaznacz „Opublikuj wydanie testowe”. Zostaje 5 ostatnich. Wydanie o `versionCode` niższym od najwyższego opublikowanego nie jest publikowane (strażnik w CI). Build sprawdza w gotowym APK numer i nazwę wersji (nie niższy niż 1000000, zgodny ze wzorem i z `gradle.properties`); błędne automatyczne wydanie można usunąć ręcznie: Run workflow z polem „delete_tag” (np. `v0.14.4-preview-b115`). Ten sam plik jest też w artefakcie przebiegu **Actions → Zbuduj APK**.

Instalacja: skopiuj APK na telefon i otwórz go (Android poprosi o zgodę na instalację z nieznanych źródeł dla przeglądarki lub menedżera plików). Wymagany Android 8.0 lub nowszy.

## Przenoszenie danych z wersji 0.2 (Capacitor)

Wersja 0.3 ma inny identyfikator (`pl.asystent.leki`), więc instaluje się **obok** starej i niczego jej nie kasuje.

1. W starej aplikacji: **Ustawienia → Kopie zapasowe i dane → Zaszyfrowana kopia** (albo Pobierz JSON) i zapisz plik.
2. W nowej aplikacji: **Ustawienia → Kopie zapasowe i dane → Wczytaj kopię z pliku**, wybierz plik (przy zaszyfrowanym wpisz hasło).
3. Włącz przypomnienia w **Ustawienia → Przypomnienia o lekach** (Android poprosi o zgodę na powiadomienia). Przycisk **„Wyślij testowe powiadomienie”** też o nią prosi i wysyła dwa powiadomienia: od razu oraz po kilku sekundach z alarmu. Gdy przychodzi tylko pierwsze, zezwól aplikacji na pracę w tle i autostart (Realme, Oppo, Xiaomi: Ustawienia aplikacji w telefonie → Bateria).
4. Dopiero gdy wszystko się zgadza, odinstaluj starą aplikację.

Format kopii (wersja 3) jest taki sam we wszystkich wersjach. Starsze pliki (wersje 1 i 2 aplikacji sprzed Androida) nie są już obsługiwane.

## Budowanie lokalnie

Wymagane: Java 21 i Android SDK (`ANDROID_HOME`).

```
./gradlew checkChangelog :core:test :app:assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`. Numer wersji jest w `gradle.properties` (`appVersionName`), a numer kompilacji (`versionCode`) to `numer wersji * 1000 + numer przebiegu CI (mod 1000)`, gdzie numer wersji to `major*10000 + minor*100 + patch` (0.14.5-preview i przebieg 101 dają 1405101). Workflow podaje `-PbuildNumber=<przebieg>`; lokalnie przebieg to 0, więc numer jest niższy niż w CI dla tej samej wersji i APK z Releases instaluje się na wierzch lokalnej kompilacji. `-PversionCode=N` nadpisuje całość. Przebieg jest brany modulo 1000: po 1000 przebiegach w obrębie jednej wersji podbij wersję.

**Wersja testowa instalowana obok głównej (`obok`):** polecenie `./gradlew :app:assembleObok` buduje `app/build/outputs/apk/obok/app-obok.apk` (w CI osobny artefakt `asystent-lekow-apk-obok`). Ma osobny identyfikator `pl.asystent.leki.obok`, etykietę **„Leki (Test)”** i niebieskie tło ikony, więc instaluje się równolegle obok głównego `Asystenta leków` z odseparowaną pamięcią danych i bez konfliktu podpisu; można w niej bezpiecznie wczytać kopię zapasową lub dane przykładowe.

Samą logikę (moduł `core`) można budować i testować bez Androida: `./gradlew :core:test` w projekcie zawierającym tylko ten moduł.

## Aktualizacja aplikacji

Nowy APK instaluje się **na wierzch** (bez odinstalowywania) i dane zostają, ale tylko wtedy, gdy każda wersja jest podpisana **tym samym kluczem**. Dlatego workflow podpisuje APK stałym kluczem z sekretu repozytorium `DEBUG_KEYSTORE_BASE64`. Build przekazuje plik klucza do Gradle jawnie i po zbudowaniu sprawdza, że podpis APK zgadza się z tym kluczem (gdy się nie zgadza, przebieg kończy się błędem). Bez sekretu każdy przebieg generuje nowy klucz i Android odmawia aktualizacji (workflow ostrzega o tym, a opis wydania zawiera uwagę).

### Stały klucz podpisu (jednorazowa konfiguracja)

1. Wygeneruj klucz (albo użyj gotowego pliku `.keystore`):

   ```
   keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey \
     -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Asystent lekow,O=Asystent lekow,C=PL"
   base64 -w0 debug.keystore
   ```

2. Wynik `base64` wklej w repozytorium: **Settings → Secrets and variables → Actions → New repository secret**, nazwa `DEBUG_KEYSTORE_BASE64`.
3. **Zachowaj kopię klucza** (plik albo napis base64) w menedżerze haseł, poza repozytorium. Bez niego nie da się podpisać aktualizacji tym samym podpisem, a zgubienie klucza oznacza jednorazową reinstalację aplikacji (z kopii zapasowej danych). Klucz nigdy nie może trafić do repozytorium (`*.keystore` jest w `.gitignore`, a repozytorium jest publiczne).
4. Po poprawnej konfiguracji opis każdego wydania zawiera linię „Podpis: stały klucz” z odciskiem certyfikatu (SHA-256). Ten odcisk ma być taki sam w każdej wersji.

**Klucz release (opcjonalnie, zalecane przed Google Play):** ustaw sekrety `LEKI_RELEASE_KEYSTORE_BASE64` (plik `.jks` w base64), `LEKI_KEYSTORE_PASSWORD`, `LEKI_KEY_ALIAS` i `LEKI_KEY_PASSWORD`. Gdy są ustawione, mają pierwszeństwo przed `DEBUG_KEYSTORE_BASE64`. Lokalnie te same nazwy działają jako zmienne środowiskowe (z `LEKI_KEYSTORE_PATH` zamiast base64) albo jako `-P...`. **Uwaga:** zmiana klucza oznacza, że APK nie zainstaluje się na wierzch wersji podpisanej kluczem debug (trzeba odinstalować aplikację po zrobieniu kopii). Wydania są publikowane z gałęzi domyślnej i z tagów `v*`, a z gałęzi roboczych tylko po ręcznym uruchomieniu workflow z zaznaczonym „Opublikuj wydanie testowe”.

Przy **pierwszym** przejściu na stały klucz trzeba raz odinstalować dotychczasową aplikację, bo była podpisana innym, przypadkowym kluczem: najpierw zrób kopię (Ustawienia → Kopie zapasowe i dane), potem odinstaluj, zainstaluj nową wersję i wczytaj kopię. Później aktualizacje wchodzą na wierzch.

### Aktualizacje przez Obtainium

[Obtainium](https://obtainium.imranr.dev/) sprawdza wydania w GitHubie i instaluje aktualizacje. Każda kompilacja opublikowana jako wydanie (gałąź domyślna, tag albo ręczne uruchomienie) ma własne wydanie z unikalnym tagiem w postaci `v<wersja>-b<numer>` (np. `v0.5.1-preview-b16`), więc Obtainium widzi każdą nową kompilację. Zostaje 5 ostatnich wydań kompilacji, starsze są usuwane automatycznie.

1. W Obtainium: **Dodaj aplikację**, adres `https://github.com/Jack4B/leki`.
2. Włącz **Uwzględniaj wersje wstępne** (Include prereleases), bo wydania są oznaczone jako testowe.
3. Jeśli Obtainium zgłosi brak APK w najnowszym wydaniu, włącz „Wróć do starszych wydań” (fallback to older releases) albo ustaw filtr tytułów wydań `^Asystent` (wydanie „Zrzuty ekranów” zawiera tylko obrazki).
4. Pierwszą instalację zrób przez Obtainium, ale pamiętaj o jednorazowej reinstalacji z poprzedniego punktu, jeśli masz zainstalowaną wersję podpisaną innym kluczem.

## Wydanie aplikacji (procedura)

Dziś dystrybucja jest prywatna: GitHub Releases i Obtainium (opis wyżej). Do publicznego wydania w sklepie potrzeba więcej. Poniższa lista jest przeglądem; wymagania sklepów się zmieniają, więc przed zgłoszeniem sprawdź aktualne zasady w Play Console.

**Co jest gotowe:** stałe `applicationId` (`pl.asystent.leki`), rosnący `versionCode` (wersja i numer przebiegu CI), `targetSdk 35`, 64-bitowe biblioteki (arm64-v8a), brak uprawnienia INTERNET (sprawdzane w CI), `allowBackup=false`.

**Google Play (kolejność):**
1. Konto w Google Play Console (jednorazowa opłata, weryfikacja tożsamości). Konta osobiste założone w ostatnich latach muszą przed publikacją przejść **zamknięty test** (kilkanaście osób przez 14 dni).
2. **Własny klucz wysyłkowy (upload key)** zamiast klucza debug. Klucz o haśle „android” jest tylko do instalacji prywatnej. Klucz wygeneruj osobno, z silnym hasłem, i trzymaj poza repozytorium; w Play włącz Play App Signing.
3. **Plik AAB** (`./gradlew :app:bundleRelease`) zamiast APK. Warto włączyć minifikację R8 i sprawdzić aplikację po niej (teraz jest wyłączona).
4. **Uprawnienie `USE_EXACT_ALARM`** z manifestu nie przejdzie weryfikacji dla przypomnień o lekach (Play dopuszcza je dla budzików i kalendarzy). Do Play trzeba użyć `SCHEDULE_EXACT_ALARM` z deklaracją albo alarmów niedokładnych.
5. **Polityka prywatności** pod publicznym adresem (wymagana przy danych zdrowotnych, także gdy zostają na telefonie), formularz **Bezpieczeństwo danych** (aplikacja nie zbiera i nie wysyła danych), **deklaracja aplikacji zdrowotnych**, klasyfikacja treści.
6. **Wyrób medyczny:** aplikacja ma tylko zapisywać dane i porządkować je, bez diagnozy i zaleceń. Oznaczanie wyników jako „podwyższone” i dołączanie analizy AI wymaga zachowania zastrzeżeń w opisie i w aplikacji (są). Przed publicznym wydaniem w UE warto skonsultować klasyfikację z prawnikiem (MDR, RODO przy danych zdrowotnych).
7. Materiały do sklepu: ikona 512×512, grafika 1024×500, zrzuty ekranu (można wziąć z testów renderowania), opis, adres kontaktowy.
8. Każda kolejna wersja: wyższy `versionCode`, wpis w CHANGELOG, aktualizacja przez ścieżkę testową, potem produkcyjną (najlepiej wdrożenie etapowe).

**Inne drogi:** F-Droid wymaga wyłącznie wolnego oprogramowania, a ML Kit (OCR) jest zamknięty, więc wymagałoby to zamiany silnika OCR; IzzyOnDroid ma łagodniejsze zasady (warto zapytać). Najprostsza trwała droga bez sklepu to Obtainium ze stałym kluczem.

## Struktura projektu

```
core/          logika bez zależności od Androida (Kotlin/JVM): model danych, harmonogram, statystyki,
               raporty (lekarz, AI), kopie zapasowe i szyfrowanie, analiza EKG (odtworzenie przebiegu z obrazu, wykrywanie uderzeń, odstępy RR), geometria wykresów (wykres ciśnienia w raporcie, dane wykresów z przybliżaniem: ChartMath, BpChart), parser i import BLE Braun BUA6350 z WriteBlocklist (BpBle, BpImport, BpMedLink), czyszczenie Markdown i LaTeX z odpowiedzi AI, przypomnienia,
               odczyt wyników z tekstu OCR (LabScan)
przyklady/     zmyślone dane przykładowe do wczytania w aplikacji (generuje je test SampleDataTest)
docs/zrzuty/   zrzuty modułu Cykl (pusty ekran) do README
docs/          plany (np. plan-szyfrowanie.md)
core/src/test  testy jednostkowe (w tym rozpoznawanie wyników badań, parser BLE Braun i deduplikacja) i dane wzorcowe z poprzedniej wersji (fixtures)
app/           aplikacja na Androida (Jetpack Compose): ekrany, magazyn danych, alarmy, druk, udostępnianie,
               bp/ (skaner BLE, sesja GATT z WriteBlocklist, BpSyncService FGS), ocr/ (ML Kit, wczytywanie zdjęć i PDF), Lock.kt (blokada biometryczna), BpWidget.kt (widżet)
app/src/test   zrzuty ekranów głównych widoków (Paparazzi, render na JVM; także próby na wąskim ekranie 320 dp z czcionką 130%), publikowane w wydaniu „zrzuty-ekranow”
cykl/          moduł „Cykl” (źródła TypeScript, testy, bundler): jedna strona HTML wbudowana w aplikację (app/src/main/assets/cykl)
assets/        źródłowe rysunki ikony (SVG)
scripts/       generatory: ikony launchera (make-icons.js) i ikon interfejsu Phosphor (gen-icons.js), tylko dev
.github/       workflow budujący APK i publikujący go w Releases
```

## Licencje i składniki zewnętrzne

Lista składników dołączonych do aplikacji, ich licencje i noty praw autorskich są w pliku `THIRD-PARTY-NOTICES.md` i w aplikacji (O aplikacji → Licencje i źródła algorytmów); kod danych: `core/.../Licenses.kt`. Algorytmy EKG napisano od zera na podstawie publikacji, bez kopiowania kodu. Przy każdym dodaniu cudzego kodu, modelu, danych lub zależności aktualizuj ten plik, listę w aplikacji, README i CHANGELOG.

**HeartKit (AmbiqAI), BSD-3-Clause:** oceniony, **niedołączony (decyzja: zostajemy przy własnych algorytmach)**. Licencja pozwala na użycie komercyjne i w zamkniętej aplikacji pod warunkiem zachowania noty i zastrzeżenia w dystrybucji (dla APK: w aplikacji i w `THIRD-PARTY-NOTICES.md`) oraz niewykorzystywania nazwy Ambiq do promocji. Przed dołączeniem trzeba jeszcze sprawdzić licencje modeli i zbiorów treningowych oraz zależności.

## Prywatność

- Blokada aplikacji (opcjonalna) zasłania dane po wyjściu z aplikacji, ale **nie szyfruje pliku danych**: chroni przed osobą z odblokowanym telefonem, nie przed analizą urządzenia. Kopie zapasowe szyfruj hasłem.
- Dane trafiają wyłącznie do pamięci aplikacji. Kopia zapasowa Androida do chmury Google i przenoszenie między telefonami są wyłączone.
- Aplikacja nie ma uprawnienia INTERNET. Bluetooth służy wyłącznie do lokalnego odczytu ciśnieniomierza Braun, a adres MAC i nazwa urządzenia są trzymane lokalnie poza kopią JSON i nie trafiają do logów ani powiadomień.
- Kopię do chmury (Dysk Google, Filen) rób w formie zaszyfrowanej. Hasła nie da się odzyskać.
- Moduł Cykl działa w WebView bez dostępu do sieci i przechowuje dane tylko w pamięci aplikacji; nie jest szyfrowany w pliku danych (tak jak reszta), więc zaszyfrowana kopia obejmuje także dziennik cyklu.
- Repozytorium nie zawiera żadnych danych osobowych ani zdrowotnych. Dziennik cyklu to dane zdrowotne (także osoby trzeciej): pliki z prawdziwym dziennikiem wczytuj tylko w aplikacji na telefonie, nigdy nie dodawaj ich do repozytorium, testów ani przykładów.

## Zasady pracy nad projektem

Zasady dla osób i narzędzi rozwijających repozytorium są w `CLAUDE.md`. Najważniejsza: każda zmiana aktualizuje README i CHANGELOG.

## Plany

### Szyfrowanie danych na telefonie (opcjonalne, eksperymentalne)

Ustawienia → Kopie zapasowe i dane → „Szyfrowanie danych na tym telefonie”. Domyślnie wyłączone: dane leżą w pamięci aplikacji jako zwykłe pliki (chroni je piaskownica Androida i szyfrowanie urządzenia). Po włączeniu pliki osób są szyfrowane AES-GCM kluczem zapisanym w układzie zabezpieczeń telefonu (Android Keystore, bez wysyłania gdziekolwiek). Włączenie wymaga **kopii z hasłem zapisanej poza aplikacją** i sprawdzonej odczytem zwrotnym. Zaszyfrowane dane da się odczytać tylko na tym telefonie; przy utracie klucza (reset, przeniesienie plików narzędziem producenta, błąd systemu) jedyną drogą jest kopia z hasłem. W razie problemu aplikacja działa tylko do odczytu i pokazuje komunikat; przycisk „Zaczynam od nowa” tworzy nowy klucz. Szczegóły, format pliku, migracja i ryzyka: [docs/plan-szyfrowanie.md](docs/plan-szyfrowanie.md). Telefon bez blokady ekranu daje słabszą ochronę.

### Do sprawdzenia na telefonie (testy)

- [ ] **Leki doraźne, OCR/jednostki, tagi BP, kontrast i R8 (0.19.0):** dodanie leku doraźnego w edytorze i kliknięcie „Wzięto” / „Więcej” na ekranie Leki (odliczanie zapasu, powiązanie ±60 min przy ciśnieniu, sekcja w raporcie PDF i AI, brak wpływu na zgodność z planem); OCR zdjęcia z Witaminą B 12 / D3 i wieloma zakresami K/M; import pliku wyników z inną jednostką (ostrzeżenie i pominięcie); szybkie tagi kontekstu ciśnienia i filtr „Tylko nowe” w podglądzie Brauna; działanie modułu Cykl (WebView `LekiHost`), ML Kit OCR i widżetu po włączeniu minifikacji **R8** w APK `release`.
- [ ] **Ukryty domyślnie Braun, kolory pomiarów i szybka synchronizacja przyrostowa (0.18.2):** na świeżej osobie karta Brauna jest ukryta, włączenie w Ustawienia → Moduły aplikacji → „Ciśnieniomierz Bluetooth (Braun)” pokazuje ją od razu i zapisuje się w kopii v3; liczby pomiarów podwyższonych/niskich i ikona serca (`Ph.Heart`) w obu motywach (jasny i ciemny); szybka synchronizacja po 1 nowym pomiarze zatrzymuje się po napotkaniu już zapisanych wpisów (ok. 1 s zamiast pełnych 60 rekordów), a „Pobierz całą pamięć” w arkuszu „Urządzenie” pobiera cały slot.
- [ ] **Poprawki przeglądu kodu (0.18.1):** blokada aplikacji (`LockScreen` — brak przewijania i klikania tła, blokada przycisku Wstecz, TalkBack nie czyta ukrytych danych), raport dla lekarza w palecie Kobalt (podgląd i PDF A4 z długim opisem badania, tabelą AI z `\frac{a}{b}`, powiązanymi dawkami ±60 min i wykresem ciśnienia >120 dni), kolumna „Nieregularny rytm (urządzenie)” w CSV, bezpieczna podmiana automatycznej kopii w folderze SAF oraz ikona monochromatyczna na Androidzie 13+.
- [ ] **Ciśnieniomierz Braun BUA6350 (BLE i FGS, 0.18.0):** skanowanie (60 s) i wybór urządzenia w arkuszu „Urządzenie”, pobranie pamięci A (bez kasowania) i podgląd przed zapisem z polami wyboru, etykieta źródła „Braun” i nieregularnego rytmu serca (bit 0 = „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)”), druga synchronizacja bez nowych pomiarów (same duplikaty odznaczone), ręczna edycja pomiaru z Brauna i ponowna synchronizacja (brak dubla, `originKey` zachowany), slot B (pytanie o wybór osoby, brak cichego dopisania), ponawianie po rozłączeniu GATT status 19 (do 3 prób), obsługa błędów (Bluetooth wyłączony, odmowa uprawnień, wyłączony ciśnieniomierz), Android 11 i starszy z włączoną i wyłączoną lokalizacją systemową, usługa pierwszoplanowa `connectedDevice` (powiadomienie prywatne bez wartości ciśnienia na zablokowanym ekranie, znika po zakończeniu, „Anuluj” przerywa), zachowanie na Realme/Xiaomi przy oszczędzaniu baterii.
- [ ] **Wygląd Kobalt i Łupek i motyw Systemowy (0.18.0):** przełącznik „Systemowy / Jasny / Ciemny” w Ustawienia → Ogólne (czy podąża za motywem systemu i zapisuje się w kopii), czytelność i kontrast na wszystkich ekranach w obu motywach, nakładka `host.css` w prawdziwym WebView modułu Cykl (jasny i ciemny), układ karty ostatniego pomiaru ciśnienia przy powiększonej czcionce systemowej (≥130%).
- [ ] **Automatyczne przycinanie zdjęć (0.16.1):** dodanie zdjęcia paska USG sfotografowanego na stole (czy zostają same kadry, czy zdjęcie jest wyprostowane i nie ma czarnych rogów), zdjęcie bez tła (strona tekstu) bez zmian, wyłączenie przełącznika, przycisk „Przytnij i wyprostuj automatycznie” w podglądzie zdjęcia i „Anuluj” cofające zmianę; pamięć przy dużych zdjęciach.
- [ ] **Formatowanie opisu z OCR (0.16.1):** wczytanie opisu ze zdjęcia (także lekko pochylonego, przy słabszym świetle) i z PDF: akapity zamiast łamania wierszy, „Wnioski” w osobnym polu, brak nagłówka placówki i podpisu, tytuł/rodzaj/data z nagłówka; przycisk „Uporządkuj podział wierszy”; raport dla lekarza (podgląd i wydruk) z akapitami.
- [ ] **Badania opisowe i obrazowe (0.16):** Badania → Opisowe: dodanie badania, „Wczytaj opis ze zdjęcia lub PDF” (zdjęcie wyniku i PDF; czy wiersz z PESEL znika), dodanie kilku zdjęć z galerii (miniatury, podgląd, podpis, usunięcie, komunikat o limicie), zapis, ponowne otwarcie i edycja (zmiana pól, dodanie i usunięcie zdjęcia), „Usuń” z listy i z edytora oraz „Cofnij”; Raport → „Dla lekarza” i „Dla AI”: pigułka, lista wyboru, podgląd i wydruk ze zdjęciami (czy zdjęcia nie są rozrywane), tekst dla AI bez zdjęć i bez PESEL; kopia i wczytanie na drugim telefonie ze zdjęciami; pamięć przy 8 dużych zdjęciach.
- [ ] **Wydruk raportu dla lekarza (0.15.8):** Raport → Drukuj / PDF dla 7, 30 i 90 dni z wynikami badań i EKG: brak nagłówków samotnych na dole strony, brak pojedynczych wierszy tabeli na osobnej stronie, nagłówek tabeli powtarzany, wykres ciśnienia z progami i czerwonymi punktami, wynik badania z wykresem obok tabeli. Systemowy WebView może dzielić strony inaczej niż Chromium na komputerze, więc to trzeba obejrzeć na telefonie (podgląd wydruku i zapisany PDF).
- [ ] **Wiek, masa, wzrost (0.15.7):** Ustawienia → Ogólne: wpisanie roku urodzenia, masy (z przecinkiem i kropką) i wzrostu, podgląd wieku i BMI, zachowanie po zamknięciu aplikacji i w kopii; Raport → Dla AI: pigułka „Wiek, masa, wzrost” i wiersz w sekcji „Pacjent” tekstu; raport dla lekarza bez tych danych.
- [ ] **Usuwanie analiz AI (0.15.6):** Raport → Dla lekarza → „Usuń” przy analizie na liście (także przy wyłączonej pigułce „Analiza AI”), „Cofnij” przywraca analizę i wybór do raportu.
- [ ] **Wybór EKG i kontrola badania (0.15.5):** Raport → lista EKG z polami wyboru (zaznaczenie, „Zaznacz wszystkie”, „Automatycznie”, podgląd raportu dla lekarza i tekst dla AI zawierają tylko wybrane zapisy); kontrola potasu z ustawionym parametrem: po wczytaniu PDF z wynikiem z tego dnia ramka na ekranie Leki zamienia się w „Wynik zapisany”, a ręczny wpis nie tworzy dubla w Badaniach.
- [ ] **Szyfrowanie danych (0.15):** włączenie z kopią z hasłem (wybór pliku, odczyt zwrotny), wszystko na miejscu po restarcie; alarm o dawce i widżet ciśnienia przy zablokowanym ekranie i po restarcie telefonu; wyłączenie szyfrowania; zabicie aplikacji w trakcie włączania (`adb shell am force-stop`) i ponowne uruchomienie; zmiana i usunięcie blokady ekranu, dodanie odcisku palca (dane muszą się czytać); „Usuń wszystkie dane” (znikają pliki `.enc`, `keys.bin*`, aliasy); telefon bez StrongBox i z nim; komunikat i „Zaczynam od nowa” po symulowanej utracie klucza (podmiana `keys.bin` na telefonie testowym); aktualizacja z wersji z jawnymi plikami i kilkoma osobami.
- [ ] **Moduły aplikacji (0.14):** Ustawienia → Moduły aplikacji: ukrycie Ciśnienia u jednej osoby (zakładka znika tylko u niej, po zmianie osoby wraca), raport i „Przygotuj na wizytę” bez ciśnienia, widżet „Moduł ukryty”, skrót ciśnienia z komunikatem, kopia i wczytanie zachowują wybór; kalendarz Cyklu w obu motywach (okno płodne bardzo prawdopodobne/możliwe, legenda, widok dnia z procentem).
- [ ] **Powiększony podgląd EKG:** czy dotknięcie karty nieprawidłowości zawsze ustawia wykres na zdarzeniu (przyczyny wcześniejszego przesuwania nie ustalono; wprowadzono zabezpieczenia i przycisk „Wróć do zdarzenia”).
- [ ] **Blokada aplikacji:** włączenie, odblokowanie odciskiem i PIN-em, opóźnienia (zaraz, 30 s, 5 min), zachowanie po wyborze pliku lub zdjęcia, opcja blokady zrzutów ekranu.
- [ ] **Zmiana pory leku:** dodanie nowej pory, przeniesienie do niej leku odhaczonego dziś w starej porze (odhaczenie przechodzi do nowej pory z tą samą godziną, na wykresie ciśnienia jedna dawka), zmiana z datą „od” wstecz.
- [ ] **Zapas leków:** wpisanie liczby, odliczanie odhaczonych dawek, prognoza, kolory paska (niebieski, pomarańczowy, czerwony), ostrzeżenie na ekranie Leki.
- [ ] **Test powiadomień** (Ustawienia → Przypomnienia): zgoda, powiadomienie od razu i drugie po ok. 8 s także przy zablokowanym ekranie.
- [ ] **Powiadomienia o zapasie i o kopii zapasowej** (9:00 i 10:00 w dniu, w którym stają się aktualne) oraz zgoda na powiadomienia.
- [ ] **Widżet i skrót** „dodaj pomiar ciśnienia” (przytrzymanie ikony aplikacji, widżet z ekranu głównego).
- [ ] **Dodawanie leku ze zdjęcia opakowania** na kilku różnych opakowaniach (nazwa, moc, substancja, jednostka, liczba sztuk).
- [ ] **Odstęp QT (0.24):** karta w edytorze EKG: wynik na czystym zapisie w spoczynku, komunikat przy zapisie zaszumionym i przy niskim załamku T, przeciąganie znaczników palcem (bez blokowania przewijania ekranu), przyciski „wcześniej / później”, „Przywróć propozycję aplikacji”, zapis znaczników po „Zapisz”, rozwijany opis, wynik i rysunek uderzenia w raporcie dla lekarza i w eksporcie PDF zapisu, TalkBack.
- [ ] **Import EKG** z PDF w poziomie A4 (czy tętno z przebiegu zgadza się z zegarkiem), usuwanie EKG z listy, trend tętna, eksport PDF z numerowanymi zdarzeniami.
- [ ] **Eksport CSV** (otwarcie w arkuszu: polskie znaki, przecinki dziesiętne).
- [ ] **Wykres ciśnienia (0.23):** czerwone punkty powyżej progu, przybliżanie i przesuwanie bez blokowania przewijania ekranu, znaczniki leków nad wykresem, przełącznik krzywa/słupki; trend EKG po przewijaniu.
- [ ] **Wąski ekran i duża czcionka** (Ustawienia systemu → Wyświetlanie → rozmiar czcionki): czy etykiety przełączników i przycisków nie są ucięte ani łamane w środku słowa.
- [ ] **Badania (przebudowa 0.9.9):** Przegląd (poprzedni wynik, zmiana, tendencja po 3 wynikach, filtry, przypinanie), Mapa (przewijanie w bok, kolory, dotknięcie otwiera parametr), skróty porównania, „Nałóż rok temu” i okno Rok | 3 lata | Wszystko po roku danych, własny zakres w edycji wyniku, widok Lata na listach.
- [ ] **Badania → Parametry:** wybór dnia („Wyniki z dnia”, „Tylko wyniki z tego dnia”), tabela „Porównaj dni” (2–4 dni, wąski ekran), przełącznik Grupami | A–Z | Najnowsze, alfabetyczna kolejność w grupach (polskie znaki), strzałki w szczegółach parametru.
- [ ] **Powiadomienie o dawkach:** przyciski „Wzięte” (odhacza dawki tej pory) i „Odłóż o 15 min”; po odhaczeniu w aplikacji powiadomienie nie wraca.
- [ ] **Osoby (0.12.0):** po aktualizacji dotychczasowe dane są pierwszą osobą (nic nie zginęło); dodanie drugiej osoby, przełączanie w nagłówku, osobne leki i raporty, przeniesienie dziennika cyklu do drugiej osoby (z „Cofnij”), kopia zaszyfrowana zawiera obie osoby i wczytuje się na czysto, powiadomienie o dawce drugiej osoby z jej imieniem i przycisk „Wzięte”, „Podsumowanie cyklu” w raporcie.
- [ ] **Moduł Cykl** (gałąź `cykl-modul`): Ustawienia → Moduł Cykl → Widoczny; zakładka na pasku (do 5 zakładek na dolnym pasku; Ciśnienie, Badania i Cykl można ukryć per osoba w Ustawienia → Moduły aplikacji, Ustawienia pod kołem zębatym w nagłówku), import pliku JSON (Dane → Import, wybór pliku i wklejenie, Połącz / Zastąp wszystko), pobranie kopii JSON i raportu .txt (okno zapisu), kopiowanie raportu, przycisk Wstecz zamyka arkusz szczegółów, motyw jasny i ciemny z aplikacji, ukrycie i ponowne pokazanie bez utraty danych, dane w zaszyfrowanej kopii aplikacji i po wczytaniu jej na czysto.
- [ ] **„Cofnij”** po usunięciu pomiaru, EKG, wyniku, analizy i kontroli.
- [ ] **„Przygotuj na wizytę”** w Raporcie, **udostępnianie odpowiedzi AI** do aplikacji i otwarcie pliku .md, **automatyczna kopia do folderu** (wybór folderu, hasło, „Zrób teraz”, wczytanie powstałego pliku), Parametry badań w Badaniach i najbliższe kontrole na Lekach.
- [ ] **Listy podzielone na okresy** (Ciśnienie, EKG, Badania → Według dat i historia parametru): przełącznik Dni | Tygodnie | Miesiące, rozwijanie kart, filtr „tylko podwyższone / z oznaczeniami”, usuwanie z rozwiniętej karty, zachowanie widoku po obrocie ekranu.

### Do zrobienia po testach

- Poprawki z testów na telefonie.
- Podgląd zdjęcia obok wyników na ekranie sprawdzania OCR.
- Ręczne kadrowanie zdjęcia przed rozpoznaniem.
- Dostrojenie rozpoznawania wyników na układach z różnych laboratoriów (potrzebne anonimowe próbki rozpoznanego tekstu z ekranu sprawdzania).
- Numery zdarzeń także w podglądzie EKG na ekranie (na wydruku PDF już są).

### Pomysły (do decyzji po testach)

- **Synchronizacja między telefonami (tylko koncepcja, nie wdrażamy):** dziś dane przenosi się plikiem (kopia całości albo wybranych osób, najlepiej zaszyfrowana) i można go zostawiać w folderze synchronizowanym przez inną aplikację (Syncthing, Filen, Dysk). Opcje na później: (1) **folder synchronizowany + scalanie przy wczytaniu** (bez sieci w aplikacji; dla dziennika cyklu scalanie jest już „dopisz brakujące”, dla reszty potrzebne znaczniki czasu wpisów); (2) **przekaźnik na własnym serwerze (np. ct8) z szyfrowaniem end-to-end**: serwer trzyma tylko zaszyfrowane paczki, klucz powstaje przy sparowaniu (kod QR), aplikacja wysyła i pobiera paczki, a scalanie robi po stronie telefonu; wymaga uprawnienia INTERNET (zmiana zasady „aplikacja nie łączy się z siecią”), więc najlepiej jako osobny, opcjonalny wariant aplikacji; (3) **wymiana bezpośrednia bez serwera** (kod QR z pakietem albo udostępnianie pliku). Rekomendacja: najpierw (1)+(3), przekaźnik dopiero po długich testach i decyzji o INTERNET.

- Szyfrowanie samego pliku danych w telefonie (blokada aplikacji go nie szyfruje).
- Wykres ciśnienia z podziałem na rano i wieczór.
- Cotygodniowe podsumowanie zgodności z planem w powiadomieniu.
- Odczyt dawkowania z recepty lub ulotki, jeśli odczyt opakowań się sprawdzi.

### Rozstrzygnięte

- **Modele HeartKit (TensorFlow Lite): zrezygnowano.** Zostajemy przy własnych, jawnych algorytmach EKG, bo modele trenowane na EKG z plastra mogłyby dawać gorszy odczyt na zapisach z zegarka i byłyby czarną skrzynką bez możliwości wyjaśnienia wyniku. Nie dodajemy zależności TensorFlow Lite ani plików modeli.

## Znane ograniczenia wersji preview

- **Ciśnienie:** ostrzeżenie o bardzo wysokim (od 180/110) i bardzo niskim ciśnieniu jest stałe i nie zależy od progów w Ustawieniach, ale to tylko podpowiedź, nie ocena medyczna; progi „podwyższone/niskie” ustawia się według zaleceń lekarza (domyślnie 135/85 i 90/60).
- **EKG:** zapis słabej jakości (zakłócenia, przerwy w sygnale) nie jest oceniany pod kątem rytmu; odczyt z PDF zakłada wydruk 25 mm/s i 10 mm/mV, a inny układ lub skala jest odrzucana. Bradykardia jest oznaczana poniżej 50/min (ostrożniej niż ogólna definicja <60/min, żeby nie alarmować sportowców i osób śpiących), tachykardia powyżej 100/min.
- **Leki:** brak typu leku „w razie potrzeby” (doraźne trzeba wpisać jako stałe albo pominąć); edytor dawek ma krok 0,5 (ćwiartki tabletki wymagają wpisania z importu).
- **Badania (OCR):** parser nie rozpoznaje poprawnie wszystkich wierszy (np. liczba w nazwie badania, kilka zakresów w jednym wierszu, jednostki spoza listy); zawsze sprawdź wynik z oryginałem przed zapisem. Domyślne zakresy dotyczą tylko potasu, sodu i magnezu (zakres z wyniku laboratorium ma pierwszeństwo).

- APK jest podpisany kluczem debug i nie jest przeznaczony do Google Play.
- Wersja bez minifikacji kodu (większy plik, mniejsze ryzyko błędów); optymalizacja później. Rozmiar APK to kilkadziesiąt MB, głównie przez model i biblioteki rozpoznawania tekstu; działa tylko na telefonach arm64 i armeabi-v7a.
- Interfejs tylko po polsku.
- Moduł Cykl był testowany w przeglądarce (Chromium z atrapą mostu) i testami logiki, ale nie w WebView na telefonie; przełączenie zakładki wczytuje stronę modułu od nowa (wybrana karta i miesiąc nie są pamiętane). Dziennik nie jest szyfrowany w pliku danych aplikacji.
- Odczyt leku ze zdjęcia zależy od jakości zdjęcia i wyglądu opakowania (nazwa musi być największym napisem; ozdobne czcionki, odbicia i tekst na zakrzywionej powierzchni pogarszają odczyt). Aplikacja zawsze pokazuje wynik do sprawdzenia i nie zgaduje dawkowania; gdy odczyt się pomyli, „Pokaż cały rozpoznany tekst” pozwala wskazać właściwy napis jako nazwę.
- Zapas leków zakłada, że wpisana liczba jest aktualna i że odhaczasz każdą wziętą dawkę; dawki wzięte, ale nieodhaczone, zawyżają prognozę. Prognoza liczy według planu (zmiany dawkowania w przyszłości są uwzględnione, doraźne zmiany nie).
- Blokada aplikacji: wybór pliku lub zdjęcia wyników zamyka aplikację na chwilę, więc przy opóźnieniu „zaraz” trzeba ją odblokować po powrocie. Opcja „blokuj zrzuty ekranu” uniemożliwia też Twoje własne zrzuty (np. do zgłaszania błędów).
- Powiadomienia o kopii i zapasie wymagają zgody na powiadomienia; planowane są na dzień, w którym stają się aktualne (zapas: godz. 9:00, kopia: 10:00), a po wyświetleniu powtarzają się codziennie, dopóki sprawa nie zostanie załatwiona.
- Raport dla lekarza liczy zgodność z planem tak jak raport dla AI: dzisiejsze dawki, których pora jeszcze nie minęła, nie są brakiem. Od wersji 0.5.2 różni się to od wyniku poprzednich wersji (JavaScript), więc wzorcowe pliki raportów w testach mają w tych liczbach nowe wartości.
- Analiza AI w raporcie to tekst wklejony przez użytkownika: aplikacja go nie sprawdza, tylko porządkuje zapis. Wzory LaTeX są upraszczane do zwykłego tekstu (rzadkie konstrukcje mogą zostać w surowej postaci).
- Rozpoznawanie wyników z obrazu zależy od jakości zdjęcia i układu dokumentu; aplikacja pokazuje wszystko do sprawdzenia przed zapisem, ale nie gwarantuje bezbłędnego odczytu. Wyników zapisanych w układzie innym niż tabela (nazwa, wynik, jednostka w jednym wierszu) może nie rozpoznać.
- Aplikacja była sprawdzana w testach logiki i w kompilacji na CI, ale nie na różnych modelach telefonów. Zgłaszaj błędy.
- Synchronizacji z własnym serwerem (obecnej w dawnej wersji przeglądarkowej) nie ma. Przenoszenie danych odbywa się przez kopie zapasowe.
