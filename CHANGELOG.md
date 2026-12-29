# Zmiany

## 0.42.1-preview

Porządki w kodzie, w aplikacji nic się nie zmienia.

- Usunięty dawny moduł Cykl w TypeScript (katalog `cykl/`) i jego krok w CI. Od 0.34 nie wchodził do aplikacji i służył tylko jako wzorzec obliczeń.
- Zapisane wyniki wzorca dla 80 wymyślonych dzienników zostają i nadal porównuje z nimi `CyParityTest`. Testy reguł (progi FIGO i STRAW+10, testy LH, tryby prognoz, okno płodne, anemia) są przeniesione do `CyRulesTest` w `core`.

## 0.42.0-preview

- **Badania opisowe w raporcie dla lekarza:** nad listą badań (Raport → Zawartość → „Badania opisowe”) wybierasz, co trafi do raportu: **Komplet**, **Sam tekst** albo **Same zdjęcia**. Wybór dotyczy wszystkich zaznaczonych badań i zapisuje się w kopii zapasowej, a bez zmiany ustawienia raport jest taki jak dotąd (komplet).
- Badanie, które nie ma wybranej części, zostaje w raporcie z tytułem, datą i dopiskiem „Badanie bez zdjęć” albo „Badanie bez opisu”. Tekst dla AI nadal zawiera sam opis i wnioski, bez zdjęć.
- Poprawka: przy dużej czcionce na wąskim ekranie napis „Automatycznie (z okresu)” pod listą badań łamał się w środku słowa. Teraz przechodzi do następnego wiersza, tak samo pod listą zapisów EKG.

## 0.41.0-preview

Nowe wykresy w pełnym raporcie dla lekarza: jeden styl, a liczby stoją pod osią, dokładnie pod miejscem, którego dotyczą.

- **Ciśnienie:** cały okres jest na jednym wykresie, także 90 dni i rok. Pod nim są średnie, liczba pomiarów, liczba pomiarów na progu i tętno w kolejnych dniach, tygodniach albo miesiącach. Pionowa linia pokazuje zmianę leków. Osobna tabela tygodniowa i miesięczna zniknęła, a lista pojedynczych pomiarów przy okresie do 45 dni zostaje.
- **Zegarek:** tętno, saturacja, HRV i oddech są pod wykresem ciśnienia, na tej samej osi czasu, z typowym zakresem dorosłych.
- **Badania:** każdy wynik ma swoją normę i datę z rokiem. Gdy laboratorium zmieniło normę, widać to na wykresie i w liczbach. Parametry z najwyżej czterema wynikami stoją parami obok siebie.
- **Cykl:** jeden wykres zamiast trzech i tabeli: długość cyklu, krwawienie i zmiana, z datami pod słupkami.
- **Druk czarno-biały:** norma to dwie linie, a wartość poza normą ma puste kółko i trójkąt w górę albo w dół, więc nic nie zależy od koloru.
- Na danych przykładowych z zegarkiem raport z 30 dni ma 7 stron zamiast 8, a z 90 dni 8 zamiast 10. Strona „w skrócie” i układ oszczędny bez zmian, oprócz sekcji Cykl i czcionki na wykresach.

## 0.40.1-preview

Napisy mieszczą się na telefonach o szerokości 360 dp (np. Realme GT 7T). Przejrzane wszystkie ekrany, okna i edytory.

- **„O czasie” i „Teraz”:** nazwa stoi nad godziną, a oba przyciski mają równą szerokość. Wcześniej napis z godziną był ucinany.
- **Wiersz dawki:** „Pomiń” stoi tylko obok nazwy leku, a zapas, uwagi i dłuższa nazwa substancji zajmują całą szerokość. Dawka nie rozdziela się od jednostki.
- **„Do załatwienia”:** pigułka pod łukiem ma dwa wiersze opisu, a na liście przyciski są pod tekstem.
- **Komunikat z „Cofnij”:** gdy tekst nie mieści się obok przycisków, przyciski przechodzą pod niego.
- **Nagłówek:** nazwa zakładki nie jest ucinana. Przełącznik osób pokazuje całe imię albo samą literę.
- **Leki doraźne:** „Wzięto” i „Więcej” są pod nazwą, więc długa nazwa nie łamie się w środku słowa.
- **Woda:** szklanki wypełniają cały rząd, a ostatnia nie zostaje sama w drugim.
- **Ciśnienie, Badania, Cykl i Ustawienia:** uwagi z ciśnieniomierza na całą szerokość, dłuższe nazwy grup i parametrów, zakres dat okresu „25–29 mar”, opisy kafelków w Ustawieniach.
- **W kodzie:** stała kontrola układu. Testy `Layout*Test` rysują każdy ekran na szerokości 360 dp (czcionka 100, 115 i 130%) i 320 dp (100 i 130%). Gdy napis jest ucięty albo złamany w środku słowa, build w CI się nie udaje, więc wydanie nie powstaje. Format kopii i raporty bez zmian.

## 0.40.0-preview

Nowy wykres parametru w Badaniach, według zaakceptowanej makiety (wariant A).

- **Wykres z celownikiem:** przesunięcie palcem przechodzi po wynikach, a dymek podaje datę, wartość i ocenę względem normy. Odległości na osi odpowiadają prawdziwym odstępom między badaniami. Wyniki łączy prosta linia; pełna kropka jest w normie, puste kółko poza nią.
- **Norma z danego badania:** jaśniejszy pas zmienia się w miejscu, w którym laboratorium podało inny zakres, więc każdy wynik widać na tle jego własnej normy.
- **„Rok temu”:** przycisk przy wartości nakłada wyniki sprzed roku przerywaną linią, a dymek podaje wartość z tej samej pory roku. Pod ostatnim wynikiem jest też zmiana względem poprzedniego badania i sprzed roku.
- **Zakres i pełny ekran:** „Rok”, „3 lata” i „Całość” na szklanym przełączniku. Pełny ekran działa jak w Ciśnieniu: dwa palce przybliżają, a telefon można obrócić.
- **Pod wykresem:** najniższy i najwyższy wynik, ile wyników jest w normie, „Dodaj wynik”, przypięcie i zmiana nazwy lub zakresu.
- **Poprawka:** gdy wszystkie wyniki pochodziły z jednego roku, część mogła zniknąć z wykresu po wcześniejszym wybraniu „Rok” przy innym parametrze.
- **W kodzie:** `LabTimeline.kt` w `core` z testami, styl `ChartStyle.Line` w `ZoomChart`; usunięte `LabChartView`, `RangeBar` i `labRangeFraction`. Format kopii i raporty bez zmian.

## 0.39.0-preview

Badania i Ustawienia w nowym wyglądzie, według zaakceptowanych makiet. Wszystkie zakładki mają teraz kobaltowe pole u góry i szkło.

- **Badania, wspólna oś:** każdy ostatni wynik to kropka na jednej osi „poniżej, w normie, powyżej”. Pełna kropka jest w normie, puste kółko poza nią. Dotknięcie albo przesunięcie palcem pokazuje nazwę i wartość, a dotknięcie dymka otwiera historię parametru.
- **Lista parametrów** zaczyna się od wyników poza normą. Każdy wiersz ma mały przebieg na tle normy. Szukanie, filtry, sortowanie i porównanie dni są pod przyciskiem z suwakami.
- **Zakładki Badań:** Przegląd, Daty, EKG i Opisowe na szklanym przełączniku. Dawna „Mapa” to przycisk „Tabela” w zakładce Daty.
- **Ustawienia:** u góry osoby i stan aplikacji: przypomnienia, kopia zapasowa i blokada. Gdy coś wymaga działania, przycisk jest od razu przy tej pozycji. Reszta to kafelki „Plan” i „Aplikacja”.
- **Moduł Cykl** w Ustawieniach ma kafelek, gdy jest włączony; gdy jest ukryty, otwiera się go z „Moduły”.
- **W kodzie:** `LabAxis.kt` i `AppStatus.kt` w `core` z testami; `ui/LabsHero.kt` i `ui/SettingsHome.kt` w `app`. Format kopii bez zmian.

## 0.38.0-preview

Koniec zapasu, „wzięte o czasie”, nowe komunikaty i przegląd wyglądu.

- **Koniec zapasu:** gdy zapas spadnie do zera, komunikat, wiersz dawki i „Do załatwienia” proponują „Uzupełnij” albo „Zakończ lek”. W edycji leku jest wybór „Gdy zapas się skończy”: „Przypomnij o zakupie” (domyślnie) albo „Zakończ lek”. Przy drugim lek znika z planu sam po ostatniej dawce, a historia zostaje. Wpisanie nowego opakowania wznawia lek, a dni przerwy nie liczą się jako pominięte.
- **„O czasie” i „Teraz”:** gdy od pory minęło ponad 15 minut, zamiast jednego „Wzięte” są dwa przyciski z godzinami: zapis z godziną z planu albo z bieżącą. To samo jest w „Do załatwienia”, w powiadomieniu i w oknie godziny. Po dotknięciu kółka przy dawce godzinę można poprawić jednym przyciskiem w komunikacie. „Wszystkie minione pory” zapisują się z godzinami z planu i mają „Cofnij”.
- **Komunikaty na dole ekranu:** mała szklana pigułka zamiast dużego paska, z pierścieniem odliczającym czas na „Cofnij”. Zamyka ją też przesunięcie w bok.
- **Okna dialogowe** mają wspólny wygląd: zaokrąglone karty i przyciski w kształcie pigułki.
- **Przegląd wyglądu:** przyciski i przełączniki w jednym kształcie, na listach ikona kosza zamiast czerwonego „Usuń”, równe kolumny godzin w pomiarach, zakładki Badań przewijają się do wybranej, granice normy podpisane pod właściwym miejscem paska, przebieg EKG w podglądzie mieści się w swoim pasku, ciaśniejszy układ pigułek w Raporcie.
- **W kodzie:** `Med.stopEmpty` i `Med.emptyOn` (w kopii tylko, gdy ustawione), `Med.lastDay`, `syncEmptied`, `offerOnTime` w `core` z testami (`EmptyStockTest`); `ui/Notice.kt` i `ui/Dialogs.kt` w `app`.

## 0.37.0-preview

Etap 5: krótszy raport dla lekarza i nowy ekran Raport, według zaakceptowanej makiety (wariant A).

- **Strona „w skrócie”:** pierwsza strona A4 z najważniejszymi liczbami, faktami z okresu, wykresem ciśnienia ze zmianami dawek, lekami z porami i miejscem na notatki lekarza. Same dane, bez ocen i zaleceń.
- **Układ oszczędny (domyślny):** zwarte tabele zamiast listy każdego pomiaru: dzień po dniu do 45 dni, dalej tygodnie albo miesiące, a wyniki badań w jednej tabeli z małym wykresem. Na danych przykładowych raport z 30 dni ma 2 strony, wcześniej 8. Dotychczasowy, pełny układ jest pod „Pełny”.
- **Druk czarno-biały** obejmuje nowe strony: czarne linie i obramowania, a wartości poza zakresem wyróżnione pogrubieniem i znakiem.
- **Nowy ekran Raport:** kobaltowe pole z miniaturami stron, które zmieniają się razem z ustawieniami, karty Okres, Układ i Zawartość oraz przyciski „Podgląd” i „Drukuj / PDF” zawsze pod ręką. Własny zakres dat otwiera się dotknięciem dat.
- **Zmiany w działaniu:** ekran zaczyna od 30 dni (wcześniej 7), a „Pakiet na wizytę” (dawne „Przygotuj na wizytę”) tylko ustawia okres i zawartość, bez otwierania podglądu.
- **W kodzie:** `ReportSummary.kt`, `ReportCompact.kt` i `DoctorReport.build` w `core`, z testami. W kopii nowe pola `rp.summary` i `rp.compact`, zapisywane tylko po wyłączeniu.

## 0.36.0-preview

Nowa sekcja Ustawienia → Wygląd, według zaakceptowanej makiety (wariant A).

- **Kolor do wyboru:** Kobalt (domyślny), Morski, Śliwka, Jagoda, Grafit albo kolory z tapety. Obejmuje całą aplikację, wykresy i widżety. Ostrzeżenia zostają bursztynowe i czerwone, a raporty i wydruki w palecie Kobalt.
- **Regulacja szkła:** suwaki przezroczystości i rozmycia z podglądem na żywo; szkło można całkiem wyłączyć. Zakres jest ograniczony tak, żeby tekst na szkle był czytelny w każdym kolorze.
- **Motyw** przeniesiony tutaj z sekcji „Ogólne”. „Przywróć” wraca do wyglądu domyślnego i da się cofnąć.
- **Wygląd wspólny dla wszystkich:** nowa osoba i osoby z wczytanego pliku dostają teraz także kolory (wcześniej tylko motyw, więc „Kolory z tapety” mogły zniknąć po zmianie osoby).
- **W kodzie:** palety, kontrast i granice szkła liczy `core/.../Look.kt`; testy sprawdzają kontrast tekstu w każdej palecie, motywie i na każdym poziomie suwaka. W kopii nowe pola `accent`, `glassClear`, `glassBlur`, zapisywane tylko, gdy różnią się od domyślnych.

## 0.35.0-preview

Etap 4: widżety na ekran główny w wariancie A („Łuk dnia”), według zaakceptowanej makiety.

- **Nowy widżet „Dzisiejsze dawki”:** łuk dnia z porami, bieżąca pora i „Wzięte” bez otwierania aplikacji. Rozmiary od paska 4×1 przez 2×2 i 4×2 po 4×4 z listą pór i odhaczaniem każdej.
- **Bez przypadkowych odhaczeń:** przycisk pojawia się godzinę przed porą, podwójne dotknięcie nie odhacza dwóch pór, a widżet sprzed północy nie zapisze dawki z innego dnia. „Cofnij” zdejmuje tylko to, co odhaczono z widżetu.
- **Widżet ciśnienia** w tym samym stylu; na życzenie z ostatnim wynikiem i liniami ostatnich pomiarów. Widżety dodane wcześniej zostają na miejscu.
- **Ustawienia widżetu** z podglądem: osoba, nazwy leków, imię, odhaczanie, wynik ciśnienia. Nazwy, imię i wynik są domyślnie ukryte. Ekran ustawień pyta o odblokowanie, gdy blokada aplikacji jest włączona.
- **Widżet otwiera dane swojej osoby**, więc pomiar albo dawka nie trafi do kogoś innego.
- Kolory jasne, ciemne i z tapety tak jak w aplikacji. Duża czcionka powiększa tekst widżetu do 130%.
- **W kodzie:** treść widżetów i chwile odświeżania liczy `core/.../Widgets.kt` (testy), wygląd jest w Glance (`androidx.glance:glance-appwidget` 1.2.0, Apache-2.0, bez sieci). Dołączany przez nią WorkManager i uprawnienie `WAKE_LOCK` są usunięte z manifestu. Odhaczanie z powiadomienia i z widżetu ma wspólny kod (`DoseActions`).

## 0.34.0-preview

Etap 3b: sekcja Cykl napisana od nowa jako zwykłe ekrany aplikacji (Compose), według zaakceptowanej makiety, z ekranem „Dziś” w wariancie B („Fala”). Dziennik, format zapisu i reguły prognozy zostają bez zmian.

- **Menu zawsze na górze:** szklany przełącznik Dziś, Kalendarz, Wykresy, Dane nie przewija się z ekranem. Znika osadzona strona WWW, która migotała i gubiła menu.
- **Dziś:** kobaltowe pole z dniem cyklu, zdaniem o dzisiejszym dniu i krzywą szansy poczęcia. Przesuwanie palcem pokazuje dymek dla każdego dnia, a pasek pod krzywą okres, prognozę okresu, okno płodne i szacowaną owulację. Pod nim szklana karta „Następny okres / Okno płodne”, kafelki szybkiego zapisu z „Cofnij” i rozwijane „Skąd ta prognoza”.
- **Kalendarz:** okres i okno płodne jako ciągłe pasy; prognoza jest przerywana, a dni możliwe mają samą obwódkę, więc rodzaje dni różnią się też kształtem. Zmiana miesiąca palcem lub strzałkami, powrót do dziś, karta wybranego dnia.
- **Zapis dnia** na szklanym arkuszu: znaczniki, obfitość, suwak bólu, test ciążowy, lek i notatka.
- **Wykresy:** długość cykli ze średnią z 3 cykli i pasmem 24–38 dni (6, 12 lub wszystkie), ocena osi FIGO, trend i faza przejściowa, oś cykli, podsumowanie wpisów intymnych (tylko na ekranie) i lista cykli.
- **Dane:** tryb prognoz, wiek i faza lutealna, raport tekstowy i skrót do raportu dla lekarza, kopia i wczytywanie, usunięcie dziennika z możliwością przywrócenia poprzedniej wersji.
- **„Okno płodne”**, które już trwa, pokazuje prawdziwy początek i szczyt (wcześniej zaczynało się od dzisiejszej daty).
- **Przyciski:** zakładki paska mają szerokość według napisu i stały margines, więc „Ciśnienie” nie dotyka krawędzi zaznaczenia. Osoba, notatki i ustawienia w nagłówku kobaltowych ekranów są w tym samym szklanym stylu co przyciski wykresu, z odstępami; w nagłówku widać samo imię, o ile się nie powtarza. Komunikaty „Cofnij” nie dotykają krawędzi ekranu.
- **Formularz ciśnienia:** nazwa „Rozkurczowe” nie łamie się w środku słowa przy powiększonej czcionce.
- **W kodzie:** obliczenia cyklu są w `core` (`Cy*.kt`). `CyParityTest` porównuje je z dawnym modułem TypeScript na 80 wymyślonych, losowanych dziennikach (każdy dzień z 180, prognoza, FIGO, STRAW+10, raport, edycja dnia). Z aplikacji zniknęły pliki strony WWW, most JavaScript i jego reguły.

## 0.33.0-preview

Etap 3: wykresy w wariancie A („Kobaltowa scena”), według zaakceptowanej makiety.

- **Ciśnienie:** ekran zaczyna się kobaltowym polem z dużą średnią okresu, zdaniem porównującym średnie skurczowe z poprzednim okresem i wykresem. Zakres zmienia szklany przełącznik na krawędzi pola. „Całość” jest widoczna, gdy są pomiary starsze niż rok. Karta „Ostatni pomiar” zniknęła, bo wykres od razu pokazuje ostatni punkt, a szczegóły są na liście poniżej; ostrzeżenie o bardzo wysokim lub niskim ciśnieniu zostało na samej górze.
- **Celownik:** przesuwanie palcem w bok skacze po punktach z wyczuwalnym tyknięciem, a szklany dymek pokazuje czas, wartość, tętno i dawkę wziętą w pobliżu pomiaru. Przesuwanie wykresu jest teraz pod dwoma palcami.
- **Oznaczenia kształtem:** wartość na progu lub powyżej to puste bursztynowe kółko (wcześniej czerwona kropka), dawki leków to romby pod wykresem.
- **Płynne przejście** między zakresami i poziomami szczegółowości (bez animacji, gdy system ma je wyłączone).
- **Dane z zegarka** na jednej stronie zamiast czterech zakładek: tętno z doby albo z 7 dni, 30 dni, 90 dni i roku, zaznaczone przerwy bez odczytów, karty saturacji, HRV i oddechu z wykresem na pełnym ekranie, spostrzeżenia i źródła. Zniknął widok surowych odczytów z 3 i 7 dni naraz (kolejne doby są pod strzałkami).
- **Pełny ekran** w kobaltowym stylu z przełącznikiem zakresu, podglądem całego okresu i przyciskami do przybliżania i przesuwania.
- **TalkBack:** wykres czyta porównanie z poprzednim okresem i wybrany punkt; czynności „Następny punkt” i „Poprzedni punkt”.
- Ostatni, niepełny tydzień lub okres 30-dniowy ma punkt i daty przycięte do dzisiaj (wcześniej punkt mógł wypaść za krawędź wykresu).
- Średnia i wykres na ekranie Ciśnienie pomijają pomiary z datą w przyszłości (np. przy źle ustawionym zegarze ciśnieniomierza); na liście i w historii nadal je widać.
- Raporty i wydruki bez zmian.

## 0.32.1-preview

- **Moduł Cykl nie migocze i znów ma swoje menu** (Dziś, Kalendarz, Dane i pozostałe). Strona modułu (WebView) była rysowana przez warstwę rozmycia dla szklanego paska nawigacji i w części klatek traciła fragmenty albo całą zawartość, a jej górne menu znikało. Na zakładce Cykl pasek ma teraz zwykłe, kryjące tło, a strona rysuje się bezpośrednio.

## 0.32.0-preview

Etap 2b, część druga (`docs/plan-wyglad.md`): szklany arkusz, nowy edytor leku i czcionka Inter, według zaakceptowanych makiet.

- **Arkusz „Pominięta dawka”** wysuwa się od dołu i rozmywa ekran pod spodem (`GlassSheet`). Zamyka go dotknięcie tła, przeciągnięcie za uchwyt albo gest Wstecz; „Zapisz” i „Anuluj” są przypięte na dole, więc widać je też przy dużej czcionce i klawiaturze.
- **Edytor leku** ma kobaltowy nagłówek z nazwą i dawkowaniem, szklany pasek tytułu i stopkę „Anuluj / Zapisz” (`HeroEditor`). Przy edycji pierwsze jest dawkowanie i zapas (liczba, prognoza dni, pasek), a nazwa na końcu; nowy lek nadal zaczyna się od nazwy. Dawki zmieniają okrągłe przyciski, które TalkBack czyta z nazwą pory.
- **Przejście karta → edytor:** na liście leków każdy lek ma własną kartę, z której edytor rośnie i do której wraca po zamknięciu lub zapisie.
- **Czcionka Inter** (SIL OFL 1.1, podzbiór znaków 270 KB, bez sieci) w całej aplikacji i na wykresach, z cyframi równej szerokości. Raporty, wydruki i moduł Cykl mają czcionki jak dotąd. Plik tworzy `scripts/gen-font.py`, licencja jest w APK (`assets/licenses/Inter-OFL.txt`).

## 0.31.0-preview

Etap 2b, część pierwsza (`docs/plan-wyglad.md`): ekran Leki według zaakceptowanej makiety „Łuk dnia” i pływająca nawigacja ze szkła.

- **Łuk dnia** zamiast paska dni i kółka postępu: pory leków jako punkty na łuku od rana do północy, słońce (w nocy księżyc) w miejscu bieżącej godziny, liczba wziętych dawek i jedno zdanie o tym, co teraz („Obiad za 1 godz. 50 min”, „Spóźnienie: Kolacja, 1 godz. 20 min”). Dzień zmienia przesunięcie łuku w bok, strzałki albo kalendarz; z innego dnia wraca przycisk „Dziś”. Stan pory widać kształtem, nie tylko kolorem, a TalkBack czyta cały łuk (`core/.../DayArc.kt`, testy `DayArcTest`).
- **Oś czasu:** pory pod łukiem łączy pionowa linia. Bieżąca (następna albo spóźniona) ma dużą kartę z przyciskiem „Wzięte” / „Weź obie”, zamknięta zwija się do jednej linii i rozwija po dotknięciu. Po ostatniej dawce pory pojawia się „Cofnij”. Przesuwanie dawek, „Pomiń” i zmiana godziny działają jak dotąd.
- **„Do załatwienia”** jest szklaną pigułką na łuku z licznikiem; listę spraw rozwija „Pokaż”.
- **Szkło** (biblioteka Haze 2.3.0, Apache-2.0, bez uprawnień): pływający pasek nawigacji, pigułka i komunikaty rozmywają treść pod spodem od Androida 12, na starszych tło jest prawie kryjące. Dawki, wyniki i ostrzeżenia zostają na pełnym tle.
- **Nawigacja:** własny pasek (dolny, a poziomo i na szerokich tabletach boczny, przewijany przy dużej czcionce) zamiast `NavigationSuiteScaffold`, którego nie da się położyć nad treścią. Biblioteka `material3-adaptive-navigation-suite` usunięta.
- **Poziomo** łuk jest po lewej, oś czasu po prawej. Na wąskim ekranie z dużą czcionką godzina stoi nad kartą, więc słowa nie łamią się w środku.

## 0.30.0-preview

Etap 2a planu wyglądu (`docs/plan-wyglad.md`): ekran Leki; aktualizacja z poziomu aplikacji.

- **Karta „Do załatwienia”** na ekranie Leki (dzisiejszy dzień) zamiast osobnych ramek zapasu, terminów i kopii: spóźnione pory, kończący się zapas, terminy ważności i recepty, kopia zapasowa, od pilnych, każda sprawa z jedną akcją; spóźnioną porę odhacza „Weź” z możliwością cofnięcia (`core/.../Todo.kt`, testy `TodoTest`).
- **Przesuwanie dawek:** w prawo wzięta (albo cofnięcie odhaczenia), w lewo okno pominięcia z powodem; trzeba przesunąć o 40% szerokości. Dotknięcie i przycisk „Pomiń” działają jak dotąd.
- **Haptyka** przy odhaczeniu dawki i pory; **ruch Material 3 Expressive** w przełącznikach, pasku nawigacji i arkuszach.
- **Aktualizacja z aplikacji:** Ustawienia → „O aplikacji i aktualizacja” pokazuje zainstalowaną wersję w zapisie tagu wydania i otwiera Obtainium albo listę wydań w przeglądarce (`AppUpdate`, testy `AppUpdateTest`). Bez uprawnienia INTERNET: aplikacja sama nie sprawdza ani nie pobiera wersji.
- **Plan wyglądu:** w kolejnych etapach (2b, 3, 4, 5) najpierw makiety do akceptacji, potem kod; efekt szkła i najnowsze biblioteki wpisane do właściwych etapów. Czcionka w APK przeniesiona do etapu 2b.

## 0.29.0-preview

Etap 1 planu wyglądu (`docs/plan-wyglad.md`): nawigacja adaptacyjna, przewidywany gest Wstecz, ekran startowy, kolory z tapety.

- **Nawigacja:** `NavigationSuiteScaffold` z biblioteki `material3-adaptive-navigation-suite` zamiast ręcznego paska dolnego i bocznego. Pionowo nowy, niższy pasek dolny (Material 3 Expressive), poziomo (≥ 600 dp) pasek boczny, na tabletach wybór biblioteki; gdy zakładki z etykietami nie mieszczą się w wysokości paska bocznego (duża czcionka, niski ekran), niski pasek dolny z ikoną obok etykiety, bo pasek boczny biblioteki się nie przewija. Kropka spóźnionych dawek i kolory jak dotąd.
- **Przewidywany gest Wstecz:** `android:enableOnBackInvokedCallback="true"` (animacja powrotu do pulpitu) i w pełnoekranowych oknach (`FullScreenBody`) podgląd w trakcie gestu: okno się zmniejsza, odsuwa od krawędzi i zaokrągla, po wycofaniu wraca, po puszczeniu zamyka się jak przyciskiem „X”.
- **Ekran startowy** (`core-splashscreen` 1.2.0): ikona aplikacji na jej niebieskim tle zamiast białego mignięcia przy zimnym starcie (`Theme.Leki.Starting`).
- **Kolory z tapety** (Material You, Android 12+): Ustawienia → Ogólne → „Kolory z tapety”, wspólne dla wszystkich osób jak motyw (`Settings.dynamicColor`, kopia: `dynamicColor`, zapisywane tylko gdy włączone). Akcent, tło, karty i tekst z dynamicznego schematu, kolory ostrzeżeń i błędów z palety Kobalt; raporty i wydruki zawsze w palecie Kobalt.
- **Zrzuty:** nowe `szkielet-pionowo`, `szkielet-poziomo` i `szkielet-poziomo-duza-czcionka` (cała aplikacja z nawigacją).

## 0.28.0-preview

Etap 0b planu wyglądu (`docs/plan-wyglad.md`): AGP 9 i najnowsze biblioteki Compose, bez zmian funkcji i wyglądu.

- **Narzędzia:** Android Gradle Plugin 8.13.2 → 9.5.3 z wbudowaną obsługą Kotlina (usunięta wtyczka `org.jetbrains.kotlin.android`), Gradle 8.14.3 → 9.9.4 (wrapper), Kotlin 2.3.21 → 2.4.21, `compileSdk` 36 → 37.1 (`targetSdk` bez zmian, 35).
- **Biblioteki:** Compose BOM 2026.06.00 → 2026.12.00 (Compose UI 1.13, Material 3 1.5 z komponentami Expressive), core-ktx 1.20.0, lifecycle 2.11.1, fragment 1.9.2, Paparazzi 2.0.0-alpha06.
- **CI:** jawna instalacja platformy `android-37.1` i Build-Tools 37 w obu zadaniach.
- Sprawdzone lokalnie: testy `core` (509), lint, build release (R8) i `obok`, 70 zrzutów ekranu bez zmian wyglądu, uprawnienia APK bez zmian (brak INTERNET).

## 0.27.0-preview

Etap 0a planu wyglądu (`docs/plan-wyglad.md`): nowsze narzędzia i biblioteki, bez zmian funkcji.

- **Narzędzia:** Android Gradle Plugin 8.7.3 → 8.13.2, Kotlin 2.0.21 → 2.3.21 (`kotlinOptions` zamienione na `compilerOptions`), `compileSdk` 35 → 36 (`targetSdk` bez zmian, 35).
- **Biblioteki:** Compose BOM 2024.12.01 → 2026.06.00 (Compose UI 1.11, Material 3 1.4), Health Connect `connect-client` 1.1.0-beta01 → 1.1.0 (stabilna), activity-compose 1.13.1, core-ktx 1.18.0, lifecycle 2.10.0, exifinterface 1.4.2, fragment 1.8.9, kotlinx-serialization 1.10.0, coroutines 1.10.2, Paparazzi 1.3.5 → 2.0.0-alpha02 (1.3.5 nie czyta platformy API 36, a alpha03+ wymagają AGP 9).
- **Poprawka wykryta przez nowszy lint Compose:** okno wczytania dziennika cyklu czytało listę osób bez obserwowania zmian (`StateFlow.value` w kompozycji); teraz z obserwowanego stanu.
- Uprawnienia APK bez zmian (brak INTERNET; `ACCESS_NETWORK_STATE` dopisuje ML Kit, było już wcześniej).
- Nowsze wersje (Material 3 1.5, Compose UI 1.13, core 1.19+, lifecycle 2.11+) wymagają `compileSdk 37` i AGP 9.1: osobny etap 0b.

## 0.26.0-preview

Terminy ważności i recepty, cichszy kanał przypomnień, raporty do druku czarno-białego, tekst dla AI z gotowymi liczbami i planem, propozycja nowego wyglądu.

- **Termin ważności opakowania i ważność recepty** w edycji leku (`Med.expires`, `Med.rxUntil`; kopia: pola `expires`, `rxUntil`, zapisywane tylko gdy podane). Ostrzeżenie na ekranie Leki, przy leku w Ustawienia → Leki i powiadomienie o 9:00, gdy zostaje 14 dni lub mniej (`Settings.expiryWarnDays`, kopia: `remind.expiry`, 0 = wyłączone); opakowanie po terminie do skutku, recepta jeszcze 7 dni po utracie ważności; leki zakończone pomijane (`core/.../Expiry.kt`, testy `ExpiryTest`).
- **Zapas leków doraźnych:** prognoza z przeciętnego zużycia z ostatnich 30 dni i ostrzeżenie, gdy nie starcza na kolejną dawkę (wcześniej lek doraźny nigdy nie dostawał ostrzeżenia).
- **Poprawka:** przypomnienie o zapasie zaplanowane po 9:00 na jutro podawało liczbę dni liczoną na dziś (o dzień za dużo); teraz tekst jest liczony na dzień dzwonka.
- **Osobny kanał powiadomień** „Zapas, terminy ważności i kopie zapasowe” o zwykłej ważności (bez wyskakującego okna); przypomnienia o dawkach zostają w kanale o wysokiej ważności.
- **Raporty czytelne bez koloru:** wartości poza zakresem jako puste kółka i puste słupki z obramowaniem, ciśnienie rozkurczowe linią przerywaną, opisy legend bez „czerwone”. Nowa pigułka **„Druk czarno-biały (drukarka laserowa)”** (`Settings.printBw`, kopia: `printBw`): czarne linie i obramowania zamiast kolorów i teł (mniej tonera), także w wydruku zapisu EKG.
- **Tekst dla AI:** sekcja „Najważniejsze liczby (policzone przez aplikację)” (`AiFacts`: zgodność z planem, ciśnienie z odsetkiem pomiarów na progu, leki doraźne, zapas, terminy, wyniki poza zakresem; porównanie z poprzednim okresem tej samej długości), nowy punkt polecenia i nagłówek odpowiedzi `## Wnioski i plan` (wnioski uzasadnione liczbami, kierunek zmian, plan obserwacji i badań do omówienia z lekarzem), wyróżniony w raporcie jak Podsumowanie. Wzorce `ai-*.md` i `report-*.html` odtworzone świadomie.
- **Propozycja przeprojektowania** wyglądu i doboru bibliotek (Material 3 Expressive, nawigacja adaptacyjna, Glance, czcionka w APK, wykresy, etapy i ryzyka): `docs/plan-wyglad.md`.

## 0.25.2-preview

Poprawki z przeglądu kodu (QT, wykresy, pobieranie z zegarka).

- **QT, załamek q:** początek QRS szukany po nachyleniu zatrzymywał się na dnie załamka q, co skracało QT o 10–30 ms. Teraz, gdy przebieg jest tam jeszcze wyraźnie poza linią PR, początek cofa się do miejsca, w którym odchodzi od tej linii (test na sygnale z q).
- **QT przy tętnie 90–100/min:** okno szukania szczytu T kończy się najpóźniej 200 ms przed następnym R, więc wyższy od T załamek P następnego uderzenia nie jest brany za T (wcześniej mogło to dać fałszywie długie QT i alarm).
- **QT przy wyraźnie nieregularnym rytmie:** zapis z wzorcem jak przy migotaniu przedsionków nie dostaje QTc (jeden szablon i mediana RR nie mają wtedy sensu); opis mówi, że QT ocenia wtedy lekarz w 12-odprowadzeniowym EKG, a nieregularny rytm sam jest powodem, by pokazać zapis.
- **QT, przeciąganie znaczników:** palcem nie da się już ustawić QT poza 200–700 ms (wcześniej po puszczeniu wracała bez słowa propozycja aplikacji); te same granice co przyciski.
- **Historia QTc liczona raz:** raport dla lekarza, tekst dla AI i CSV liczyły dla każdego zapisu od nowa wyniki wszystkich wcześniejszych (kwadratowo wiele analiz przy wielu zapisach). Teraz `EcgQt.QtHistory` liczy każdy zapis raz; karta QT liczy historię poza wątkiem interfejsu.
- **Wykres z przybliżaniem:** po pobraniu danych (zmiana zakresu wykresu) gesty przesuwania, przybliżania i dotknięcia działały na starym oknie i przestawały reagować; teraz uruchamiają się od nowa z aktualnym oknem.
- **Pobieranie z zegarka po powrocie:** powrót do aplikacji w ciągu 30 s od poprzedniego odczytu był pomijany i dane nie dociągały się wcale; teraz pobieranie czeka do końca przerwy, a drugi odczyt 30 s później łapie dane przekazane do Health Connect z opóźnieniem. Wyjście z aplikacji przerywa oczekiwanie.

## 0.25.1-preview

**Dane z zegarka: „Doba” odświeża się po pobraniu, a aplikacja pokazuje, kiedy zegarek ostatnio przekazał tętno do Health Connect.** Pobieranie działało „raz tak, raz nie”: po „Pobierz” pojawiał się komunikat „Pobrano dane z zegarka”, a wykres doby kończył się na starszych odczytach, choć w Health Connect były już nowsze.

- **Przyczyna:** „Doba” wczytywała surowe odczyty z Health Connect tylko przy otwarciu i przy zmianie dnia lub okresu. „Pobierz” odświeżało dzienne podsumowania (Przegląd, Trendy), ale nie wykres doby. Do tego aplikacja zegarka (np. OHealth) przekazuje odczyty do Health Connect partiami, z opóźnieniem, więc tuż po pomiarze nowych danych może tam jeszcze nie być.
- **Odświeżanie:** każde pobranie (przycisk „Pobierz”, otwarcie widoku i **powrót do aplikacji**, np. z aplikacji zegarka po synchronizacji, nie częściej niż co 30 s) wczytuje odczyty doby jeszcze raz, bez znikania wykresu. Dotknięcie „Pobierz” w trakcie cichego pobierania nie przepada: wynik pojawia się w komunikacie.
- **Najnowszy odczyt:** pod „Pobierz” widać „Dane do …, najnowszy odczyt 07:28”, a komunikat po pobraniu podaje godzinę najnowszego odczytu tętna w Health Connect (`HealthHr.latestSample`). Gdy ma on ponad 45 minut, aplikacja wyjaśnia, że zegarek przekazuje dane z opóźnieniem, i podpowiada, żeby otworzyć jego aplikację, poczekać na synchronizację i wrócić. Gdy w Health Connect nie ma tętna z 3 dni, podpowiada sprawdzenie zgody na zapis (`WatchTimeline.freshness`, `stamp`, testy w `WatchTimelineTest`).

## 0.25.0-preview

**Widok poziomy: menu z boku, niższy nagłówek i wykres na całym ekranie.** Po obróceniu telefonu nagłówek i dolny pasek zajmowały większość wysokości, a wykres ciśnienia był wąskim paskiem.

- **Menu z boku zamiast dolnego paska**, gdy ekran jest szerszy niż wyższy (od 600 dp szerokości, czyli telefony w poziomie i tablety). Te same zakładki i oznaczenie spóźnionych dawek; menu sięga pod wycięcie aparatu i pasek nawigacji po swojej stronie, a przy dużej czcionce się przewija.
- **Niższy nagłówek na niskim ekranie** (poniżej 480 dp wysokości): jedna linia z tytułem zakładki, bez nazwy aplikacji nad nim. Przełącznik osoby, notatki i Ustawienia zostają. Treść i nagłówek omijają wycięcie aparatu i przyciski nawigacji z boku ekranu.
- **Wykres na całym ekranie:** przycisk ze strzałkami nad każdym wykresem z przybliżaniem (ciśnienie, tętno i inne dane z zegarka) otwiera go na całym ekranie, z ukrytymi paskami systemowymi (wracają po przesunięciu palcem od krawędzi i po zamknięciu). Wysokość wykresu wynika z miejsca na ekranie, legenda jest zawsze widoczna, a na szerokim ekranie suwak i przyciski są w jednym rzędzie. Widoczny fragment jest wspólny z wykresem na ekranie, więc po zamknięciu zostaje to, co było oglądane. Wstecz zamyka pełny ekran.
- Ikona strzałek dodana do `scripts/gen-icons.js`. Skrypt nie miał ikon `Heart`, `Star` i `StarFill`, więc ponowne generowanie usunęłoby je z `PhIcons.kt`. Teraz są na liście.

## 0.24.0-preview

**Orientacyjny pomiar odstępu QT z EKG z zegarka, z opisem dla laika i wskazówką, kiedy pokazać zapis lekarzowi.**

- **Pomiar** (`core/.../EcgQt.kt`, testy `EcgQtTest`): uśrednione uderzenie z surowego przebiegu (mediana zwykłych uderzeń, wyrównanie do odcinka PR), początek QRS z nachylenia, koniec T metodą stycznej jako środek między linią odcinka PR i TP, QTc wg Fridericii (i Bazetta dla porównania), niepewność z rozrzutu między liniami odniesienia i połówkami zapisu.
- **Bramka jakości:** bez wyniku przy zapisie słabej jakości, tętnie powyżej 100/min, załamku T niższym niż 0,08 mV, dużym rozrzucie uderzeń w okolicy T albo niepewności ponad 30 ms, zawsze z wyjaśnieniem i radą, jak zrobić lepszy zapis. Zaszumiony zapis nie daje fałszywego alarmu.
- **Wskazówki bez rozpoznań:** poniżej 450 ms, blisko progu, 450–499 ms (pokaż lekarzowi), od 500 ms (kontakt z lekarzem w ciągu 1–2 dni, 112 przy omdleniu) i wzrost o 60 ms względem wcześniejszych zapisów; zawsze „nie odstawiaj leków samodzielnie”. Progi ze źródłami (Rautaharju 2009, Drew 2010) w `EcgQt.SOURCES`.
- **Karta „Odstęp QT (orientacyjnie)”** w edytorze EKG (`ui/EcgQtUi.kt`): wynik, uśrednione uderzenie z przeciąganymi znacznikami, przyciski „wcześniej / później”, przywrócenie propozycji aplikacji, rozwijany opis „Co to jest QT i co zrobić z wynikiem”.
- **Ręczne znaczniki** zapisywane w EKG (`Ecg.qtOnMs`, `qtEndMs`; w kopii pola `qtOn`, `qtEnd` tylko gdy ustawione, wczytywane tylko w parze i w granicach; starsze kopie bez zmian).
- **Raporty:** raport dla lekarza i PDF zapisu z wynikiem i rysunkiem uśrednionego uderzenia ze znacznikami, tekst dla AI z wynikiem i zmienionym poleceniem (bez rozpoznania, pełne EKG przy QTc ≥ 450 ms, wzroście o 60 ms lub lekach wydłużających QT), CSV z kolumnami QT, QTc i sposobem pomiaru. Opis metody (`EcgInfo`) ma nowy krok „Odstęp QT”.
- Sprawdzone także na kilku prawdziwych zapisach z zegarka poza repozytorium (pliki nie trafiają do repo ani testów).

## 0.23.1-preview

**Zmiana pory leku nie dubluje dawek i nie zmienia wstecz zapasu.** Po dodaniu nowej pory (np. „przed jedzeniem”) i przeniesieniu do niej leku, który był już dziś odhaczony w starej porze, wykres ciśnienia pokazywał tę samą dawkę dwa razy (stara i nowa pora).

- **Przyczyna:** zmiana pory tworzy w leku nową zmianę dawkowania od wybranej daty, a odhaczenia ze starej pory zostawały w zapisie dnia. Plan dnia, zgodność z planem, raporty i zapas brały je pod uwagę tylko według planu, ale pasek dawek na wykresie (`WatchTimeline.events`, `BpChart.doses`) i powiązanie pomiaru ciśnienia z dawkami ±60 min (`BpMedLink`: lista pomiarów, raport, CSV, tekst dla AI) liczyły każde odhaczenie.
- **Odczyt:** wykres i powiązania z ciśnieniem liczą tylko odhaczenia zgodne z planem leku w danym dniu (`isPlannedDose`, `plannedTaken` w `Schedule.kt`), tak jak zapas (`takenUnits`). Dzięki temu dane zapisane przed tą wersją (z podwójnym odhaczeniem) też pokazują jedną dawkę.
- **Zapis:** zapisanie leku ze zmianą pór przenosi odhaczenia, godziny przyjęcia i pominięcia z dni od daty „od” do dziś ze starej pory do nowej (`moveMarksToNewSlots`, pory parowane w kolejności dnia). Jeśli nowa pora jest już odhaczona, stary wpis jest usuwany. Gdy datę „od” ustawi się wstecz, historia, zgodność z planem i zapas się nie zmieniają (wcześniej dni od tej daty wyglądały na nieodhaczone w nowej porze, a zapas rósł o dawki ze starej). Komunikat po zapisie podaje liczbę dni z przeniesionymi odhaczeniami.
- **Usunięcie pory dnia** nie usuwa już jej dawek ze starych zmian dawkowania: pora znika z planu, przypomnień i prognozy, ale wcześniejsze odhaczenia nadal zmniejszają zapas i są widoczne na wykresach (wcześniej zapas rósł wstecz o wszystkie dawki tej pory).
- Testy `SlotChangeTest` (dane zmyślone): podwójne odhaczenie z wcześniejszych wersji, przeniesienie dzisiejszego odhaczenia z godziną, nowa pora już odhaczona, zmiana od daty wstecz z pominięciem, sama zmiana dawki, pora usunięta z planu bez zastępstwa, usunięcie pory a zapas i wykres, nowy lek.

## 0.23.0-preview

**Jeden wykres z przybliżaniem dla ciśnienia i danych z zegarka: gładka krzywa albo słupki, z przyjętymi lekami na osi.** Linia łamana z kropkami przy każdym przedziale wyglądała na poszarpaną, a wykres ciśnienia dało się tylko przewijać.

- **Ciśnienie na wspólnym wykresie** (`ZoomChart`, dane w `core/.../BpChart.kt`, testy `BpChartTest`): skurczowe i rozkurczowe z zacienionym polem między nimi (albo słupek od rozkurczowego do skurczowego), progi z Ustawień jako przerywane linie z wartością, wartości na progu lub powyżej na czerwono, przybliżanie, przesuwanie, suwak i podpis po dotknięciu (data, godzina, ciśnienie, tętno). Szczegółowość dobiera się do widoku: pojedyncze pomiary, a po oddaleniu średnie dnia, tygodnia albo 30 dni (z zakresem skurczowego i liczbą pomiarów).
- **Przyjęte leki na wykresie ciśnienia:** pasek nad wykresem z dawkami przyjętymi o zapisanej godzinie (także doraźnymi), bliskie łączone w znacznik z liczbą; jeśli któryś lek ma „Lek na ciśnienie”, tylko takie leki (`BpChart.doses`).
- Wspólny wykres obsługuje kilka serii (`ZSeries`: tętno średnie i spoczynkowe, skurczowe i rozkurczowe) z legendą, a poziom szczegółowości wybiera z liczby widocznych punktów (`ChartMath.countIn`, `pickByCount`), co działa też przy rzadkich pomiarach. Wykres ciśnienia w raporcie dla lekarza (`Trend`) się nie zmienia.

- **Przełącznik „Krzywa / Słupki”** nad każdym wykresem w „Dobie” i „Trendach” (jeden wybór dla całego widoku). Krzywa: gładka linia średnich z gradientem pod spodem, bez kropek (kropki tylko przy rzadkich danych i przy wybranym punkcie). Słupki: od najniższej do najwyższej wartości w przedziale, z kreską średniej, zaokrąglone.
- **Gładkość bez zmyślania:** krzywa monotoniczna (Fritsch–Carlson, `ChartMath.monotoneSlopes`) przechodzi dokładnie przez średnie z przedziałów i nie rysuje szczytów ani dołków, których nie ma w danych.
- **Mniej punktów na ekranie:** co najmniej 4 dp szerokości na punkt (słupki 8 dp), więc cała doba ma przedziały 30-minutowe, a szczegóły do 1 minuty widać po przybliżeniu.
- **Trendy grupowane jak w aplikacjach zegarków:** przy 90 dniach i roku tygodnie albo okresy 30-dniowe (najniższa, średnia z dziennych średnich, najwyższa, liczba dni; `ChartMath.bin`), po przybliżeniu pojedyncze dni; tętno spoczynkowe grupowane tak samo.
- Podpis wybranego punktu w dwóch wierszach (czas, wartości).
- Testy `ChartMathTest`: grupowanie dni w tygodnie, krzywa bez przestrzelenia przy gwałtownym skoku, płaska w szczycie.

## 0.22.1-preview

**Czytelniejsze wykresy z zegarka: większe przybliżenie, przesuwanie i drobniejsze przedziały.** W 0.22.0 pionowe linie zdarzeń zasłaniały wykres (zwłaszcza przy 7 dniach), przybliżenie powiększało tylko te same godzinne przedziały, a przesuwanie konkurowało z przewijaniem ekranu.

- **Szczegółowość rośnie z przybliżeniem:** zakładka „Doba” liczy przedziały 1, 2, 5, 10, 15, 30, 60 i 120 minut, a wykres sam wybiera najdrobniejsze, które mieszczą się na ekranie (cała doba: 15 min, 3 godziny: 2 min, godzina: 1 min). Najmniejsze okno to 20 minut.
- **Zdarzenia w osobnym pasku nad wykresem** zamiast pełnych pionowych linii: ◆ pomiar ciśnienia, ● przyjęta dawka, bliskie zdarzenia łączą się w znacznik z liczbą; dotknięcie znacznika pokazuje listę z godzinami i przerywane linie przez wykres.
- **Przesuwanie i przybliżanie:** jeden palec w poziomie przesuwa (pionowy ruch dalej przewija ekran), dwa palce albo podwójne dotknięcie przybliża, przyciski −, +, ‹, › i „Całość”, a pod wykresem **suwak z podglądem całego okresu** (przeciąganie i dotknięcie przenosi widok). Pod wykresem widać też aktualny zakres godzin i szerokość przedziału.
- **Doba otwiera się na godzinach z danymi** (od pierwszego do ostatniego odczytu lub zdarzenia), a nie na całych 24 godzinach z kilkoma godzinami odczytów w rogu.
- Zakres min–max jako półprzezroczyste pasmo zamiast kresek, podziałka osi czasu dopasowana do przybliżenia (od 5 minut do 90 dni, data o północy), pionowa siatka, większy wykres, podpis wybranego punktu nie zasłania linii.
- Logika okna, podziałki, poziomu szczegółowości i łączenia zdarzeń w `core/.../ChartMath.kt` z testami `ChartMathTest`.

## 0.22.0-preview

**Dokładniejsze wykresy danych z zegarka z przybliżaniem.** Do tej pory wykresy miały jeden punkt na dzień (dzienne podsumowania) i nie dało się ich przybliżać.

- **Zakładka „Doba”** w widoku „Dane z zegarka”: surowe odczyty tętna z Health Connect z wybranego dnia, 3 albo 7 dni, pobierane na żywo i **niezapisywane** (kopia nie rośnie), w przedziałach 5, 15 albo 60 minut (zakres min–max i średnia). Na osi czasu **pomiary ciśnienia** (bursztynowe) i **przyjęte dawki leków** z godziną przyjęcia, także doraźne (szare). Statystyki: najniżej/średnio/najwyżej, noc (0:00–5:59) i dzień, najniższa średnia z 30 minut (przybliżenie tętna w czasie snu), udział czasu powyżej 100 i poniżej 50/min; lista pomiarów ciśnienia z tętnem z ciśnieniomierza i z zegarka w tej chwili (±10 min). Przewijanie dni strzałkami, wybór zegarka.
- **Nowy wykres z przybliżaniem** (`ZoomChart`): przybliżanie dwoma palcami i przyciskami +/−, przesuwanie, „Całość”, dotknięcie punktu albo zdarzenia pokazuje wartość i godzinę; oś pionowa dopasowuje się do widocznego fragmentu; linia urywa się w przerwach (dni bez danych, zdjęty zegarek).
- **Zakładka „Trendy”** (dawniej „Wykresy”): dla każdego dnia zakres (min–max), średnia i tętno spoczynkowe (czerwona linia) na jednym wykresie, z pasmem typowego zakresu; saturacja, oddech i HRV z zakresem dnia; okresy 7, 30, 90 dni i rok.
- **Zależność ciśnienia i tętna spoczynkowego** (`WatchAnalysis.correlation`, `Correlation`): współczynnik korelacji Pearsona z ostatnich 30 dni (od 7 dni z obiema wartościami), opis siły według konwencji Cohena, z zastrzeżeniem, że korelacja nie oznacza przyczyny; w przeglądzie, raporcie dla lekarza i tekście dla AI.
- Logika w `core/.../WatchTimeline.kt` (przedziały, statystyki doby, tętno w chwili pomiaru, zdarzenia z dziennika, korelacja) z testami `WatchTimelineTest`.

## 0.21.0-preview

**Analiza i wykresy danych z zegarka.** Do tej pory karta pokazywała same liczby; teraz dane są porównywane z opublikowanymi zakresami dla dorosłych i z własną średnią, z wykresami. Tylko opis liczb ze źródłami, bez rozpoznań (`core/.../WatchAnalysis.kt`, testy `WatchAnalysisTest`).

- **Zakresy ze źródłami** (`WatchRefs`): tętno spoczynkowe 60–100/min (Mayo Clinic, „Heart rate: What's normal?”; u osób wytrenowanych bliżej 40/min), saturacja 95–100% i poniżej 90% jako wartość niska (Mayo Clinic, „Hypoxemia”), częstość oddechu 12–20/min (American Lung Association). Średnie tętno dobowe i HRV nie mają jednej normy, więc dla nich jest tylko porównanie z własną średnią.
- **Spostrzeżenia z ostatnich 7 dni** dla każdego zegarka: położenie względem zakresu z kontekstem (np. niskie tętno spoczynkowe bywa u osób aktywnych, w czasie snu i przy części leków na nadciśnienie; warto pokazać lekarzowi przy zawrotach głowy lub omdleniach), porównanie z 4 poprzednimi tygodniami, liczba odczytów saturacji poniżej 90% (z uwagą o dokładności zegarka i o tym, że nocne spadki warto omówić z lekarzem), dni z oddechem powyżej 20/min, rozbieżność między zegarkami (od 8/min różnicy średnich).
- **Wykresy** (te same co przy wynikach badań, z pasmem typowego zakresu): tętno spoczynkowe, średnie tętno dzienne, saturacja, oddech i HRV, osobno dla każdego zegarka; w aplikacji z 30 dni (karta → „Analiza i wykresy”), w raporcie dla lekarza z okresu raportu. Tekst dla AI dostaje spostrzeżenia.
- **Odchylenia z możliwymi przyczynami:** przy wartości poza typowym zakresem albo wyraźnej zmianie względem własnej średniej (tętno spoczynkowe +5/min, HRV −10%; progi opisu aplikacji, porównanie od 7 dni danych odniesienia) widać „Możliwe przyczyny (do omówienia z lekarzem)” ze źródłem (`WatchCauses`): niskie tętno (Mayo Clinic, Bradycardia: sen i kondycja, leki m.in. na nadciśnienie i rytm serca, niedoczynność tarczycy, elektrolity, bezdech, choroby serca; plus liczba leków z listy osoby), wysokie tętno (Mayo Clinic, Tachycardia), niska saturacja (Mayo Clinic, Hypoxemia: bezdech, choroby płuc, wysokość, błąd pomiaru), szybki oddech (American Lung Association, MedlinePlus), spadek HRV (Harvard Health). Odchylenia są na początku listy; w raporcie dla lekarza i tekście dla AI (oznaczone **ODCHYLENIE**) razem z przyczynami. Bez rozpoznań.
- **Nowy układ:** zamiast długiej karty na ekranie Ciśnienia jest kompaktowy kafelek „Dane z zegarka” (kilka liczb z 7 dni i liczba odchyleń), a dotknięcie otwiera pełny widok z zakładkami **Przegląd** (spostrzeżenia z przyczynami), **Wykresy** (7/30/90 dni, pasmo zakresu ze źródłem) i **Źródła**. Po otwarciu widoku nowe dni dociągają się same, jeśli zgoda Health Connect już jest.
- **Usuwanie źródła:** w zakładce Źródła „Usuń dane z tego źródła i nie pobieraj” (z „Cofnij”), np. dla odinstalowanej aplikacji Braun Healthy Heart, której wpisy w Health Connect zostają; lista pomijanych z „Pobieraj znowu” (`AppState.watchIgnored`, pole kopii `watchIgnored`).
- **Tekst dla AI z danymi z zegarka:** tabela „dzień po dniu” (ciśnienie z dziennika obok tętna spoczynkowego i średniego, saturacji z odczytami poniżej 90%, oddechu i HRV, do 31 dni, główne źródło każdego parametru wypisane nad tabelą) zamiast osobnych tabel tętna i saturacji; w poleceniu nowy punkt zadania „5a. Dane z zegarka”, zasada (dane orientacyjne, szukanie zależności z ciśnieniem i lekami, propozycje badań do rozważenia z lekarzem, bez rozpoznań) i nagłówek odpowiedzi `## Dane z zegarka`, wszystko tylko gdy w okresie są dane z zegarka (bez nich polecenie jak dotąd).
- **Poprawki:** źródło `kaz.bpmandroid` ma nazwę „Braun Healthy Heart (ciśnieniomierz)”; przy saturacji, HRV i oddechu w karcie nie powtarza się „7 dni: 3 dni”; tytuł zakładki w nagłówku zmniejsza się zamiast urwać w połowie słowa („Ciśnieni”).

## 0.20.0-preview

**Tętno z zegarka przez Health Connect.** Zegarki zapisują tętno do Health Connect przez swoje aplikacje (OnePlus Watch 3: OHealth; Garmin Instinct 2: Garmin Connect), więc jedna integracja obsługuje oba (i inne zegarki piszące do Health Connect).

- **Odczyt na żądanie:** karta „Tętno z zegarka” na ekranie Ciśnienia (domyślnie ukryta, włączana w Ustawienia → Moduły aplikacji), przycisk „Pobierz tętno z zegarka” z prośbą o zgodę na odczyt tętna, tętna spoczynkowego i historii (gdy telefon to obsługuje). Bez pracy w tle, bez internetu; aplikacja nic nie zapisuje do Health Connect.
- **Dzienne podsumowania zamiast surowych odczytów** (`core/.../HeartRate.kt`): najniższe, średnie i najwyższe tętno, liczba odczytów i spoczynkowe, osobno dla każdego dnia i aplikacji źródłowej; liczone przyrostowo stronami z Health Connect (`HeartRate.Accumulator`), bez trzymania w pamięci setek tysięcy próbek. Kolejne pobranie zaczyna od dnia przed ostatnim zapisanym i zastępuje ten dzień. Odczyty spoza 25–250/min są pomijane.
- **Raporty:** w części o ciśnieniu raportu dla lekarza i tekstu dla AI podsumowanie okresu dla każdego źródła i tabela do 31 ostatnich dni, z adnotacją, że tętno z nadgarstka jest orientacyjne (bez oceny). Bez danych z zegarka raporty są jak dotąd (fixtures bez zmian).
- **Kopia zapasowa:** nowe pola `hr` (lista podsumowań) i `settings.hrOn`, zapisywane tylko przy wartościach niedomyślnych; uszkodzone wpisy są odrzucane, stare kopie wczytują się bez zmian.
- **Prywatność i Health Connect:** uprawnienia `READ_HEART_RATE`, `READ_RESTING_HEART_RATE`, `READ_HEALTH_DATA_HISTORY`, zapytanie o pakiet Health Connect (Android 13 i starsze) i ekran wyjaśnień `HealthPrivacyActivity` (wymagany do okna zgody). Przycisk „Usuń pobrane tętno” z „Cofnij”.
- **Zależność:** `androidx.health.connect:connect-client` 1.1.0-beta01 (Google, Apache 2.0, bez sieci): ostatnia wersja zgodna z `compileSdk 35` i AGP 8.7 (1.1.0-beta02 i nowsze wymagają `compileSdk 36` i AGP 8.9.1). Ciągnie Guavę i protobuf (R8 je przycina).
- **Saturacja, HRV i częstość oddechu** (na prośbę: OHealth zapisuje je do Health Connect): dzienne podsumowania (`core/.../Vitals.kt`, `VitalKind`, pole kopii `vitals`), dla saturacji liczba odczytów poniżej 90%. Karta pokazuje 7 dni, raporty sekcję „Inne parametry z zegarka” z adnotacją, że zegarek nie jest urządzeniem do rozpoznawania bezdechu (bez oceny); tekst dla AI ma tabelę saturacji. Uprawnienia `READ_OXYGEN_SATURATION`, `READ_HEART_RATE_VARIABILITY`, `READ_RESPIRATORY_RATE`. Informacji o bezdechu Health Connect nie udostępnia.
- Testy `core`: `HeartRateTest` i `VitalsTest` (podsumowania, łączenie, zakres pobierania, nazwy źródeł, kopia, raporty) na zmyślonych danych.

## 0.19.0-preview

Leki doraźne („w razie potrzeby”), ulepszony OCR wyników badań ze strażnikiem jednostek, szybkie tagi kontekstu ciśnienia, filtr „Tylko nowe” w podglądzie Brauna, kontrast obramowań WCAG ≥ 3:1 z poprawkami TalkBack, testy warstwy `Store`/`AutoBackup` oraz minifikacja R8 w wersji `release`.

- **Leki doraźne („w razie potrzeby” / PRN):**
  - W edytorze leku (`MedEditor.kt`) dodano przełącznik **„Stałe pory / Doraźnie (w razie potrzeby)”** z domyślną dawką jednorazową (`Med.prn`, `Med.prnDose`). Leki doraźne nie pojawiają się w stałych porach dnia i nie zaniżają statystyk zgodności z planem.
  - Na ekranie **Leki** (`MedsScreen.kt`) dodano sekcję **„Leki doraźne (w razie potrzeby)”** z szybkim przyciskiem **„Wzięto”** (zapis jednym kliknięciem z możliwością „Cofnij”), przyciskiem **„Więcej”** (zmiana dawki, godziny i powodu/notatki) oraz listą przyjęć w danym dniu.
  - Przyjęcia doraźne (`DayRec.prn`) automatycznie odliczają zapas (`Stock.takenUnits`), uruchamiają opcjonalny stoper, wiążą się z pomiarami ciśnienia w oknie ±60 min (`BpMedLink.kt`, np. doraźny lek na ciśnienie), zapisują się w kopii zapasowej v3 (z pełną zgodnością wstecz) oraz trafiają do raportu dla lekarza (`Report.kt`) i tekstu dla AI (`AiReport.kt`).
- **Lepszy OCR wyników badań i strażnik jednostek (`LabScan.kt`, `Actions.kt`, `ImportExport.kt`):**
  - Parser wierszy OCR (`LabScan.parseRow`) poprawnie rozpoznaje nazwy badań zawierające liczby (np. *Witamina B 12*, *25 OH Witamina D*, *Witamina D3 25 (OH)*) zamiast przerywać na pierwszej cyfrze.
  - Wykrywanie wielu zakresów odniesienia w jednym wierszu (np. `K: 12,0 - 16,0  M: 14,0 - 18,0`): jeśli parametr w aplikacji ma już zakres, parser dobiera najbliższy pasujący; w przeciwnym razie ostrzega (`WarningKind.Range`).
  - Kontrola jednostek przy imporcie wyników badań z pliku JSON (`previewLabsMerge` / `applyLabsMerge`): parametry o niezgodnej jednostce (np. `mmol/l` vs `mg/dl`) są wykrywane, pomijane przed zapisem (żeby nie zniekształcić wykresu trendu) i wypisywane w oknie potwierdzenia.
- **Ulepszenia ekranu Ciśnienia i podglądu Brauna (`BpScreen.kt`, `BpDeviceSheet.kt`):**
  - Szybkie tagi kontekstu pod polem notatki pomiaru (*spoczynek*, *po wysiłku*, *ból głowy*, *lewe ramię*, *prawe ramię*).
  - W podglądzie importu z Brauna dodano filtr **„Tylko nowe”** (domyślnie zwija już zapisane duplikaty, gdy są nowe pomiary, oraz wyświetla jasny komunikat, gdy wszystkie pobrane rekordy są już w dzienniku).
- **Wygląd, kontrast WCAG i dostępność (TalkBack):**
  - Dodano wyraźniejsze obramowanie pól formularza i przycisków (`Palette.ctlLine`, kontrast ≥ 3:1 względem tła karty w obu motywach) przy zachowaniu delikatnych linii kart (`pal.line`).
  - Uzupełniono opisy semantyczne TalkBack na polach tekstowych, liczbowych, polach daty/godziny i listach rozwijanych (`Components.kt`).
  - Zastąpiono ostatnie znaki Unicode wektorowymi ikonami `Ph.*`: `Ph.Star` / `Ph.StarFill` w `LabsScreen.kt` oraz `Ph.Check` w `StatusPill("Komplet")` w `MedsScreen.kt`.
- **Testy `Store`/`AutoBackup` i minifikacja R8 (`release`):**
  - Wstrzykiwalne `FileOps` w `Store.kt` i nowe testy JVM (`StoreAndAutoBackupTest.kt`) pokrywające zapis atomowy, ponowny odczyt, odzyskiwanie z `.bak`, kwarantannę uszkodzonego pliku oraz rotację i szyfrowanie `AutoBackup` (uruchamiane także w CI).
  - Włączono **R8 (`isMinifyEnabled = true`, `isShrinkResources = true`)** dla wersji `release` i `obok` z regułami `app/proguard-rules.pro` (zachowującymi most `@JavascriptInterface` modułu Cykl, ML Kit oraz widżet), wyraźnie zmniejszając rozmiar APK.

## 0.18.2-preview

Domyślne ukrycie karty ciśnieniomierza Bluetooth dla osób, które go nie używają, spójna kolorystyka pomiarów ciśnienia i ikony tętna oraz szybka przyrostowa synchronizacja pamięci Braun BUA6350.

- **Ciśnieniomierz Bluetooth ukryty domyślnie (`Settings.bpBleOn = false`):**
  - Karta synchronizacji Braun ExactFit 5 Connect (BUA6350) na ekranie **Ciśnienie** jest domyślnie ukryta, dzięki czemu osoby wpisujące pomiary ręcznie mają czystszy ekran.
  - Włącznik **„Ciśnieniomierz Bluetooth (Braun)”** dodano w **Ustawienia → Moduły aplikacji** (pod modułem Ciśnienie, per osoba). Format kopii zapasowej v3 zachowuje pełną zgodność wstecz (pole zapisywane wyłącznie gdy włączone).
- **Spójne kolory pomiarów ciśnienia i monochromatyczna ikona tętna:**
  - Zastąpiono systemowe czerwone emoji `♥` monochromatyczną ikoną wektorową `Ph.Heart` (dopasowaną do palety Kobalt i Łupek w motywie jasnym i ciemnym) na ekranie Ciśnienia i w podglądzie importu z Brauna.
  - Ujednolicono kolory liczb pomiarów (`LatestInfo`, `BpRows`): wartości skurczowe/rozkurczowe wyświetlane są neutralnym, kontrastowym kolorem tekstu (`pal.ink`), a kolor alarmowy (`pal.danger`) zarezerwowano wyłącznie dla progu krytycznego ≥180/110. Podwyższone i niskie pomiary sygnalizuje zwarta plakietka statusu (`StatusPill`), a karty historii (`PeriodCard`) używają neutralnego opisu z subtelną kropką statusu zamiast brązowego tekstu.
  - Złagodzono odcień ostrzeżeń w motywie jasnym (`LightPalette.warn`: `#B45309` na `#FFF7ED`, kontrast WCAG AA) zamiast ciemnego brązu.
- **Szybka synchronizacja przyrostowa Bluetooth Braun BUA6350 (`BpSync`, `BpImport`):**
  - Ciśnieniomierz przechowuje maksymalnie **60 pomiarów na użytkownika** (120 łącznie w pamięciach A i B). Zwykła synchronizacja czyta teraz pamięć **od najnowszych rekordów** i kończy pobieranie wcześnie po napotkaniu **3 kolejnych już zapisanych pomiarów** (`BpImport.INCREMENTAL_STOP_AFTER_KNOWN`), skracając typowy codzienny odczyt z ok. 12–15 s do ok. 1 s (przy nieustawionym zegarze urządzenia nadal czytana jest cała pamięć).
  - W arkuszu **Urządzenie** dodano przycisk **„Pobierz całą pamięć”**, gdy potrzebny jest pełny ponowny odczyt całego slotu.

## 0.18.1-preview

Kompleksowe poprawki po przeglądzie kodu (4 paczki: bezpieczeństwo i BLE Braun, raporty PDF/AI/CSV w palecie Kobalt, trwałość danych i pamięć, Android Lint oraz bramka jakości w CI) i odświeżone kobaltowe zrzuty modułu Cykl.

- **Bezpieczeństwo, prywatność i blokada aplikacji (Paczka 1):**
  - `LockScreen` i `MainActivity`: przechwytywanie gestów dotykowych na poziomie `PointerEventPass.Main`, obsługa przycisku Wstecz (`BackHandler`) oraz czyszczenie semantyki warstwy pod blokadą (`clearAndSetSemantics`), żeby za zablokowanym ekranem nie dało się przewijać ani czytać treści przez TalkBack.
  - Prywatność eksportu do AI i CSV: pełne `UNICODE_CASE` (`(?iu)`) w `Studies.stripIdentifiers` i `StudyText` (wycinanie wielkich liter z polskimi znakami z OCR, np. `ŁUKASZ`, `IMIĘ I NAZWISKO:`), oczyszczanie także tytułu i placówki badania w `AiReport.kt`, odizolowany kontekst dla AI per osoba w `ReportScreen.kt` (z `remember(activeId, revision)` i memoizacją `AiReport.build`) oraz zaostrzona ochrona przed formułami CSV (`trimStart()`, `\t`, `|`, `Locale.ROOT`).
  - Odporność BLE Braun (`BpSyncService`, `BpSync`, `BraunBpSession`, `BpScreen`, `BpDeviceSheet`, `BpBle`, `BpImport`, `BpMedLink`): gwarancja wywołania `startForeground` przed wczesnym zakończeniem usługi, globalny limit 5 min + `onTimeout()`, zamykanie GATT w `withContext(NonCancellable)`, brak połykania `CancellationException` i `status=19`, typowane dopasowanie `PendingOp` (późny callback `onMtuChanged` nie rozwiązuje `DISCOVER`), anulowalny fallback, odświeżanie gotowości po powrocie z Ustawień (`LifecycleResumeEffect`), przeliczanie duplikatów przy każdej zmianie osoby w podglądzie, poprawny `sfloat()` dla wartości kPa z `exp != 0`, obsługa `clockNotSet` / nieustawionego zegara urządzenia (w tym `originKey` z `unset:<hex>`), obsługa `parseClock` z opcjonalnym AES, odporność `requiresAes` na prefiks `"v"` oraz poprawne wiązanie dawek wieczornych po północy w `BpMedLink`.
- **Raporty PDF, AI i CSV w palecie Kobalt (Paczka 2):**
  - Spójna paleta **Kobalt i Łupek** (`#1E4DB7`) w `Report.kt` i `EcgReport.kt` (usunięcie pozostałości zieleni Sage `#0B6B58`), szary kolor pasów zakłóceń w wykresie EKG zgodny z legendą oraz nagłówek CSP w generowanych dokumentach HTML.
  - `Markdown.kt`: zamiana ułamków LaTeX `\frac{a}{b}` na `a/b` (kluczowe dla dawek w odpowiedziach AI), obsługa delimiterów `\(...\)` i `\[...\]`, ochrona fragmentów `` `code` `` przed formatowaniem pogrubienia/plakietek, poprawny podział komórek z `\|` oraz równomierne dzielenie długich tabel AI na grupy 5-wierszowe dla druku A4.
  - Łamanie stron A4 i wykresy: usunięcie `break-inside:avoid` na długich kartach/badaniach opisowych, `overflow-wrap:anywhere` i `overflow-x:visible` w `@media print`, poprawa szerokości segmentów wykresu BP >120 dni (`dayWidthOverride`, wykres ≤780 px), dynamiczna oś Y i `printTable` w `CyklReport.kt`, poprawa przecieku `Activity` i sprawdzenie `isFinishing`/`isDestroyed` w `Platform.printHtml`.
  - Pełniejsza prezentacja Brauna i `BpMedLink`: etykieta `Braun (A/B)`, znacznik „czas przybliżony” (`clockNotSet`), pogrubiona sygnalizacja nieregularnego rytmu i jej zliczanie w podsumowaniu PDF (także >45 dni) oraz AI, adnotacje powiązanych dawek ±60 min (`BpMedLink`) w szczegółach pomiarów, oznaczenie `Med.bpRelated` w tabeli leków AI oraz czytelna kolumna `Nieregularny rytm (urządzenie)` w `Csv.bp`.
- **Trwałość danych, pamięć i logika `:core` (Paczka 3):**
  - `Store.kt` i `AutoBackup.kt`: kwarantanna uszkodzonych plików `.bak` i `.enc` (`sideEnc`, uruchamiana na pierwszym planie w `bootstrap()`), respektowanie `Profiles.mayPersist` przy zapisie, bezstratna podmiana dziennej kopii w `AutoBackup.runNow` (kopia tymczasowa i przeniesienie poprzedniej zamiast wcześniejszego kasowania), `runCatching` wokół Android Keystore w `setEncryption`, `Store.flush()` wykonujące zapis i odświeżenie alarmów tylko przy oczekujących zmianach oraz usunięcie pełnych wyjątków z `Log.e` (logowana wyłącznie nazwa klasy wyjątku).
  - Brak fałszywych potwierdzeń w trybie tylko do odczytu (`store.readOnly`) w `Reminders` i `CyklScreen`, bezpieczne uruchamianie zapisu pliku w `CyklScreen` oraz zwalnianie dużych bitmap w `finally` / `DisposableEffect` w `EcgScreen`, `OcrEngine`, `ScanFlow`, `StudyImages` i `SettingsScreen`.
  - Logika `:core`: odrzucanie pomiarów `sys <= dia` i deduplikacja `ev:<id>` w `Backup.normalize()`, globalny limit zdjęć `Studies.MAX_ALL_CHARS` między profilami w `Backup.parseAll()` i `Profiles.planAdd()`, spójność `EcgResult.quality` z flagą `"poor"`, zastępowanie ID `ev:` przy imporcie skanu w `LabScan.apply()`, ostrzeżenia na żywo `bpLiveStatus` także dla skrajnych wartości (30..300 / 20..200), `setWater(d, 0)` nieujemne, czyszczenie nieaktualnego MAP w `saveBp` i `DayRec.results` w `deleteEvent` (z pełnym „Cofnij”), odtwarzanie listy profili z plików przy braku `profiles.json`, limit `freeId` do `p2..p99`, zerowanie hasła `PBEKeySpec` i walidacja wersji/szyfru w `BackupCrypto.decrypt()`.
- **Android Lint, zasoby i CI (Paczka 4):**
  - Usunięto wszystkie 20+ błędów Android Lint (`StateFlowValueCalledInComposition` w `EcgScreen`, `ImportExport`, `Profiles`, `SettingsScreen`, `ScreenshotTest`; `ProduceStateDoesNotAssignValue` w `MainActivity.TimerBanner`), ujednolicono `collectAsStateWithLifecycle` w `MedsScreen` i `EncryptionUi`, usunięto zbędne gałęzie `SDK_INT >= 26` w `Reminders.kt`.
  - Przeniesiono teksty widżetu z `widget_bp.xml` do `strings.xml`, dodano monochromatyczną ikonę adaptacyjną (`ic_launcher_monochrome.xml`) dla Androida 13+ oraz włączono `:app:lintDebug` jako bramkę jakości w `.github/workflows/apk.yml`.
  - Odświeżono zrzuty modułu Cykl (`docs/zrzuty/cykl-dzis-puste-jasny.png` i `ciemny.png`) w spójnej palecie **Kobalt i Łupek**.
- **Testy:** 434 testy w `:core:test` (wszystkie zielone, zaktualizowane fixtures `ParityTest`), 122 testy w `cykl/`, **0 błędów Android Lint**, pozytywna kontrola inwariantów i braku uprawnienia `INTERNET` w APK (`debug`, `release`, `obok`).

## 0.18.0-preview

Integracja ciśnieniomierza Bluetooth **Braun ExactFit 5 Connect (BUA6350)** (całkowicie offline, bez kasowania pamięci urządzenia) oraz odświeżenie palety kolorów i czytelności interfejsu (**Kobalt i Łupek**, bez zieleni Sage). Format kopii zapasowej v3 pozostaje w pełni zgodny wstecz, a aplikacja nadal nie ma uprawnienia `INTERNET`.

- **Synchronizacja Bluetooth Braun ExactFit 5 Connect (BUA6350):**
  - Parser i logika w `:core` (`BpBle.kt`, `BpImport.kt`): obsługa 19-bajtowych rekordów pomiaru (mmHg i kPa→mmHg), zegara urządzenia (wykrywanie nieustawionego zegara i rozjazdu >10 min), liczników pamięci, opcjonalnego szyfrowania AES-128-CBC (gdy wymaga tego firmware) oraz deterministycznego klucza `originKey` do wykrywania duplikatów (plus heurystyka ±2 min dla wpisów ręcznych).
  - **Bezpieczeństwo sprzętowe (`WriteBlocklist`):** twarda blokada zapisów do resetu fabrycznego (`598040AF…`), aktualizacji firmware TI OAD / OTA (`F000FFC0/1/2…`, `D874AEA1…`, `BDF86A20…`), kasowania pamięci (`2DF251D7…`) i zdalnego uruchamiania pomiaru (`53EBC2CE…`), sprawdzona testami jednostkowymi. Pamięć urządzenia nigdy nie jest kasowana.
  - **Warstwa BLE i usługa pierwszoplanowa (`app/.../bp/`):** skaner BLE (limit 60 s, filtr usługi `56484AAE…`), kolejkowana sesja GATT na korutynach z obsługą Androida 8–16 (API 26–35) i automatycznym ponawianiem po rozłączeniu GATT status 19 (do 3 prób), usługa pierwszoplanowa `connectedDevice` (`BpSyncService`) z prywatnym powiadomieniem bez wartości ciśnienia ani MAC oraz przyciskiem „Anuluj”.
  - **Interfejs synchronizacji (`BpScreen.kt`, `BpDeviceSheet.kt`):** pasek stanu i przyciski „Synchronizuj” / „Urządzenie”, pełnoekranowy arkusz parowania (wyjaśnienie uprawnień przed prośbą systemu, zamaskowany MAC, przypisanie slotu A/B do osób — slot B domyślnie pyta o osobę, ostrzeżenie o aplikacji Braun Healthy Heart, „Zapomnij”) oraz okno podglądu przed zapisem z polami wyboru, odznaczonymi duplikatami i możliwością cofnięcia („Cofnij”).
  - **Nieregularny rytm serca i brak nieprawidłowego MAP:** bit 0 statusu zapisywany jako `irregularHeartbeat` (obok `statusRaw`) z neutralną etykietą „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)”; bajty 5–6 nie są wyświetlane, rysowane ani wstawiane do raportów jako MAP.
  - **Kopia zapasowa v3 i edycja:** rozszerzony model `Bp` (10 opcjonalnych pól zapisywanych tylko gdy różne od domyślnych); ręczna edycja pomiaru z Brauna (`saveBp`) zachowuje `originKey` i metadane urządzenia, zapobiegając duplikatom przy kolejnej synchronizacji.
- **Powiązanie pomiarów z dawkami leków (`BpMedLink.kt`, `Med.bpRelated`):**
  - Nowe opcjonalne oznaczenie **„Lek na ciśnienie”** w edytorze leku (zapisywane w kopii v3 tylko gdy włączone).
  - Na ekranie Ciśnienia przy najnowszym pomiarze i na liście pomiarów wyświetlane są odhaczone dawki w oknie ±60 min (z obsługą przejścia przez północ i pierwszeństwem leków na ciśnienie).
- **Eksport CSV, raporty PDF/AI i powiadomienie bezpieczeństwa:**
  - `Csv.bp` wzbogacony o kolumny `Źródło` i `Status urządzenia` (`0xXXXX`).
  - Raport dla lekarza (PDF) i tekst dla AI uwzględniają źródło z urządzenia oraz sygnalizację nieregularnego rytmu serca, nigdy nie wypisując nieprawidłowego MAP ani surowych bajtów (`rawHex`). Wiersze pomiarów ręcznych pozostały bez zmian (`ParityTest` bez zmian).
  - Po synchronizacji ze świeżym pomiarem ≥180/110 lub <90/50 (z ostatnich 24 h) wyświetlane jest prywatne powiadomienie bezpieczeństwa bez podawania wartości na ekranie blokady.
- **Nowy system wizualny — Kobalt i Łupek (M-UX):**
  - Nowa paleta jasna (`#F4F6FA` / `#FFFFFF` / `#1E4DB7`) i ciemna (`#0C1018` / `#141A26` / `#8AB4FF`) z kontrastem WCAG AA (≥ 5,6:1 w jasnym, ≥ 6,7:1 w ciemnym) w całej aplikacji, ikonach, widżecie, powiadomieniach i nakładce modułu Cykl (`host.css`), bez zieleni Sage.
  - Podniesiona bazowa typografia (`bodyLarge = 16 sp`, etykiety CTA ≥ 13 sp, opisy ≥ 13 sp), etykieta motywu **„Systemowy”** (zamiast „Auto”, przy zachowaniu zapisu `"auto"` w kopii v3), responsywna karta ostatniego pomiaru ciśnienia na wąskim ekranie (320 dp, czcionka 130%) oraz nowe zrzuty Paparazzi (`cisnienieBraun`, `cisnienieBraunCiemny`, `waskiCisnienieBraun`).
- **Testy:** 418 testów w `:core:test` (24 w `BpBleTest`, 10 w `BpImportTest`, 5 w `BpMedLinkTest`, 3 w `BpExportReportTest`, rozszerzony `BackupTest`), pełna zgodność `ParityTest` i kontrola inwariantów (`check-invariants.sh`, brak `INTERNET` w APK).

## 0.17.0-preview

Redesign interfejsu (UI) i usprawnienia ergonomii (UX) w całej aplikacji przy zachowaniu pełnego działania offline, prywatności i zgodności dotychczasowych kopii zapasowych.

- **System wizualny i nawigacja:** odświeżona paleta jasna i ciemna („Calm Clinical Sage”, kontrast ≥ 4,5:1), miękkie kapsułowe przełączniki segmentowe na wklęsłym tle (`SegRow`), cyfry o równej szerokości (`tnum`) zamiast surowego kroju maszynowego, kontekstowy nagłówek zakładki z wyraźną kapsułą aktywnej osoby (`PersonSwitcher`) oraz subtelne kropki statusu na ikonach `Leki` (spóźnione dawki) i `Ustawienia` (kończący się zapas lub dawny brak kopii).
- **Plan dnia (`Leki`):** karta podsumowania dnia z kołem postępu (`ProgressRing`), wskazaniem bieżącej pory i pigułkami potasu/wody oraz zwartym ostrzeżeniem o zapasach; przycisk **„Weź porę (N)”** przy każdej porze z przynajmniej dwiema otwartymi dawkami (`markSlot` z możliwością cofnięcia przez „Cofnij”); ergonomiczna karta nawodnienia z przyciskami `−` / `+1` (`stepWater`); przycisk „Dodaj lek” nad kartą dnia, odnośnik „Wszystkie leki” / „Leki i zapasy” pod planem oraz skrót edycji leku z okna pominięcia.
- **Edytor leku:** podział na 3 czytelne karty (1. Lek i wskazówka, 2. Harmonogram z szybkimi presetami dni tygodnia `Codziennie / Pn–Pt / Wybrane dni`, 3. Zapas i zwijane opcje dodatkowe), przypięta stopka `Zapisz` oraz przeniesienie sekcji zakończenia/zamiany/usunięcia na dół ekranu.
- **Ciśnienie:** układ z ostatnim pomiarem, podsumowaniem okresu i wykresem od razu na pierwszym planie oraz rozwijanym formularzem pod przyciskiem **„Dodaj pomiar”** (otwieranym automatycznie przy pustej liście oraz ze skrótu lub widżetu `ACTION_ADD_BP`); **edycja zapisanego pomiaru** (`saveBp`, dotknięcie wiersza z ołówkiem); automatyczny przeskok kursora między polami, podgląd oznaczenia progu na żywo (`bpLiveStatus`) oraz opcjonalny tryb uśredniania dwóch kolejnych pomiarów.
- **Badania i Raport:** przewijane pigułki podzakładek z licznikami (`ScrollPills`) zamiast ściśniętego 5-częściowego paska; wyszukiwarka parametrów w Przeglądzie (`LabFilter.query`); wizualny pasek zakresu odniesienia (`RangeBar`, `labRangeFraction`) przy wynikach i w szczegółach parametru; odświeżona karta „Pakiet na wizytę u lekarza” z pigułkami podsumowania danych z okresu.
- **Poprawki z przeglądu przed scaleniem:** na wąskim ekranie (320 dp) górny rząd Leków mieścił się tylko częściowo (ucięty „Dodaj”) i link „Wszystkie przyjęte” był ściskany do zera, zostawiając pustą kartę: teraz jeden przycisk „Dodaj lek”, lista leków pod planem i osobny odnośnik „Zaznacz wszystkie dawki z dnia jako przyjęte”. Przełączniki segmentowe (`SegRow`) zmniejszają pojedyncze słowo zamiast łamać je w środku („Wszystk-o”). Plakietka „Ostatnie 30 dni” w Raporcie nie jest ściskana do pionowego napisu. „Dla AI (Prompt)” → „Dla AI (tekst)”. Wiersz pomiaru ciśnienia: zamiast przycisku „Edytuj” (ściskał wartość na wąskim ekranie) dotknięcie wiersza z ikoną ołówka. Edycja pomiaru zachowuje porę spoza listy (np. z kopii starszej wersji), dopóki nie wybierzesz innej. Pasek zakresu wyniku bez dolnej granicy („do 115”) nie pokazuje sztucznego „0” ani dolnej granicy normy. Długie imię osoby nie wypycha tytułu i ikon z paska. Godzina pory i „spóźnione: N” obok przycisku „Weź porę” zawijają się między słowami.
- **Wariant testowy obok istniejącej aplikacji (`obok`):** typ kompilacji `:app:assembleObok` o identyfikatorze `pl.asystent.leki.obok`, nazwie **„Leki (Test)”** i granatowym tle ikony instaluje się równolegle obok głównej aplikacji (`pl.asystent.leki`) z osobną pamięcią danych i skrótami, bez nadpisywania codziennego dziennika i niezależnie od klucza podpisu.

## 0.16.3-preview

Ładniejszy i uczciwszy wykres ciśnienia w aplikacji i w raporcie dla lekarza. Powód: linia łączyła pomiary przez kilkudniowe przerwy (wyglądało to jak równy przebieg), podpisy progów nachodziły na dane i były słabo czytelne, codzienna siatka zagłuszała wykres, a wysokie rozkurczowe nie było zaznaczane, gdy skurczowe było w normie.

- **Przerwy w pomiarach:** od 3 dni bez pomiaru linia i zacienione pole się urywają, a przerwa jest szarym polem z podpisem „brak pomiarów” (także na początku i końcu okresu). Krótsze przerwy są łączone. Logika w `core` (`Trend.runs`, `TrendGeo.readingRuns/dayRuns/gaps`).
- **Progi na osi:** wartości progów (np. 135 i 85) są wyróżnione kolorem na osi pionowej i zastępują pobliskie podziałki (`Trend.axisLabels`); podpisy „próg …” nie zasłaniają już ostatnich pomiarów.
- **Osobne oznaczenie skurczowego i rozkurczowego:** czerwony pełny punkt dla skurczowego na progu lub powyżej, czerwona obwódka dla rozkurczowego (`sysHigh`, `diaHigh`). W długich okresach czerwone punkty mają dni ze średnią na progu, a pojedynczy dzień między przerwami ma punkt, żeby był widoczny.
- **Czytelniejszy wygląd:** siatka pionowa co tydzień (co dzień tylko w krótkich okresach), jaśniejsza siatka i linia podstawy, zaokrąglone linie, delikatniejsze pole między skurczowym a rozkurczowym, kreski zakresu dnia tylko tam, gdzie było kilka różnych pomiarów.
- **Aplikacja:** pole między liniami jak w wydruku, legenda z prawdziwymi znacznikami (skurczowe, rozkurczowe, na progu lub powyżej, próg z wartościami) zamiast „● ○”, krótszy opis pod wykresem.
- **Raport dla lekarza:** legenda z progiem z ustawień i oznaczeniem przerw. Zmieniony wygląd wykresu wymagał świadomej aktualizacji fixtures `report-*.html` (poza wykresem i legendą raport bez zmian).
- Liczba testów `core`: 373 (nowe w `BpTrendTest`, `PrintLayoutTest`). Legenda raportu wymienia próg i przerwy tylko wtedy, gdy są na wykresie; ten sam próg szerokości podpisu „brak pomiarów” w wydruku i w aplikacji (`Trend.GAP_LABEL_MIN`).

## 0.16.2-preview

Poprawki z przeglądu kodu (code review) badań opisowych i obrazowych. Powód: kilka sytuacji, w których dane mogły zniknąć po cichu albo trafić tam, gdzie nie powinny.

- **Kopia zapasowa, którą da się wczytać:** zdjęcia badań wszystkich osób razem mają limit ok. 7,5 MB (`Studies.MAX_ALL_CHARS`), żeby kopia całości (także zaszyfrowana) zmieściła się w limicie importu 20 MB. Komunikat przy dodawaniu zdjęcia mówi, który limit jest przekroczony (tej osoby czy wszystkich osób).
- **Bez cichej utraty zdjęć:** „Cofnij” po usunięciu badania i ponowna korekta zapisanego zdjęcia („Przytnij i wyprostuj automatycznie”) sprawdzają limity; gdy zdjęcia już się nie mieszczą, pojawia się komunikat zamiast obcięcia zdjęć przy następnym wczytaniu danych (`restoreStudy` zwraca `null`).
- **Imię i nazwisko poza tekstem dla AI:** gdy imię nie ma trafić do tekstu dla AI, z tytułu, miejsca, opisu i wniosków badań znikają wiersze „Pacjent:”, „Imię i nazwisko:” oraz imię i nazwisko osoby także w odmianie („Jana Testowego” → „[…]”), `Studies.stripPatient`. Nagłówek placówki z imieniem jest usuwany przy wczytaniu z każdej strony PDF, nie tylko z pierwszej.
- **Zapis podczas przetwarzania:** „Anuluj” i „Zapisz” w edytorze badania są nieaktywne, dopóki trwa wczytywanie opisu lub poprawianie zdjęcia.
- **Przypomnienie o kopii** działa też u osoby, która ma tylko badania opisowe.
- **Korekta zdjęcia:** bardzo jasne zdjęcie nie dostaje wzmocnienia kontrastu ponad 2×.
- **„Przygotuj na wizytę”** wymienia w opisie badania opisowe i obrazowe, gdy są.
- **Kopia:** puste pola badania (miejsce, opis, wnioski, podpis zdjęcia) nie są zapisywane; wczytanie bez zmian.
- Liczba testów `core`: 369.

## 0.16.1-preview

Poprawa formatowania opisu badania wczytanego ze zdjęcia lub PDF i jego wyglądu w raporcie dla lekarza. Powód: tekst z odczytu (OCR) miał twarde łamania wierszy w środku zdań, a przy lekko pochylonym zdjęciu wiersze były pomieszane (nagłówek przychodni, data, „Wnioski” i końcówki akapitów lądowały w środku opisu).

- **Kolejność czytania:** wiersze z odczytu są układane od nowa z położenia na zdjęciu. Pochylenie wynika z lewego marginesu (mediana nachylenia), wiersze są prostowane o ten kąt, układane od góry i grupowane w rzędy (adres placówki i data obok siebie). Test z pochylonymi o 3,5°, −3° i 5° stronami i losowo pomieszaną kolejnością (`StudyTextTest`).
- **Akapity zamiast łamania wierszy:** wiersze jednego akapitu są sklejane (przeniesione „korowo-” + „rdzeniowym” zostaje z łącznikiem); nowy akapit zaczyna się po krótkim wierszu kończącym zdanie, po wyraźnym odstępie i po nagłówku z dwukropkiem.
- **Wnioski w osobnym polu:** akapit zaczynający się od „Wnioski” trafia do pola „Wnioski”; w raporcie dla lekarza jest jako „Wnioski: …”.
- **Bez nagłówka i podpisu:** z wczytanego tekstu znikają nagłówek placówki (wszystko przed wierszem z numerem PESEL) oraz podpis i pieczątka lekarza na końcu; z nagłówka odczytywane są tytuł (np. „Badanie ultrasonograficzne”), rodzaj i data badania, wpisywane tylko do nowego, jeszcze nienazwanego badania. Wszystko heurystyczne: tekst trzeba sprawdzić przed zapisem (OCR myli też znaki, zwłaszcza przy słabym świetle).
- **„Uporządkuj podział wierszy w opisie i wnioskach”:** przycisk w edytorze poprawia opisy zapisane wcześniej (złącza wiersze w akapity, ten sam algorytm dla zwykłego tekstu).
- **Raport dla lekarza:** opis i wnioski są akapitami (`<p>`), puste wiersze rozdzielają akapity, pojedyncze łamanie to `<br>`; tekst ma lekko zwiększony odstęp między wierszami.
- **Automatyczne przycinanie i poprawa zdjęć badań:** nowe zdjęcia (np. pasek USG sfotografowany na stole) są domyślnie poprawiane przed zapisem, żeby zostało samo badanie: aplikacja znajduje ciemne kadry na jasnym tle (próg Otsu), **wyprostowuje zdjęcie** (kąt z dominującego kierunku krawędzi, do ±12°), **przycina do kadrów** z niewielkim marginesem i **rozciąga kontrast** (1.–99. percentyl, wzmocnienie najwyżej 2×). Zdjęcie bez tła do odcięcia (strona tekstu, obraz w całości ciemny lub jasny) zostaje bez zmian. Przełącznik „Automatycznie przytnij tło i wyprostuj nowe zdjęcia” (domyślnie włączony) jest nad przyciskiem dodawania zdjęcia, a w podglądzie zapisanego zdjęcia jest przycisk **„Przytnij i wyprostuj automatycznie”** (zmianę cofa „Anuluj” w edytorze). Logika w `core/.../PhotoFix.kt` (testy na syntetycznych obrazach), na telefonie tylko obrót, przycięcie i filtr kolorów.
- Zmiana w `core` (`StudyText.kt`, `PhotoFix.kt`) z testami, w `app` tylko wywołania (`StudyImages`, edytor). Liczba testów `core`: 362.

## 0.16.0-preview

Nowa sekcja **Badania → Opisowe**: badania opisowe i obrazowe (USG, tomografia, rezonans, RTG, endoskopia, echo serca i inne) z opisem, wnioskami i zdjęciami, z wyborem do raportu dla lekarza i do tekstu dla AI. Konspekt i decyzje: `docs/plan-badania-opisowe.md`.

- **Badania → Opisowe:** lista badań (miniatura, data, rodzaj, liczba zdjęć, przyciski **„Edytuj”** i **„Usuń”** przy każdym badaniu; dotknięcie badania też otwiera edycję) i edytor: rodzaj, data, tytuł, miejsce, opis, wnioski, do 8 zdjęć z galerii (pomniejszone na telefonie do 1280 px, JPEG do ok. 260 KB, podgląd, podpis, usuwanie). „Wczytaj opis ze zdjęcia lub PDF” odczytuje tekst wyniku na telefonie (OCR, do 6 stron PDF, bez sieci); wiersze z numerem PESEL (zwykle razem z imieniem i nazwiskiem) są z niego usuwane, a resztę sprawdzasz przed zapisem. Usunięcie badania (z listy albo z edytora, „Usuń to badanie”) ma „Cofnij” (przywraca też wybór do raportów). W edytorze można zmienić wszystkie pola, dodawać i usuwać zdjęcia oraz zmieniać ich podpisy.
- **Wybór do raportów:** Raport → „Dla lekarza” i „Dla AI”: pigułka **„Badania opisowe i obrazowe”** (domyślnie wyłączona, widoczna, gdy są badania) i lista z polami wyboru. Bez wyboru do raportu trafia do 5 najnowszych badań z okresu; po zaznaczeniu tylko zaznaczone, **niezależnie od daty** (takie badania są rzadkie). Wybór jest wspólny dla obu raportów. „Przygotuj na wizytę” włącza sekcję, jeśli są badania.
- **Raport dla lekarza:** sekcja „Badania opisowe i obrazowe”: opis i wnioski tak, jak je wpisano, zdjęcia jako miniatury w rzędzie (44 mm), z adnotacją, że to opisy osoby, a zdjęcia są pomniejszone i nie służą do oceny diagnostycznej. Wydruk nie rozrywa badania (nagłówek, opis i zdjęcia zostają razem).
- **Tekst dla AI:** sekcja „Badania opisowe i obrazowe (opis słowny, bez obrazów)”: opis (do 3000 znaków na badanie) i wnioski, informacja o liczbie zdjęć (same zdjęcia nie trafiają do tekstu), nowy nagłówek w formacie odpowiedzi i zasada dla modelu: obrazów nie widzi, nie ocenia ich i nie stawia rozpoznań z samego opisu. Wiersze z numerem PESEL są z tekstu dla AI zawsze usuwane.
- **Kopia zapasowa:** nowe pola (`studies`, `studyIds` i pigułki) zapisywane tylko przy wartościach niedomyślnych; stare kopie wczytują się bez zmian; uszkodzone wpisy i zdjęcia są odrzucane. Zdjęcia są w stanie osoby (w tym w zaszyfrowanych danych) z limitami: 8 na badanie, ok. 4,5 MB na osobę.
- **Ograniczenia:** zdjęcia z badań nie są czyszczone z danych osobowych (nie dodawaj zdjęcia strony z imieniem i PESEL), nie ma plików DICOM, powiększania z przesuwaniem ani zamazywania; ukryty moduł Badania ukrywa te badania też w raportach.
- **Wczytywanie kopii:** podgląd pokazuje liczbę badań opisowych i zdjęć w pliku (kopia z samymi badaniami nie wygląda jak pusta), a ostrzeżenie „Zastąp wszystkie dane” wymienia badania razem ze zdjęciami.
- **Odczyt opisu z pliku:** PDF jest rozpoznawany po nagłówku „%PDF-”, rozszerzeniu i typie (selektor plików nie zawsze podaje typ), a plik, którego nie da się odczytać jako zdjęcie, jest jeszcze raz próbowany jako PDF (`Studies.looksLikePdf`). Odczyt wyników badań laboratoryjnych bez zmian.
- Zrzuty ekranów (Paparazzi) zakładki Opisowe: z badaniami, pusta i na wąskim ekranie.
- Liczba testów `core`: 347 (nowy: `StudiesTest`, 12 testów).

## 0.15.8-preview

Nowy układ wydruku raportu dla lekarza: bez luk, bez pojedynczych wierszy na stronie i z czytelniejszymi wykresami ciśnienia. Układ sprawdzony na przykładowych (zmyślonych) danych w wydruku do PDF z Chromium (7, 30, 90 i 180 dni, 4–8 stron zamiast 6–9).

- **Podział na strony:** nagłówek sekcji nie zostaje sam na dole strony (trzyma się z tym, co po nim); długie tabele (pomiary, przyjmowanie leków, pominięte dawki, wyniki) są dzielone na równe grupy po 3–5 wierszy, których wydruk nie rozrywa, więc na kolejnej stronie nie ląduje pojedynczy wiersz, a nagłówek tabeli powtarza się na każdej stronie; tabele do 8 wierszy są nierozerwalne. Wykres, blok wyniku jednego badania i pojedynczy zapis EKG (wykres z opisem) nie są rozrywane między strony.
- **Wykres ciśnienia:** jeden styl dla każdego okresu (dotąd do 45 dni był inny wykres niż dłuższe). Wykres ma stałą szerokość strony i nie jest zmniejszany (dotąd okresy powyżej 45 dni dawały bardzo mały wykres): przerywane linie progów z podpisem („próg 135”, „próg 85”), **czerwone punkty dla pomiarów na progu lub powyżej** (w długich okresach dla dni ze średnią na progu lub powyżej), jasne tło między skurczowym a rozkurczowym, cieńsze linie. Długie okresy są cięte na segmenty o szerokości strony (ok. 58, 100 lub 156 dni zależnie od długości okresu), wszystkie w tym samym stylu (średnia dzienna i zakres dnia).
- **Wyniki badań:** wykres parametru i tabela wyników obok siebie (na wąskim ekranie jedno pod drugim), kolumna „Uwagi” tylko gdy któryś wynik ma uwagę; więcej wyników na stronie.
- **Wygląd:** kafelki z podsumowaniem, nagłówki sekcji z cienką linią, marginesy A4 14/12/16 mm.
- Wzorcowe pliki raportów dla lekarza (`report-7/30/all.html`) zmienione świadomie (nowy układ); odtwarza je `WRITE_FIXTURES=1 ./gradlew :core:test --tests '*ParityTest*'`. Raport dla AI bez zmian.
- Wydruk w Androidzie robi systemowy WebView, który może dzielić strony nieco inaczej niż Chromium na komputerze: do sprawdzenia na telefonie (README, „Do sprawdzenia na telefonie”).
- Liczba testów `core`: 335 (nowy: `PrintLayoutTest`).

## 0.15.7-preview

Dane osoby w Ustawieniach (wiek, masa ciała, wzrost) i zmieniony punkt widzenia analizy AI.

- **Ustawienia → Ogólne:** nowe opcjonalne pola **rok urodzenia**, **masa ciała (kg)** i **wzrost (cm)**, osobne dla każdej osoby. Zapisują się tylko poprawne wartości (rok od 1900 do bieżącego, masa 2–400 kg, wzrost 40–250 cm; puste pole = brak). Pod polami aplikacja pokazuje wiek (z roku urodzenia, dokładność do roku) i BMI jako zwykłą liczbę, **bez oceny**. Dane są w kopii zapasowej, zapisywane tylko wtedy, gdy są podane; starsze kopie wczytują się bez zmian. Logika i walidacja w `core/.../BodyInfo.kt`.
- **Tekst dla AI:** w sekcji „Pacjent” pojawia się wiersz „Dane z ustawień aplikacji: wiek ok. …, masa ciała …, wzrost …, BMI …”, jeśli dane podano. W Raport → Dla AI jest pigułka **„Wiek, masa, wzrost”** (domyślnie włączona; widoczna, gdy są dane) do wyłączenia. Dane **nie trafiają do raportu dla lekarza**.
- **Analiza AI jako lekarz i farmaceuta:** polecenie dla modelu każe działać jak zespół lekarza (internisty, w razie potrzeby kardiologa lub nefrologa) i farmaceuty klinicznego, opierać się na aktualnej wiedzy klinicznej i aktualnych wytycznych (towarzystwa polskie i europejskie, Charakterystyki Produktów Leczniczych, bazy interakcji), oceniać wyniki i ciśnienie według aktualnych norm dla wieku pacjenta, uwzględniać wiek, masę, wzrost i BMI przy dawkach i funkcji nerek oraz pisać wprost, gdy wytyczne mogły się zmienić albo model nie jest pewny. Zasady bezpieczeństwa zostają (analiza pomocnicza, bez samodzielnego odstawiania leków i zmiany dawek, pewność wniosków, brak wymyślonych źródeł). Nagłówek w raporcie dla lekarza: „Uzupełnienie: analiza lekarsko-farmaceutyczna (AI)” z adnotacją, że to tekst wygenerowany przez AI i nie jest oceną lekarską.
- Fixtures `ai-7.md`, `ai-30.md`, `ai-all.md` zmienione świadomie (nowe zdania w poleceniu); reszta raportu bez zmian.
- Liczba testów `core`: 329 (nowy: `BodyInfoTest`).

## 0.15.6-preview

Usuwanie analiz AI wprost z listy w Raporcie.

- **Przycisk „Usuń” przy każdej analizie** na liście „Analiza AI jako uzupełnienie” (obok „Edytuj”); do tej pory usunięcie było tylko na dole okna edycji. Komunikat ma przycisk „Cofnij”, który przywraca analizę razem z wyborem do raportu, jeśli była wybrana (`AppState.restoreAnalysis`). Usunięcie wybranej analizy zeruje wybór (do raportu idzie wtedy najnowsza).
- **Lista analiz jest widoczna także przy wyłączonej pigułce „Analiza AI”**, jeśli są zapisane analizy (z podpowiedzią, że w raporcie jest wyłączona), więc można je edytować i usuwać bez włączania sekcji.
- Liczba testów `core`: 323 (nowy: `AnalysisDeleteTest`).

## 0.15.5-preview

Dwie zmiany zgłoszone po użyciu aplikacji: wybór zapisów EKG do raportów i kontrola badania, która przestaje czekać na wynik, gdy wynik już jest.

- **Wybór EKG do raportów:** w Raporcie (karta „Dla lekarza”, a po włączeniu EKG także „Dla AI”) jest lista zapisów EKG z wybranego okresu z polami wyboru. Bez wyboru działa jak dotąd (do raportu dla lekarza 6 najnowszych, dla AI 5). Zaznaczenie zapisu przechodzi do wyboru ręcznego: do **obu raportów** trafiają tylko zaznaczone zapisy z okresu (np. tylko te najgorsze). „Zaznacz wszystkie” i „Automatycznie (najnowsze)” wracają do prostszych ustawień. Pusty wybór ręczny daje w raporcie komunikat „Nie wybrano zapisów EKG do raportu”. Wybór jest ustawieniem osoby (`ReportParts.ecgIds`), zapisywanym w kopii tylko wtedy, gdy jest ręczny; stare kopie otwierają się w trybie automatycznym. Usunięcie zapisu EKG usuwa go też z wyboru. Logika w `core/.../EcgSelection.kt`.
- **Kontrola badania przestaje czekać na wynik:** gdy w dzienniku badań jest już wynik tego parametru z dnia kontroli (wczytany z pliku PDF lub JSON, ze zdjęcia albo wpisany w Badaniach), kontrola na ekranie Leki zamienia się z ramki z polem do wpisania w spokojną linię „Wynik zapisany: …”. Wynik trafia też do kontroli (raport „Kontrole i wyniki” pokazuje go zamiast „brak wyniku”). Dotyczy kontroli z wybranym parametrem badania i wyniku z **tego samego dnia**.
- **Bez dubli, wynik z Badań jest źródłem:** gdy parametr z dnia kontroli jest już w dzienniku badań, pole kontroli nie przyjmuje innego wpisu (zmianę robisz w Badaniach, a kontrola ją pokazuje). Wynik dodany w Badaniach po wpisie ręcznym w kontroli **zastępuje** wynik `ev:<id>` utworzony przez kontrolę (w dzienniku zostaje jeden wynik z tego dnia) i nadpisuje wpis w kontroli. Poprawka wyniku w Badaniach aktualizuje kontrolę, usunięcie wyniku znów otwiera kontrolę (wpis ręczny, który wcześniej zastąpił wynik z Badań, nie wraca). Wynik wpisany tylko w kontroli (nie ma go w Badaniach) można nadal zmienić przyciskiem „Zmień”.
- **Wybór EKG w „Dla AI”:** lista pokazuje i przełącza od 5 najnowszych zapisów (tyle idzie do AI bez wyboru), a w raporcie dla lekarza od 6.
- Liczba testów `core`: 319 (nowe: `EcgSelectionTest`, `EventResultTest`).

## 0.15.4-preview

Kolejne zabezpieczenie numeracji wydań (Obtainium znów proponowało `v0.14.6-preview-b125`, nowsze po dacie, ale z niższym `versionCode` niż zainstalowane `v0.15.2-preview-b123`).

- **Przyczyna:** ręczne uruchomienie workflow (`delete_tag`) na gałęzi domyślnej opublikowało wydanie (job `release` publikuje zawsze na gałęzi domyślnej), a samo scalenie PR do domyślnej też publikuje wydanie z wersją tej gałęzi (0.14.x), niższą niż wydania z gałęzi roboczej (0.15.x).
- **Strażnik publikacji w CI:** przed publikacją job `release` liczy `versionCode` nowego wydania i najwyższy `versionCode` wśród istniejących automatycznych wydań (tagi `v<wersja>-b<numer>`); gdy nowy nie jest wyższy, wydanie **nie jest publikowane, a job `release` kończy się błędem** (czerwony przebieg z komunikatem).
- **Szczegóły strażnika:** błąd pobrania listy wydań przerywa job (nie przepuszcza wydania); liczą się wszystkie wydania niebędące szkicami (także pełne); tagi rozpoznawane wyrażeniem `^v<M>.<m>.<p>(-<sufiks>)?-b<numer>$`, tagi z `-b<numer>` spoza wzoru dają ostrzeżenie, pozostałe (np. `zrzuty-ekranow`) są pomijane; ponowne uruchomienie tego samego przebiegu działa (najwyższe wydanie o tym samym tagu nie blokuje); `versionCode` liczony ze wzoru, zgodność wzoru z APK pilnuje krok „Sprawdź numer kompilacji”.
- **Zasady stałe** w `CLAUDE.md` („Numeracja i wydania”): nie uruchamiać workflow na gałęzi domyślnej, sprawdzać wersję przed scaleniem, po każdej akcji sprawdzać listę wydań.

## 0.15.3-preview

Drobne poprawki P2 z review etapu 2 oraz scalenie kontroli wersji w CI (PR #6, wpis 0.14.6 poniżej w historii).

- **Niezgodny `dekId`:** gdy klucze są czytelne, ale żaden nie ma `dekId` ze znacznika (np. znacznik 2, `keys.bin` 1), czytnik zgłasza `DEK_ID_MISMATCH` (a nie uszkodzony `keys.bin`) i tryb tylko do odczytu; `StorageWriter.writeIfAllowed` w takim stanie niczego nie zapisuje. Klasy blokujące zapisy to właściwość `StorageProblem.blocksWrites` (wszystkie poza uszkodzonym plikiem osoby i błędem uwierzytelnienia treści). Test: znacznik 2, `keys.bin` 1.
- **`state.przed-osobami.json`** jest usuwany przy włączaniu szyfrowania **dopiero po udanej migracji** (zostaje przy cofnięciu i przerwaniu przed zatwierdzeniem; po zatwierdzeniu znika w sprzątaniu). Test z przerwaniem po każdej operacji.
- Liczba testów `core`: 299.

## 0.15.2-preview

Poprawki z review poprawek etapu 2 szyfrowania.

- **Zapisy od startu procesu w zdrowym trybie `enc`:** zapisy czekają na `bootstrap()` tylko wtedy, gdy jest co dokończyć (`Migration.hasPendingWork`: `startover.pending`, znacznik `to-*` lub nieważny, brak znacznika przy `.enc` / `keys.bin`, jawne resztki w trybie `enc`, `.enc` / `keys.bin` w trybie `plain`). Odhaczenie dawki z powiadomienia, widżet i autokopia działają od razu po starcie procesu z odbiornika. Zapis pliku osoby w trybie `enc` jest w `StorageWriter` (test na JVM: start w zdrowym `enc`, odhaczenie trafia do pliku).
- **Po `bootstrap()`, który zmienił dane,** wywoływane jest `onSaved`: alarmy i widżet są odświeżane.
- **Liczba testów `core`:** 296 (293 po 0.15.1 plus 3 nowe).
- **Start procesu w trybie jawnym** (bez plików szyfrowania) zachowuje się jak przed szyfrowaniem: nadal zapisuje kopie uszkodzonych plików (`*.uszkodzony.json`), zapas `state.przed-osobami.json` i indeks `profiles.json`, także z odbiorników; zmiany dotyczą tylko trybu szyfrowanego.

## 0.15.1-preview

Poprawki z review etapu 2 szyfrowania oraz **naprawa numeracji**.

- **Numeracja:** wydanie `v0.14.4-preview-b115` (z gałęzi `feat/szyfrowanie-danych`) miało stary numer wersji i `versionCode` 115, więc Obtainium odmawiało instalacji na wierzch `0.14.5-preview-b107` (numer 1405107). Przyczyna: gałąź nie miała jeszcze zmian z gałęzi domyślnej (wzór `versionCode`) ani podbitej wersji. Wydania `v0.15.0-preview-b117` i nowsze mają wersję 0.15.x i `versionCode` 1500xxx, więc instalują się na wierzch. **Nie instaluj b115** (nie da się go usunąć z sesji, zniknie przy sprzątaniu starych wydań).
- **Start procesu tylko czyta** (patrz niżej wpis o `bootstrap()`), modalny komunikat przy odszyfrowywaniu, ograniczenia w CHANGELOG i reguła logowania w `CLAUDE.md`.

## 0.15.0-preview

**Szyfrowanie danych na telefonie, etap 2 (opcjonalne, domyślnie wyłączone, eksperymentalne).** Plan: `docs/plan-szyfrowanie.md`. Bez włączenia funkcji aplikacja działa jak dotąd (jawne pliki).

- **Ustawienia → Kopie zapasowe i dane → „Szyfrowanie danych na tym telefonie”:** włączenie wymaga kopii z hasłem zapisanej poza aplikacją (wybór pliku), odczytanej z powrotem, odszyfrowanej hasłem i porównanej ze stanem; dopiero potem następuje migracja (znacznik `to-enc`, pliki `.enc`, weryfikacja, znacznik `enc`, usunięcie jawnych plików). Wyłączenie działa odwrotnie i usuwa klucze.
- **Klucz:** KEK AES-256-GCM w Android Keystore (StrongBox, a gdy go brak zwykłe TEE), bez wymagania uwierzytelnienia, żeby alarmy i widżet czytały dane w tle; DEK w `keys.bin` i `keys.bin.2`, szyfrowanie plików programowe.
- **`Store`:** czyta oba formaty według znacznika, zapisuje w trybie wiążącym; przy problemie z kluczem lub znacznikiem **zapisy są wyłączone** (zmiany ignorowane, komunikat na ekranie Leki, kopia z hasłem nadal możliwa, autokopia wstrzymana). Przy starcie: dokończenie „Zaczynam od nowa”, cofnięcie przerwanej migracji, sprzątanie jawnych resztek, kandydatów i osieroconych aliasów.
- **Odczyty w tle** (widżet ciśnienia, alarmy, odbiorniki) idą tą samą ścieżką tylko do odczytu: bez zapisów, bez tworzenia kluczy, bez trybu odzyskiwania.
- **Komunikaty** dla klas problemów (klucz niedostępny, brak klucza po przeniesieniu plików, uszkodzony `keys.bin`, nowsza wersja, inny zestaw kluczy) i przycisk „Zaczynam od nowa” (nowy klucz, stare pliki jako `*.nieczytelny.enc`). Wczytanie kopii przy utraconym kluczu zaczyna od nowego klucza.
- **„Usuń wszystkie dane”** kasuje też pliki `.enc`, `keys.bin*`, `storage.json`, `startover.pending`, pliki pomocnicze, pozostałości `AtomicFile` i aliasy Keystore.
- **Poprawki `core`:** `prepareKeys` tylko przy znaczniku `plain` lub jego braku i bez `.enc`; `enableWithKeys` zawsze od kroku 0 z nowym DEK (po restarcie klucze są sprzątane); `cleanupPlainLeftovers` bierze `dekId` ze świeżo odczytanego znacznika; `StartOver.execute` z wznawianiem; `AesGcmCipher`; za duży plik osoby to uszkodzenie, nie pusta osoba. 296 testów w `core`.
- **Start procesu tylko czyta:** `Store` przy starcie procesu (odbiornik, alarm, widżet, wątek główny) niczego nie zapisuje i nie dotyka kluczy poza odczytem; sprzątanie (dokończenie „Zaczynam od nowa”, cofanie migracji, resztki, osierocone aliasy, kopie uszkodzonych plików) robi `bootstrap()` przy starcie Activity w osobnym wątku, a do tego czasu zapisy są wyłączone, gdy są pliki szyfrowania. Odszyfrowywanie pokazuje modalny komunikat.
- **Ograniczenia tej wersji:** brak automatycznej rotacji KEK przy słabszym wariancie klucza (np. TEE zamiast StrongBox po aktualizacji systemu; rotacja tylko ręczna, jeszcze bez przycisku); po wyjątku lub błędzie cofania migracji zapisy są wyłączone do restartu, a zmiany wprowadzone w tym czasie (np. z powiadomienia) mogą nie zostać zapisane; odtwarzanie znacznika z podglądem obu formatów (etap 3), szyfrowanie `*.uszkodzony.json` przy migracji (są usuwane przez „Usuń wszystkie dane”), brak testów `app` na JVM (Keystore sprawdzany ręcznie na telefonie).

## 0.14.8-preview

Poprawki z review części b etapu 1 szyfrowania (plan: `docs/plan-szyfrowanie.md`). Nadal **bez zmiany zachowania aplikacji** (kod w `core` nie jest jeszcze używany przez `Store`).

- **`dekId` w trybie plain:** niezgodny `dekId` nie unieważnia znacznika `plain` ani `to-enc` (klucze nie są tam wiążące); w `enc` i `to-plain` nadal tak. `Migration.prepareKeys` (krok 0) zapisuje najpierw znacznik, potem `keys.bin` i `keys.bin.2`, każdy sprawdzony przez `unwrap`; test przerwań kroku 0 także przy pozostałych kluczach.
- **`Migration.disable`** kasuje na końcu `.enc`, `keys.bin` i `keys.bin.2`; w trybie `plain` start dokańcza to sprzątanie (kandydaci `.enc` poza błędem klucza, klucze, gdy nie ma `.enc`).
- **`Migration.cleanupPlainLeftovers`:** w trybie `enc` na pierwszym planie usuwa jawne `state*.json` (i zapas sprzed osób) tylko osób, których `.enc` odszyfrowuje się i przechodzi uwierzytelnienie z oczekiwanym `dekId`. Test: po przerwaniu między znacznikiem `enc` a sprzątaniem jawne pliki nie zostają.
- **Cofnięcie wyłączania** kasuje jawny plik tylko osoby z czytelnym `.enc` (fallback osoby bez `.enc` zostaje); weryfikacja w `disable` jest chroniona jak w `enable`.
- **Błąd zapisu znacznika przy cofaniu:** `ROLLBACK_FAILED` / `Recovery.writesMayResume = false`, zapisy zostają zablokowane i nic nie jest kasowane.
- Testy: przerwania w `disable` (znacznik nie zostaje w `to-*`, dokończenie), w cofaniu i w `recoverAfterRestart` (idempotentne), błąd zapisu znacznika, dwa tryby `dekId`. Razem 285 testów w `core`.

## 0.14.7-preview

Szyfrowanie danych, etap 1 część b oraz poprawki z review części a (plan: `docs/plan-szyfrowanie.md`). Nadal **bez zmiany zachowania aplikacji** (kod w `core` nie jest jeszcze używany przez `Store`).

- **`StartOver`:** zapisy są zablokowane, gdy istnieje plik `startover.pending` (także pusty i nieczytelny), do jego usunięcia po ukończeniu operacji.
- **`KeyFile`:** `bindingCandidates` (obie kopie o zgodnym `dekId`, w kolejności `keys.bin`, `keys.bin.2`) i `unwrapBinding` z przejściem na drugą kopię przy błędzie GCM lub klucza; klasa F tylko gdy żadna kopia nie działa. Limit rozmiaru `keys.bin` ok. 1 KB.
- **`DataFile.open(…, expectedDekId)`:** inny `dekId` w nagłówku to osobny wyjątek (`DekMismatchException`), nowa wersja to `NewerVersionException`; limit rozmiaru pliku danych 32 MB; limit `storage.json` ok. 4 KB.
- **Klasy problemów** z osobnymi komunikatami: uszkodzony plik (C) i błąd uwierzytelnienia treści (E) są rozróżniane przy odczycie; dodano `DEK_ID_MISMATCH`.
- **Część b:** `FileOps`, `StorageReader` (reguła odczytu wg znacznika bez żadnego zapisu, także dla procesów w tle; brakujący lub nieważny znacznik przy `.enc` lub `keys.bin` = tryb tylko do odczytu), `Migration` (włączanie i wyłączanie, cofanie przerwanej migracji z licznikiem prób, usuwanie kandydatów poza błędem klucza). Kolejność przygotowania: najpierw znacznik `plain` z nowym `dekId`, potem `keys.bin`.
- Testy: przerwanie po każdej operacji zapisu lub usunięcia w obie strony, zmiana każdego bajtu pliku, śmieci i zły UTF-8 w `keys.bin`, znacznik z dodatkowymi polami i `"v":1.0`, klasy błędów, brak zapisów przy odczycie. Razem 274 testy w `core`.

## 0.14.6-preview (szyfrowanie, etap 1a)

Szyfrowanie danych, etap 1 część a (plan: `docs/plan-szyfrowanie.md`). **Brak zmiany zachowania aplikacji:** nowy kod w `core` nie jest jeszcze używany, poza jedną zmianą w „Usuń wszystkie dane”.

- **Format pliku danych** (`core/.../storage/DataFile.kt`): koperta `LEKI` z wersją, flagami (bit „surowe”), `dekId`, generacją i IV, AAD z identyfikatorem logicznym (rodzaj i osoba, bez nazwy pliku), rozpoznawanie pliku jawnego, zaszyfrowanego, z nowszej wersji i uszkodzonego; błędy klucza, uwierzytelnienia i struktury jako osobne wyjątki.
- **`keys.bin`** (`KeyFile.kt`): format z aliasem KEK i `dekId`, owijanie DEK przez interfejs `KeyWrap`, numeracja aliasów `leki_kek_<n>`, wybór wiążącej kopii po `dekId`.
- **Znacznik trybu** (`StorageMarker.kt`): walidacja (`v`, `mode`, `dekId`, `attempts` 0 do 3), ocena brakującego i nieważnego znacznika (`dekId` zgodny z **którąkolwiek** kopią `keys.bin`), cofanie przerwanej migracji, wspólny licznik prób, pierwszeństwo klas problemów.
- **„Zaczynam od nowa”** (`StartOver.kt`): kroki i plik `startover.pending`; po zabiciu procesu po kroku (1) zapisy są zablokowane do ukończenia kroków (2) i (3).
- **„Usuń wszystkie dane”** kasuje też `*.odrzucony.json` / `.enc`, `*.uszkodzony.enc` i `*.nieczytelny.enc` (`Profiles.isLeftover`).
- Testy w `core`: 5 nowych klas (format, klucze, znacznik, StartOver, pliki pomocnicze). Reguła odczytu, automat migracji i integracja ze `Store` są w części b etapu 1 i w etapie 2.

## Bez zmiany wersji (dokumentacja)

- **Plan szyfrowania danych** (`docs/plan-szyfrowanie.md`, szkic do zatwierdzenia, bez kodu): klucz AES-GCM w Android Keystore, format pliku, migracja odporna na zabicie procesu, utrata klucza, kopie zapasowe, testy, wycofanie.

## 0.14.6-preview

Zabezpieczenia CI po wydaniu z gałęzi z błędną numeracją (`v0.14.4-preview-b115`, `versionCode` 115, Obtainium: „Nie można zainstalować starszej wersji”).

- **Kontrola APK:** krok „Sprawdź numer kompilacji” odczytuje z gotowego APK (`aapt2 dump badging`) `versionCode` i `versionName` i przerywa build, gdy `versionCode` jest niższy niż 1000000 (brak wzoru numeru na gałęzi), nie zgadza się ze wzorem `(wersja)*1000 + przebieg % 1000` albo `versionName` różni się od `appVersionName` w kodzie.
- **Wersja i numer przebiegu przy ręcznym uruchomieniu z gałęzi:** workflow (`workflow_dispatch`) wywołuje Gradle z `-PbuildNumber=<przebieg>` zawsze, a `checkout` pobiera wskazaną gałąź (nie domyślną); wersja jest czytana z `gradle.properties` tej gałęzi. Błąd wynikał z gałęzi sprzed scalenia wzoru numeru, nie z workflow.
- **Ręczne usunięcie błędnego wydania:** nowe pole `delete_tag` w „Run workflow” (job `usun-wydanie`): usuwa wyłącznie prerelease o tagu `v<wersja>-b<numer>`, tokenem workflow (z sesji Claude Code usuwanie wydań jest blokowane).

## 0.14.5-preview

Punkt z listy „Otwarte uwagi z review”: numer wersji przy lokalnej kompilacji.

- **`versionCode` z wersji i przebiegu CI:** numer kompilacji to `numer wersji * 1000 + (numer przebiegu CI % 1000)`, gdzie numer wersji to `major*10000 + minor*100 + patch` (0.14.5-preview i przebieg 101 dają 1405101). Dotąd lokalna kompilacja miała stałe 1, a CI podawało sam numer przebiegu. Lokalnie (bez `-PbuildNumber`) przebieg to 0, więc numer jest zawsze niższy niż w CI dla tej samej wersji i APK z Releases instaluje się na wierzch lokalnej kompilacji. Numery rosną z wersją i przebiegiem, więc aktualizacje z 0.14.4 (numer 100) przechodzą. CI podaje `-PbuildNumber=<przebieg>` zamiast `-PversionCode`; `-PversionCode=N` nadal nadpisuje całość.
- Ograniczenie: przebieg jest brany modulo 1000, więc w obrębie jednej wersji aplikacji numer maleje dopiero po 1000 przebiegach (wtedy podbij wersję).
- Zmiana dotyczy skryptu budowania `app` i workflow; sprawdza ją CI (wynik w nazwie pliku/wydaniu nie zmienia się, a numer widać w `aapt2 dump badging`).

## 0.14.4-preview

Poprawki z review PR #1 (Nexus): dwa P1 dotyczące ochrony danych w `Store`, trzy P2 (limit dawki, CSP, testy magazynu osób).

- **Uszkodzony plik osoby (P1):** osoba odtworzona po uszkodzonym pliku (pusty stan) nie jest już oznaczana do zapisu przy zmianach automatycznych (data kopii zapasowej, wspólny motyw), więc jej pusty stan nie nadpisuje oryginału. Automatyczna kopia zapasowa jest **wstrzymana**, dopóki nie zapadnie decyzja (wczytanie kopii, usunięcie osoby albo przycisk „Zaczynam od nowa”), bo pusta osoba wypierałaby rotacją dobre kopie. Wszystkie odtworzone osoby są zbierane w liście (wcześniej zapamiętywana była tylko ostatnia), a komunikat na ekranie Leki wymienia pliki i ma przycisk „Zaczynam od nowa”. Uszkodzone pliki zostają obok danych (`*.uszkodzony.json`).
- **Wczytanie kopii „Zastąp wszystkie dane” (P1):** kolejność zapisu to nowe pliki, potem lista osób, dopiero na końcu kasowanie starych plików osób; kasowanie jest pomijane, gdy zapis się nie udał. Zabicie procesu w trakcie nie traci danych (zostają stare albo nowe). **Zapas sprzed osób (`state.przed-osobami.json`) nie jest już kasowany przy wczytaniu kopii** (zmiana względem 0.14.3); znika dopiero z pierwszą osobą albo przy „Usuń wszystkie dane”.
- **Limit dawki (P2):** stała `Backup.MAX_DOSE` = 1000 z uzasadnieniem w kodzie (dawki w mg, np. 500 czy 850, były po cichu odrzucane przy wczytaniu; limit nie zależy od jednostki) i test granicy 1000/1001.
- **CSP strony Cykl (P2):** `cykl/src/index.html` ma własny `<meta>` z polityką treści (`default-src 'none'`, skrypt i style tylko wbudowane, obrazy `data:`/`blob:`, `connect-src blob: data:` dla zapisu pliku przez most). Ten sam napis jest w `Cykl.CSP` (aplikacja dokłada go przy składaniu strony), test w `cykl/test` pilnuje zgodności. `cykl.html` przebudowany. Usunięcie `unsafe-inline` zostaje w backlogu.
- **Testy magazynu osób (P2):** logika `Store` bez dysku przeniesiona do `core` (`Profiles`): odczyt listy osób i danych z odtwarzaniem po uszkodzeniu, plany wczytania kopii i dopisywania osób z pliku (wolne identyfikatory, powtórzone imiona, wspólny dziennik „#numer”, limit osób), kolejność zapisu. `ProfilesTest` ma 29 testów. Sam zapis na dysk (`AtomicFile`) zostaje w `Store` (`app`) i nie ma testów na JVM.
- Zmiany w `app` (Store, ekran Leki, `LekiApp`) sprawdza CI (kompilacja, zrzuty); na telefonie nie sprawdzano.

## 0.14.3-preview

Finałowy przegląd części medycznej (EKG, ciśnienie, badania, leki, raporty), kodu i dostępności. Poprawki najważniejsze dla bezpieczeństwa.

- **Ciśnienie:** stałe ostrzeżenie o **bardzo wysokim ciśnieniu (od 180/110)** z wskazówką: odpocznij i zmierz ponownie, przy objawach (ból w klatce piersiowej, duszność, zaburzenia mowy lub widzenia, silny ból głowy) **112**, bez objawów kontakt z lekarzem jeszcze dziś; analogiczna łagodniejsza wskazówka dla bardzo niskiego (skurczowe <90 lub rozkurczowe <50). Pojawia się na ekranie Ciśnienie po ostatnim pomiarze z dziś lub wczoraj, na liście pomiarów („bardzo wysokie”), w raporcie dla lekarza i w tekście dla AI; nie zależy od progów w Ustawieniach. Komunikat o wartościach poza zakresem zapisu mówi, co zrobić. Domyślny próg „niskie” to teraz **90/60** (było 100/60; zapisane wartości zostają). Tętno 20–250.
- **EKG:** zapis **słabej jakości** (dużo zakłóceń, kształt uderzeń, albo zbyt mało czytelnych uderzeń na całej długości zapisu, np. przerwa w sygnale) nie wystawia już tętna ani flag „szybkie tętno”, „jak przy migotaniu przedsionków”, „nieregularny” ani „rytm regularny”: zostaje tylko komunikat o jakości i prośba o powtórzenie (wcześniej szum dawał wiarygodnie wyglądające, błędne wyniki, także w trendzie i raporcie). Etykieta „Rytm regularny” tylko, gdy wszystkie odstępy mieszczą się w 35% mediany, inaczej „Nie wykryto wyraźnych nieregularności”. Tętno w tytułach flag zaokrąglane, nie obcinane. Odczyt z wydruku odrzuca układy, które nie są przebiegiem (czas poza 5–65 s albo amplituda >8 mV, np. siatka w kolorze śladu) z komunikatem o układzie i skali (25 mm/s, 10 mm/mV).
- **Leki:** dawki powyżej 50 jednostek nie są już po cichu odrzucane przy wczytaniu kopii (limit 1000). „Zaznacz wszystkie jako przyjęte” odhacza tylko dawki po porze, nie rusza świadomych pominięć i dawek z późniejszych pór dziś. Odczyt opakowania: moc nie gubi cyfr (np. „10000 IU”, „1 000 mg”, „0,0625 mg”, µg/ug). Powiadomienie stopera na ekranie blokady: „Minął czas stopera po dawce” zamiast wezwania do przyjęcia leku. Zgodność z planem nie pokazuje 100%, gdy brakuje dawek.
- **Badania:** domyślne zakresy: potas 3,5–5,1, sód 136–145; **kreatynina i kwas moczowy bez domyślnego zakresu** (zależą od płci i laboratorium: wpisz z wyniku).
- **Dostępność:** przyciski wyboru (dni tygodnia, powody pominięcia) i wiersze z polami wyboru mówią czytnikowi ekranu, czy są zaznaczone, mają pole dotyku 48 dp; komunikaty błędów w formularzach są ogłaszane; tytuły sekcji są nagłówkami. **Ostrzeżenie o niezapisaniu danych** zostaje na ekranie z przyciskiem „Zamknij”, aż zapis się uda.
- **Prywatność na urządzeniu:** zapasowa kopia sprzed wprowadzenia osób (`state.przed-osobami.json`) jest usuwana razem z pierwszą osobą oraz przy wczytaniu kopii „Zastąp wszystkie dane”.
- **CI:** czyszczenie wydań sortuje po numerze kompilacji (nie po dacie commita), osierocone tagi są wyznaczane po pobraniu listy tagów i wydań (z paginacją), a zadanie wydania ma wspólną grupę współbieżności.
- **README i dane przykładowe:** nowy początek README (krótki opis funkcji i algorytmów, puste zrzuty ekranów, w tym nowe puste ekrany Ciśnienie, Raport, Ustawienia i Moduły aplikacji), katalog `przyklady/` ze zmyślonymi plikami do wczytania (kopia jednej i dwóch osób, dziennik cyklu, wyniki badań) generowanymi i sprawdzanymi testem `SampleDataTest`, zrzuty modułu Cykl w `docs/zrzuty/`.
- **CLAUDE.md:** dodano sekcję „Współpraca z Nexus (reviewer)” (gałęzie `feat/...` i `fix/...`, PR do domyślnej, uwagi `[Nexus]` P0/P1/P2, merge dopiero po `[Nexus] APPROVE` i decyzji właściciela) oraz dopisano stan projektu (co zrobione, czego nie ruszać, co wymaga testów na telefonie, backlog, praktyczne zasady pracy).
- **Znane, niewprowadzone (do decyzji po testach):** leki doraźne (brak typu „w razie potrzeby”), kontrast obramowań kontrolek w aplikacji (1,2–1,5:1), nazwy pól tekstowych dla TalkBack (etykieta jest osobnym tekstem), kolory stanów na wykresach badań i EKG tylko odcieniem, jeden krok potwierdzenia „Usuń wszystkie dane”, OCR badań (cyfra w nazwie badania, kilka zakresów w wierszu, jednostki spoza listy, nazwy typu „PSA wolny”), import wyników z pliku bez kontroli zgodności jednostek, wykrywanie przedwczesnych uderzeń i szum szerokopasmowy w EKG, tętno EKG z mediany RR w rytmie nieregularnym, CSP z `unsafe-inline` w module Cykl, przeniesienie dziennika cyklu przy ustawionym „Wspólny z osobą”.

## 0.14.2-preview

Cykl: „wysokie ryzyko” znów jest widoczne i okno płodne liczy się według wytycznych.

- **Poprawka:** w wersjach 0.13–0.14.1 przy niskiej pewności prognozy (nieregularne cykle) poziom najwyższy był sztucznie obniżany do „możliwego”, więc od dziś w kalendarzu nie było dni „wysokiego ryzyka”. Teraz **szczyt okna (co najmniej 50% prawdopodobieństwa, że dzień jest w oknie) jest zawsze pokazany jako „wysokie ryzyko”**, także przy nieregularnych cyklach (kilka dni wokół najbardziej prawdopodobnej owulacji). Obniżenie zostało tylko dla historii krótszej niż 3 cykle bez testu LH (tylko populacyjny prior).
- **Metoda kalendarzowa w kalendarzu (wytyczne):** od 6 zapisanych cykli dni z zakresu najkrótszy cykl − 18 do najdłuższy − 11 (liczone od ostatniego startu okresu) są oznaczone co najmniej jako „okno płodne (możliwe)”. Przy nieregularnych cyklach to większość cyklu, co jest zgodne z wytycznymi: kalendarz nie wskazuje wtedy bezpiecznych dni. Widok dnia mówi „okno płodne wg metody kalendarzowej”, a ekran Dziś pokazuje to okno w datach.
- **Nazwy poziomów:** „wysokie ryzyko (szczyt okna)”, „okno płodne (możliwe)”, „okno mało prawdopodobne (<20%)” w legendach, opisach, etykietach dla czytnika ekranu i na ekranie Dziś.
- **Źródła, na których opierają się obliczenia:** okno 6 dni kończących się w dniu owulacji i prawdopodobieństwa dzienne (Wilcox, Weinberg, Baird, NEJM 1995; Wilcox, Dunson, Baird, BMJ 2000: okno bywa nieprzewidywalne, tylko ok. 30% kobiet ma je w typowych dniach 10–17; Dunson, Colombo, Baird, Hum Reprod 2002), metoda kalendarzowa i metoda dni standardowych (Mayo Clinic, Family Planning Handbook: 6 ostatnich cykli; Arévalo i wsp. 2002: cykle 26–32 dni, dni 8–19), okołomenopauza (CDC US MEC 2024: metody oparte na kalendarzu „z ostrożnością”; w późnej okołomenopauzie część cykli nadal jest owulacyjna), progi FIGO 2018 i STRAW+10 (Harlow i wsp. 2012). Źródła wtórne i streszczenia, nie pełne teksty wytycznych.

## 0.14.1-preview

CI sprząta wydania: po każdej kompilacji zostają **2 ostatnie** wydania `-b<numer>` (było 5), a starsze są usuwane razem z tagami. Dodatkowo usuwane są **osierocone tagi** kompilacji (tag bez wydania, np. po ręcznym usunięciu wydania). Dzięki temu lista Releases pozostaje krótka bez ręcznego sprzątania. Bez zmian w aplikacji.

## 0.14.0-preview

Moduły aplikacji do ukrywania per osoba, czytelniejsze okno płodne w Cyklu i dopracowany motyw modułu.

- **Moduły aplikacji (Ustawienia → Moduły aplikacji):** każda osoba wybiera, które zakładki są na dolnym pasku: **Ciśnienie**, **Badania** (wyniki i EKG) i **Cykl**; Leki i Raport są zawsze. Ukrycie niczego nie kasuje (dane zostają w aplikacji i w kopii zapasowej), ukryty moduł znika też z raportów (dla lekarza i dla AI, także podsumowanie Cyklu), z pigułek i kart raportu, z progów ciśnienia w Ustawieniach, a przyciski eksportu CSV ukrytego modułu zostają tylko, gdy są w nim dane; widżet ciśnienia pokazuje „Moduł ukryty w Ustawieniach”, a skrót do pomiaru przy ukrytym module wyjaśnia komunikatem, dlaczego nic się nie otwiera; „Przygotuj na wizytę” opisuje tylko widoczne moduły. Nowe pola kopii `bpOn` i `labsOn` (zapisywane tylko, gdy moduł ukryty; stare kopie mają wszystko widoczne). Przykład: osoba, która nie mierzy ciśnienia, ukrywa zakładkę Ciśnienie.
- **Okno płodne w kalendarzu Cyklu:** poprzednia wersja (0.13) po obniżeniu progu zaznaczała „podwyższoną szansę” prawie w całym miesiącu (suma ogonów rozkładów z kilku cykli). Teraz kolor oznacza **prawdopodobieństwo, że dany dzień należy do okna płodnego** (6 dni kończących się w dniu owulacji wg Wilcox i wsp. 1995; model liczy też dzień po owulacji z małą wagą, razem 7 dni): **„bardzo prawdopodobne” ≥50%**, **„możliwe” 20–50%**, poniżej 20% „okno mało prawdopodobne” (poczęcie nigdy nie jest wykluczone). Przy regularnych cyklach 28 d okno ma 7 dni (dni 10–16). Przy niskiej pewności prognozy (nieregularne cykle, mało danych) najwyższy poziom to „możliwe” (widok dnia pisze wtedy „prognoza niepewna” zamiast procentu), a „możliwe” to kilkanaście dni jednego cyklu. Legenda i opisy mówią, co oznaczają kolory (kalendarz, pasek 21 dni, widok dnia z procentem). Wysokość słupka w pasku to nadal względna szansa poczęcia przy stosunku w tym dniu.
- **Metoda kalendarzowa jako kontrola (od 6 cykli):** na ekranie Dziś jest okno wg standardowej reguły (najkrótszy cykl − 18 do najdłuższy − 11, np. Mayo Clinic, Family Planning Handbook), a gdy ostatnie 6 cykli ma 26–32 dni, także dni 8–19 metody dni standardowych. To tylko porównanie z modelem, nie dokładniejsza prognoza.
- Obliczenia ryzyka stosunków („W dniach okna płodnego (≥20%)”, „w tym bez zabezpieczenia”) liczą się z tych samych poziomów, co kalendarz; „0 bez zabezpieczenia” nie znaczy braku ryzyka w dniach poniżej 20%. Notka o antykoncepcji po 45. roku życia dotyczy metod niehormonalnych (przy hormonalnych decyduje lekarz).
- **Motyw modułu Cykl (jasny i ciemny):** poziomy okna płodnego różnią się jasnością wypełnienia i obramowaniem, nie tylko odcieniem: „bardzo prawdopodobne” = pełne wypełnienie akcentem, „możliwe” = subtelne tło z cienką obwódką, poza oknem = bez tła (dni bez danych nie wyglądają na zaznaczone); okres ma wyraźne różowe wypełnienie z obwódką, prognoza okresu przerywaną obwódkę 2 px, „dziś” zawsze obwódkę akcentu. Kropki zdarzeń mają różne kształty (stosunek: koło, solo: romb, plamienie: kwadrat, LH+: pierścień), więc nie polegają tylko na kolorze. Legenda ma kwadraciki jak komórki kalendarza, pierścień i słupki „możliwe” mają kontrast ≥3:1, odcinki osi cykli i pola formularzy w ciemnym motywie są czytelniejsze, a zaznaczone przyciski mają wypełnienie akcentem. Zmierzone kontrasty WCAG (ok. 80 par, obu motywów): wszystkie ≥ progu (tekst ≥4,5:1, elementy graficzne ≥3:1). Tylko `host.css`.

## 0.13.0-preview

Cykl: przeróbka szczegółów dnia, przegląd medyczny algorytmów, pasma wieku 46–50 i powyżej 50 lat, poprawki z przeglądu UX.

- **Szczegóły dnia z kalendarza** (i okna importu oraz usuwania) są zwykłą stroną w przepływie dokumentu z paskiem „‹ Wróć / Zapisz”, a nie arkuszem przypiętym do dołu okna: na telefonie z Androidem 16 arkusz wysuwał się pod pasek aplikacji i widać było tylko wąski pasek. Po zamknięciu wraca przewinięcie i fokus; menu u góry jest w tym czasie schowane, a komunikat „Cofnij” nie wisi nad formularzem. Skala czcionki systemu zmieniona w trakcie pracy działa bez przeładowania modułu.
- **Wiek:** nowe pasma **46–50** i **powyżej 50 lat**. Po 45. roku życia regularność cykli nie jest oceniana (zmienność jest wtedy typowa), rozkłady długości cyklu i fazy lutealnej są szersze, pewność prognozy ograniczona, a ekran Dziś mówi o mniejszej pewności i o antykoncepcji do 12 miesięcy bez miesiączki (po 50.) lub 24 miesięcy (przed 50.). Domyślne pasmo to 26–41 (było 42–45). Wskazówka STRAW+10 zależy od wieku (u młodszych neutralny opis przyczyn), nowa wskazówka menopauzy (brak miesiączki ponad 12 miesięcy) i flaga „krwawienie po ponad 12 miesiącach bez miesiączki”.
- **Tryb prognoz** (Dane): zwykły cykl, antykoncepcja hormonalna (bez prognoz płodności i STRAW), ciąża/połóg/karmienie (bez prognoz i flag braku miesiączki).
- **Przegląd medyczny algorytmów:** (1) raport tekstowy nie zawiera już liczby stosunków bez zaznaczenia „Dołącz informacje o stosunkach”, a typy w raporcie są po polsku („stosunek”, „zabezpieczenie”); (2) zabłąkany test LH (w trakcie miesiączki, w ostatnich 9 dniach cyklu, wcześniejsza seria) nie zeruje prawdziwego okna płodnego; LH przesuwa też prognozę następnego okresu; (3) próg „podwyższona” obniżony do 0,02, „wysoka” nie pojawia się w przyszłości przy niskiej pewności, etykieta „Mniejsza szansa (nigdy zerowa)” i zastrzeżenie o braku antykoncepcji na ekranach Dziś i Kalendarz; (4) dodatni test ciążowy liczy się przez 100 dni, a komunikat „Skontaktuj się z lekarzem” zamiast „SOR”; (5) „Okres się spóźnia” od końca własnego zakresu, podpowiedź o teście tylko przy stosunku; (6) bez sztucznej prognozy, gdy historia nie ma tak długich cykli; okres może zacząć się dziś; (7) FIGO mniej nadgorliwe (patrz README), regularność od 6 cykli i z ostatnich 12 miesięcy; (8) trend z testem Manna–Kendalla, od 6 cykli; (9) „pewność wysoka” od 6 cykli, szerszy prior (±7 dni wokół 29); (10) szacowana owulacja (gwiazdka) tylko przy teście LH lub regularnych cyklach, „Po szacowanej owulacji” zamiast „Faza lutealna”; (11) starty bliżej niż 15 dni są scalane (podwójny wpis), jak w raporcie z aplikacji; (12) „brak anemii” nie jest anemią. Opisy: README, sekcja Moduł „Cykl”.
- **Poprawki z przeglądu UX/kodu modułu:** menu u góry mieści „Kalendarz” (bez ikon do 460 px); duża czcionka (do 150%) nie rozpycha kart; cele dotyku 48 px; kontrast pól i kafli „podwyższona”; zaznaczone przyciski w zielonym akcencie aplikacji; fokus wraca na ten sam przycisk po każdym przerysowaniu; niezapisane pola w Dane nie giną po zmianie ustawień; stary wybór pliku nie zostaje w pamięci; komunikat „Zapisano” w „Leki i choroby”; polski komunikat o błędnym JSON; grupy przycisków mają nazwy i stan dla czytnika ekranu; etykiety pól; puste „Wykresy” mówią „Za mało danych”; okna importu i usuwania opisują przywracanie w aplikacji; ujemna szerokość okna płodnego na osi cykli (krótkie cykle) naprawiona; etykiety paska 21 dni się nie nakładają.
- Raport z aplikacji (Kotlin, `CyklReport`): przypis o wieku i o pominiętych wpisach. Testy modułu 113, `core` bez zmian w liczbie.

## 0.12.1-preview

Kopia zapasowa całości albo wybranych osób oraz dopisywanie osób z pliku (np. żeby przenieść dane jednej osoby na jej własny telefon).

- **Zakres kopii:** Ustawienia → Kopie zapasowe i dane → „Co ma zawierać kopia”: „Wszystkie osoby” albo wybrane osoby (przyciski przełączane). Dotyczy zaszyfrowanej kopii, „Zapisz JSON” i „Kopiuj JSON”; nazwa pliku z wybranymi osobami ma dopisek `-wybrane`. Data „ostatniej kopii” jest oznaczana tylko dla osób, które weszły do kopii. **Automatyczna kopia do folderu zawsze obejmuje wszystkie osoby.** Gdy wybrana osoba korzysta ze wspólnego dziennika cyklu, którego właściciel nie wchodzi do kopii, dziennik jest dołączany do niej (kopia jest kompletna); gdy właściciel też wchodzi, powiązanie zostaje.
- **Wczytywanie kopii:** okno ma teraz trzy wybory: **„Dodaj osoby z pliku”** (zostawia dane z telefonu i dopisuje osoby z kopii; powtórzone imię dostaje dopisek „(z pliku)”, wspólny dziennik wskazuje nowe osoby, limit 8 osób), **„Zastąp wszystkie dane”** albo anulowanie. Na świeżej aplikacji bez danych jest tylko „Wczytaj kopię”.
- **Poprawki po przeglądzie UX:** okno wczytywania kopii wylicza każdą osobę z pliku (imię, leki, pomiary, wyniki, poprawna odmiana), nazywa osoby, które zniknęłyby przy „Zastąp”, i ma przewijaną treść (przyciski nie wypadają poza ekran przy dużej czcionce). **„Cofnij” po wczytaniu kopii:** zastąpienie danych można od razu wycofać (po cofnięciu aktywna jest pierwsza osoba). „Dodaj osoby z pliku” jest wyłączone, gdy w telefonie nie ma miejsca (limit 8), okno ostrzega o powtórzonych imionach (dopisek „(z pliku)”) i o tym, że przypomnienia dodanej osoby zadziałają na tym telefonie; po dodaniu widać, czyje dane są teraz otwarte. Strona kopii: nagłówki „Zrób kopię” i „Wczytaj kopię”, ostrzeżenie, że JSON nie jest szyfrowany, wzmianka o wspólnym dzienniku cyklu dołączanym do kopii, „Ostatnia kopia” osobno dla każdej osoby, okna szyfrowania mówią, kogo obejmie kopia, i radzą przekazać hasło osobno. Wybór zakresu: zaznaczenie wszystkich osób = kopia całości (bez dopisku „-wybrane”), usunięta osoba nie zostaje w zakresie, chipy mają 48 dp pola dotyku, nagłówek grupy i rolę przycisku radiowego dla „Wszystkie osoby”, podpowiedź jest ogłaszana czytnikowi ekranu. Okno hasła nazywa się „Odszyfruj kopię”.
- **Poprawki po code review:** wybór osób do kopii i nadawanie imion dopisywanym osobom leżą teraz w `core` (`Backup.selectForExport`, `Backup.uniqueName`) z testami (`BackupSelectionTest`). Dwie wybrane osoby ze wspólnym dziennikiem, którego właściciela nie ma w kopii, dostają go w pliku raz (druga wskazuje na pierwszą), a nie dwa razy. Zakres kopii bez żadnej znanej osoby jest błędem, a nie cichym rozszerzeniem na wszystkich. Kolejne wczytanie tego samego pliku daje „Ala (z pliku 3)” zamiast duplikatu. Dane dopisanych osób zapisują się, zanim trafią na listę osób. Okno wczytywania nie sugeruje już, że „Dodaj” zastępuje dziennik cyklu; „Wczytaj kopię” bez wyboru jest tylko na świeżej aplikacji (bez danych, kontroli, reguł i imienia); okno szyfrowania ostrzega o dołączonym dzienniku innej osoby.
- **Poprawki po testach:** usunięcie osoby, której dziennik cyklu współdzieliła inna osoba, zeruje wskaźnik tej drugiej (wcześniej nowa osoba o tym samym identyfikatorze mogła przejąć cudzy dziennik); dopisanie osób z pliku od razu przeplanowuje przypomnienia i odświeża widżet. Testy: `core` 188 (w tym `BackupSelectionTest`), moduł Cykl 78; symulacja magazynu (8083 układy eksportu, 1000 losowych sekwencji) bez błędów po poprawkach.
- Magazyn: `Store.exportStates(only)`, `backupText(only)`, `markBackup(day, only)`, `addProfilesFrom`. Symulacja magazynu ma nowy scenariusz (S8): jedna osoba, dwie osoby, dopisanie do telefonu z osobą, powtórzone imię, limit osób, restart.

## 0.12.0-preview

Przebudowa pod **kilka osób** w jednej aplikacji (np. osoba prowadząca dane i druga osoba, której dane uzupełnia) oraz nowy układ nawigacji.

- **Osoby:** każda osoba ma osobne leki, odhaczenia, ciśnienie, badania, EKG, analizy, ustawienia raportów i dziennik cyklu. Wybór osoby jest w nagłówku (pod nazwą aplikacji: kółko z inicjałem i imię, lista osób, „Dodaj osobę”, „Zarządzaj osobami”). Ustawienia → **Osoby**: lista z podsumowaniem, przełączanie, dodawanie, usuwanie (z potwierdzeniem) i **przeniesienie dziennika cyklu** do innej osoby (razem z chorobami i lekami wpisanymi w module; z „Cofnij”). Wygląd (motyw) jest wspólny, imię zmienia się w Ustawieniach → Ogólne dla wybranej osoby.
- **Dane i migracja:** dotychczasowe dane stają się pierwszą osobą w tym samym pliku (`state.json`), nic nie jest przenoszone ani kasowane; przy pierwszym uruchomieniu powstaje jeszcze zapasowa kopia `state.przed-osobami.json` w pamięci aplikacji. Kolejne osoby mają własne pliki, a lista i aktywna osoba są w `profiles.json`. Uszkodzony plik jednej osoby nie wpływa na pozostałe.
- **Kopie zapasowe:** zwykła, zaszyfrowana, „Kopiuj JSON” i automatyczna do folderu obejmują **wszystkie osoby**. Format wersji 3 jest zachowany: pierwsza osoba jest w `data` jak dotąd (starsza wersja aplikacji wczyta ją), pozostałe w `profiles`; plik jednej osoby jest identyczny z dawnym. Wczytanie kopii zastępuje wszystkie osoby i pyta o potwierdzenie (z liczbą osób).
- **Przypomnienia:** o dawkach, zapasie i kopii dla wszystkich osób, które mają je włączone. Przy więcej niż jednej osobie w tytule powiadomienia jest jej imię, a na zablokowanym ekranie nadal jest wersja neutralna. Przyciski „Wzięte”, „Odłóż” i „Cofnij” działają na dane właściwej osoby.
- **Układ:** na dolnym pasku zostają Leki, Ciśnienie, Badania, (Cykl, gdy włączony) i Raport; **Ustawienia przeniesiono do ikony koła zębatego w nagłówku** (koniec ze ściśniętymi, uciętymi etykietami). Menu modułu Cykl jest teraz **u góry** w jednym rzędzie, a nie jako drugi pasek nad paskiem aplikacji.
- **Cykl w raportach:** opcjonalne **„Podsumowanie cyklu”** w raporcie dla lekarza i dla AI (widoczne, gdy moduł ma dane; domyślnie wyłączone): ostatni początek okresu, długości ostatnich cykli (mediana, zakres, rozrzut), typowy czas krwawienia, przerwy powyżej 90 dni oraz choroby i leki wpisane w module. Opisowe, bez rozpoznania; wpisy intymne nigdy nie trafiają do raportów.
- Moduł Cykl: strona przypięta do osoby, która była wybrana, gdy ją otwarto (zapisy trafiają do właściwej osoby nawet po przełączeniu); popraw. układu klawiatury (patrz 0.11.1).
- **Wpisy solo poza raportami:** tekst raportu w module (zakładka Dane → „Kopiuj raport”, „Pobierz .txt”) nie zawiera już wpisów solo (masturbacji), także po zaznaczeniu dat (zostają stosunki); pole „Dołącz daty stosunków”. Wpisy solo zostają tylko w dzienniku i w kopii zapasowej. 1 nowy test modułu (75).
- **Pomyłkowy „Start okresu” da się cofnąć:** po dotknięciu kafelka „Start okresu” (Dziś → Zapisz dziś) kafelek zostawał zastąpiony „Koniec okresu” i nie było jak wycofać zapisu. Teraz oba kafelki są widoczne, a ponowne dotknięcie „Start okresu” usuwa wpis; okno „Cofnij” po zapisie trwa 9 s zamiast 5. Zawsze można też otworzyć dzień w Kalendarzu i wyłączyć „Start okresu”. 1 nowy test modułu (76).
- **Poprawki po przeglądzie (osoby):** po zmianie osoby ekrany startują od nowa (formularz i wersje robocze pomiaru nie przenoszą się na drugą osobę); usunięcie osoby od razu zdejmuje jej alarmy, a odłożone powiadomienia usuniętej osoby nie dzwonią; „Usuń wszystkie dane” usuwa wszystkie osoby i pliki pomocnicze (zapas sprzed osób, kopie uszkodzonych plików); lista osób odtwarza się z plików, gdy `profiles.json` jest uszkodzony, a nowa osoba nigdy nie nadpisze istniejącego pliku; ostrzeżenie o błędzie zapisu znika dopiero po udanym zapisie całej partii; zapis listy osób nie blokuje interfejsu; wczytanie kopii zapisuje się od razu i ujednolica motyw; okno wczytania kopii ostrzega, gdy w pliku jest mniej osób niż na urządzeniu.
- **Czytelność kolorów w ciemnym motywie (moduł Cykl):** komórki kalendarza mają te same barwy co legenda (wysoka szansa: pełny kolor, podwyższona: wyraźna zieleń), dni okresu są pogrubione, kropki zdarzeń większe, oś cykli ma wyraźniejszy tor i pełny kolor okresu, etykiety wartości na wykresach mają obrys (nie ginie liczba na linii trendu), pasmo normy jest mocniejsze. Dodane zrzuty ekranów ciemnego motywu dla Ciśnienia, Badań (przegląd, mapa, EKG) do kontroli wykresów aplikacji.
- **Przegląd UX/UI (poprawki):** w pełnoekranowych edytorach przy kilku osobach widać „Osoba: imię”; awatary mają osobne kolory dla każdej osoby (kontrast liter ≥ 5:1); przycisk „Cofnij” w komunikatach ma kontrast ≥ 5,5:1 (był 1,9–2,6:1); przełącznik osoby i ikony w nagłówku mają 48 dp, długie imię jest skracane, ikona Ustawień pokazuje, że są otwarte; przełączniki (Ukryty/Widoczny, motyw, zakresy) i kapsułki mówią czytnikowi ekranu, które jest wybrane; nie można dodać osoby o takim samym imieniu; teksty bez „jej”/„U Jan” (neutralnie: „tej osoby”); strona Moduł Cykl mówi, której osoby dotyczy, nazywa dane „dziennikiem cyklu”, ma „Przywróć poprzednią wersję dziennika” i podpowiedź o włączeniu modułu po wczytaniu pliku.
- **Moduł Cykl (poprawki):** menu u góry nie rozciąga się już na cały ekran przy chowaniu klawiatury; przy ostatnim początku okresu sprzed ponad 90 dni ekran Dziś pokazuje „Brak świeżych wpisów” zamiast „dzień cyklu 700+” i zalecenia testu ciążowego; komunikat po kafelku mówi „Dodano: …” albo „Usunięto: …”; opisy dla czytnika ekranu (dni kalendarza z okresem, prognozą i zapisami, kafelki szansy po polsku, fokus na nagłówek arkusza); cele dotyku 48 px, większe drobne napisy, kontrast kapsułek i kropek; teksty bez odniesień do innej aplikacji i do przeglądarki; skala czcionki systemu jawnie w WebView; komunikat o błędzie skryptu bez żargonu. 2 nowe testy modułu (77).
- **Wspólny dziennik cyklu między osobami:** Ustawienia → Moduł Cykl → „Czyj dziennik”: „Własny dziennik tej osoby” albo „Wspólny z osobą: …”. Przy wspólnym dzienniku obie osoby widzą i zmieniają te same wpisy (moduł, import i eksport pliku, przywracanie poprzedniej wersji, „Podsumowanie cyklu” w raportach); dane są zapisane u osoby-właściciela. Bez łańcuchów (osoba korzystająca z cudzego dziennika nie może być wskazana jako źródło), po usunięciu właściciela osoba wraca do własnego dziennika. W kopii zapasowej powiązanie jest zapisane jako numer osoby w pliku i wraca poprawnie po wczytaniu kopii (także zaszyfrowanej i automatycznej). Pole `settings.cyklFrom` w formacie kopii (opcjonalne). Symulacja magazynu i testy `core` pokrywają odczyt, zapis do właściciela, łańcuchy, kopię i usunięcie właściciela.
- **Wykresy cyklu w raporcie dla lekarza:** sekcja „Dziennik cyklu” (opcja „Podsumowanie cyklu” w Raporcie) ma teraz tabelę ostatnich 12 cykli (początek okresu, następny początek, długość, czas krwawienia, zmiana względem poprzedniego z oznaczeniem poza zakresem) i trzy wykresy do druku: **długość cyklu** na tle zakresu 24–38 dni z medianą (słupki poza zakresem na czerwono), **czas krwawienia** z linią 8 dni oraz **zmiana względem poprzedniego cyklu** z liniami ±7 dni; podsumowanie (liczba cykli, mediana, rozrzut w 12 miesiącach) i przypis z zakresami odniesienia (FIGO, System 1; STRAW+10) jako oznaczenia orientacyjne bez rozpoznania. Liczone tylko z dat początku i końca okresu, nigdy z wpisów intymnych. Skrót: Ustawienia → Moduł Cykl → „Raport dla lekarza z wykresami cyklu”. Nowy plik `CyklReport.kt`, test.
- **Poprawki z testów losowych:** wczytanie pliku z liczbą spoza zakresu (`1e999`) albo bardzo głębokim zagnieżdżeniem nie wywala aplikacji (plik jest odrzucany); lata przed 1000 są odrzucane tak samo jak w module; start okresu w przyszłości nie psuje osi cykli; pigułka „w normie” w ciemnym motywie ma kontrast AA. Testy: moduł 78, `core` +3.
- `core`: `Backup.exportAll` / `parseAll` (do 8 osób), `Cykl.brief` i `Cykl.briefLines`, pola `rp.cykl` i `ai.cykl`; 5 nowych testów.

## 0.11.1-preview

Naprawa importu do modułu „Cykl”. Na telefonie (Android 16) po wklejeniu pliku i dotknięciu „Wczytaj” arkusz importu otwierał się, ale jego dolna część (przyciski Połącz i Zastąp) była poza widocznym obszarem, więc wyglądało, że nic się nie dzieje. W przeglądarce ten sam plik działa. Prawdopodobna przyczyna: układ okna modułu w WebView podczas chowania klawiatury (niepotwierdzone na urządzeniu).

- **Wczytywanie pliku po stronie aplikacji:** Ustawienia → Moduł Cykl → **Wczytaj plik z dziennikiem (JSON)** (systemowy wybór pliku, bez okna modułu) oraz **Zapisz całą bazę do pliku (JSON)**. Przy wczytaniu okno z wyborem **Połącz (dodaj brakujące)** albo **Zastąp wszystko** (poprzednia baza zostaje jako zapas) i „Cofnij”. Logika wczytania (obiekt z `entries` albo sama tablica, BOM, daty dd.mm.rrrr, pomijanie złych wpisów) i łączenia (dodaje tylko brakujące, ustawienia obecnej bazy mają pierwszeństwo) jest w `core` (`Cykl.readIncoming`, `Cykl.merge`, `Cykl.exportText`) z testami; wynik pokrywa się z tym, co robi moduł.
- **Błędy skryptu modułu widać w aplikacji** (komunikat „Moduł Cykl: błąd skryptu …”), żeby awaria nie była niewidoczna.
- **Klawiatura i okno modułu:** dotknięcie przycisku zabiera fokus polu tekstowemu (klawiatura chowa się przed otwarciem arkusza), po każdej zmianie rozmiaru okna układ arkusza i dolnego paska jest wymuszany ponownie, a animacja arkusza jest wyłączona. Przycisk Wstecz nadal zamyka arkusz.
- **Poprawki z przeglądu kodu:** wczytywanie dat dd.mm.rrrr nie zależy od ustawień języka telefonu; `id: null`, `limits` i liczby (2 i 2.0) traktowane jak w module; łączenie nie zwija powtórzeń wewnątrz pliku (jak w module); drugie dotknięcie „Zastąp wszystko” przed zamknięciem okna nie nadpisuje zapasu; sprawdzenie rozmiaru po połączeniu; wczytanie dużego pliku poza wątkiem interfejsu; komunikat o błędzie skryptu bez treści (tylko miejsce) i najwyżej raz na 5 s.
- 5 nowych testów w `core`.

## 0.11.0-preview

Nowy, opcjonalny **moduł „Cykl”** (dziennik cyklu z prognozą okna płodnego, trendem długości cykli i raportem dla lekarza). Gałąź `cykl-modul`.

- **Moduł:** gotowa strona HTML bez zależności (źródła, 78 testów i opis w katalogu `cykl/`) działa w aplikacji w WebView bez dostępu do sieci (blokada ładowania z sieci, polityka treści `default-src 'none'`, brak odnośników i okien). Źródła w `cykl/` zostały lekko zmienione względem dostarczonej wersji: w trybie „w aplikacji” nie ma własnego wyboru motywu ani komunikatów o przeglądarce, a tekst bez formy rodzajowej („jeśli zostały wpisane”).
- **Widoczność:** Ustawienia → **Moduł Cykl** → Ukryty | Widoczny. Domyślnie ukryty. Widoczny: zakładka „Cykl” na dolnym pasku (przed Raportem). Ukrycie niczego nie kasuje; osobny przycisk „Usuń dane modułu Cykl” (z potwierdzeniem).
- **Dane w pamięci aplikacji:** zamiast `localStorage` moduł zapisuje przez most (`LekiHost`) do danych aplikacji (`AppState.cykl`: baza i jej poprzednia wersja). Wchodzą do **kopii zapasowej** (sekcja `cykl`, także zaszyfrowanej hasłem i automatycznej do folderu), a przypomnienie o kopii liczy też dane cyklu. Kopie bez danych cyklu wyglądają jak dotąd, a stare kopie wczytują się bez zmian. „Usuń wszystkie dane” kasuje także dziennik cyklu.
- **Pliki:** import pliku JSON (moduł → Dane → Import, wybór pliku systemowym oknem albo wklejenie), eksport całej bazy (Dane → Pobierz kopię JSON, systemowe okno zapisu) i raport .txt; kopiowanie do schowka bez podglądu w systemie (Android 13+). Plik z dziennikiem cyklu wskazany w „Wczytaj kopię” w Ustawieniach daje podpowiedź, gdzie go wczytać.
- **Wygląd:** barwy, krój, przyciski i dolny pasek modułu dopasowane do aplikacji, jasny i ciemny motyw zgodnie z ustawieniem aplikacji.
- **Prywatność:** testy dostarczone z gotowym modułem miały dane przypominające prawdziwy dziennik (ciąg długości cykli i daty). Zastąpiono je wymyślonymi: losowy ciąg długości cykli i daty w 2030–2031. Raporty, eksport CSV i tekst dla AI nie zawierają danych z modułu. Dane przykładowe do testów aplikacji są zmyślone (`core/src/test/resources/fixtures/cykl-przyklad.json`). Wcześniejszy commit z tamtymi danymi był przez chwilę publicznie dostępny po adresie SHA (patrz uwaga w README).
- **Poprawki po przeglądzie drugiego testera:** moduł nie zawiesza się już na wpisie z datą spoza kalendarza (miesiąc 13, 30 lutego): takie wpisy są pomijane przy wczytywaniu; Ustawienia → Moduł Cykl nie wywalają aplikacji na takiej dacie (podsumowanie pomija ją); komunikat „Nie udało się zapisać” nie jest już zastępowany komunikatem o sukcesie; okno „Wczytać tę kopię?” mówi o dzienniku cyklu (wczytanie kopii bez cyklu usuwa dziennik, więc jest ostrzeżenie); po zmianie motywu przycisk Wstecz nie zostaje zablokowany; etykiety „Solo — partner/ka” zamiast formy rodzajowej, polska liczba mnoga wpisów („1 wpis”, „2 wpisy”, „5 wpisów”); błąd zapisu pliku z modułu jest widoczny.
- **CI:** przed budowaniem APK uruchamiane są testy modułu (Node 22) i sprawdzane, że plik w aplikacji jest zbudowany z aktualnych źródeł.
- `core`: `Cykl.kt` (walidacja bazy, podsumowanie, nazwy plików, składanie strony), 10 nowych testów (w tym daty spoza kalendarza w podsumowaniu).

## 0.10.3-preview

Poprawki P1 z przeglądu kodu (Nexus).

- **CI, wydania:** Releases są publikowane tylko z gałęzi domyślnej albo z tagu `v*`. Gałęzie robocze (`feat/`, `fix/`) budują tylko artefakt. Sprzątanie usuwa wyłącznie automatyczne wydania testowe (prerelease z tagiem `v<wersja>-b<numer>`) poza 5 najnowszymi. Ręcznych wydań nie rusza.
- **CI, ręczne wydanie z gałęzi roboczej:** w Actions → Zbuduj APK → Run workflow można wybrać gałąź i zaznaczyć „Opublikuj wydanie testowe”. Powstaje wtedy zwykłe wydanie testowe (prerelease `v<wersja>-b<numer>`), np. do testów na telefonie z gałęzi `feat/` lub `fix/`. Bez tego zaznaczenia (i przy zwykłym pushu) gałąź robocza buduje tylko artefakt.
- **CI:** komunikat błędu weryfikacji podpisu wskazuje klucz z `LEKI_KEYSTORE_PATH`.
- **Podpis release:** klucz i hasła pochodzą ze zmiennych `LEKI_KEYSTORE_PATH`, `LEKI_KEYSTORE_PASSWORD`, `LEKI_KEY_ALIAS`, `LEKI_KEY_PASSWORD` (albo `-P...`). W CI pochodzą z sekretów. Bez nich release jest podpisywany kluczem debug, tak jak dotąd. Z konfiguracji release zniknęły zaszyte hasła.
- **Import kopii:** plik jest czytany strumieniowo z limitem 20 MB. Za duży plik daje czytelny komunikat zamiast awarii z braku pamięci. Test w `core`.

## 0.10.2-preview

Naprawa „Wyślij testowe powiadomienie” (zgłoszone na telefonie z Androidem 16).

- **Przyczyna:** Android 13+ pyta o zgodę na powiadomienia dopiero na żądanie, a przycisk testu jej nie wywoływał: gdy zgoda nie była jeszcze udzielona, pokazywał tylko komunikat „Brak zgody”, bez żadnego powiadomienia.
- **Teraz:** przycisk najpierw prosi o zgodę, a gdy powiadomienia (lub sam kanał przypomnień) są wyłączone w systemie, otwiera właściwe ustawienia telefonu. Dotyczy to też przycisków „Zezwól na powiadomienia” po odmowie.
- **Test w dwóch krokach:** powiadomienie pokazuje się od razu (sprawdza zgodę i kanał), a drugie przychodzi po kilku sekundach z alarmu (sprawdza, czy system dowozi alarmy w tle). Gdy przyjdzie tylko pierwsze, telefon wstrzymuje aplikację w tle (częste w Realme, Oppo, Xiaomi): w Ustawieniach pojawiła się wskazówka i skrót „Ustawienia aplikacji w telefonie” (zgoda na pracę w tle i autostart).

## 0.10.1-preview

Poprawki po niezależnym przeglądzie kodu wersji 0.10.0 (drugi agent) oraz po błędach kompilacji.

- **Udostępnianie do aplikacji:** tekst z `Spanned` (aplikacje AI i przeglądarki) był ignorowany, więc edytor się nie otwierał; teraz czytamy go jako `CharSequence`. Pliki przyjmujemy tylko jako `content://` (usunięty schemat `file://`, przez który inna aplikacja mogłaby podsunąć wewnętrzny plik danych). Wewnętrzny, zwarty zapis danych (`"days"`, `"meds"`…) jest odrzucany tak samo jak kopia z obwolutą.
- **Powiadomienie o dawkach:** odłożenie ma osobny identyfikator dla każdej pory i dnia (odłożenie „Śniadania” i „Obiadu” już się nie nadpisuje); odłożone przypomnienie nie dzwoni, gdy w międzyczasie wyłączono przypomnienia. **„Wzięte” uruchamia stoper po dawce** jak ręczne odhaczenie i pokazuje ciche potwierdzenie **„Odhaczono dawki” z przyciskiem „Cofnij”** (30 s), więc przypadkowy dotyk nie psuje po cichu statystyk zgodności.
- **Automatyczna kopia:** okno hasła nie zamyka się dotknięciem obok (rezygnacja z szyfrowania tylko przyciskiem „Bez hasła”), a wyłączenie szyfrowania wymaga potwierdzenia; po nieudanej próbie następna jest najwcześniej po godzinie (wcześniej każdy zapis danych ponawiał próbę); kopie nie piszą równolegle (automatyczna i „Zrób teraz”); zapis idzie najpierw do pliku roboczego, dopiero potem podmienia dzisiejszą kopię (nieudany zapis jej nie kasuje), z obejściem dla dostawców plików bez zmiany nazwy; poprzedni folder oddaje uprawnienie; etykieta folderu dla chmur. Reguły (kiedy kopia jest należna, nazwa pliku, które pliki usunąć) są w `core` (`AutoBackupPlan`) z testem.
- „Cofnij” po usunięciu analizy przywraca także jej wybór do raportu.
- Markdown: wzory LaTeX wewnątrz bloków kodu nie są już przerabiane.
- Podgląd ustawień kopii nie wywala testów renderowania (konfiguracja z zabezpieczeniem).
- Błędy kompilacji 0.10.0: zdublowana nazwa zmiennej na ekranie Leki, kolejność parametrów edytora analizy. Karta „najbliższe kontrole” nie powtarza kontroli, które pokazuje blok „za 1–3 dni”.
- README: usunięta nieaktualna wzmianka o potwierdzeniu przy usuwaniu EKG. 4 nowe testy.

## 0.10.0-preview

Sześć zmian ułatwiających codzienne użycie (propozycje z przeglądu interfejsu).

- **Odpowiedź AI prosto z innej aplikacji.** „Udostępnij → Asystent leków” (tekst albo plik z aplikacji AI, przeglądarki, menedżera plików) i „Otwórz w” dla pliku Markdown (.md) otwierają edytor analizy z wczytanym tekstem; zapis nadal wymaga Twojego potwierdzenia. Ta sama kontrola co przy imporcie z pliku (kodowanie, rozmiar, odrzucanie kopii zapasowych i plików binarnych).
- **Przyciski w powiadomieniu o dawkach: „Wzięte” i „Odłóż o 15 min”.** „Wzięte” odhacza jednym ruchem wszystkie jeszcze otwarte dawki z tej pory (z godziną teraz; pominięte zostają pominięte), bez otwierania aplikacji. „Odłóż” ponawia przypomnienie za 15 minut. W chwili dzwonka aplikacja sprawdza, co jeszcze zostało do wzięcia: dawki odhaczone w międzyczasie nie wywołują już powiadomienia, a lista w treści jest aktualna. (`openDoses`, `markSlot` w `core` z testem.)
- **„Cofnij” zamiast okien potwierdzenia** przy usuwaniu pojedynczych pozycji: pomiaru ciśnienia, zapisu EKG (z listy i z edytora), wyniku badania, analizy AI i kontroli. Pozycja znika od razu, a komunikat przez kilka sekund ma przycisk „Cofnij”. Okna potwierdzenia zostają przy poważniejszych rzeczach (usunięcie leku, pory dnia, wczytanie kopii, usunięcie wszystkich danych).
- **„Przygotuj na wizytę”** (Raport → Dla lekarza): jeden przycisk ustawia ostatnie 30 dni, ciśnienie, całą historię wyników, przyjmowanie i listę leków, kontrole, EKG i analizę AI (jeśli jest) i od razu otwiera podgląd do druku lub zapisu PDF.
- **Odchudzone Ustawienia.** **Parametry badań** są teraz w Badaniach (link „Parametry badań: nazwy, jednostki, zakresy ›” pod listą, z dodawaniem, edycją i przypinaniem). **Najbliższe kontrole** (do 14 dni) są na ekranie Leki, z odnośnikiem do wszystkich. Ustawienia zawierają już tylko leki, pory dnia, kontrole i ustawienia aplikacji.
- **Automatyczna kopia do folderu** (Ustawienia → Kopie zapasowe i dane): wybierasz folder (systemowy wybór, bez uprawnień do pamięci; np. folder synchronizowany z chmurą przez inną aplikację), a aplikacja w tle po zmianie danych zapisuje plik z datą, codziennie albo raz w tygodniu, i zostawia 7 ostatnich. Zalecane **szyfrowanie hasłem** (to samo co w ręcznej zaszyfrowanej kopii, więc wczytasz ją tak samo); hasło jest przechowywane zaszyfrowane kluczem z Android Keystore, poza kopią i plikiem. Ekran pokazuje datę ostatniej kopii i ewentualny błąd, jest przycisk „Zrób teraz” i „Wyłącz”. Aplikacja nadal nie ma uprawnienia INTERNET. Po udanej kopii data „ostatnia kopia” w aplikacji się aktualizuje (więc przypomnienia o kopii milkną).

## 0.9.10-preview

- **Import odpowiedzi AI z pliku.** W edytorze analizy (Raport → Dla lekarza → Analiza AI) obok „Wklej ze schowka” jest **„Wczytaj z pliku”**: plik Markdown (.md) albo tekstowy (.txt), do 1 MB. Rozpoznawane jest kodowanie (UTF-8 z BOM i bez, UTF-16, awaryjnie Windows-1250), ujednolicane są znaki końca linii, a tytuł jest podpowiadany z pierwszego nagłówka `# …` albo z nazwy pliku (tylko gdy nie zmieniono go ręcznie). Plik binarny, pusty, za duży albo będący kopią zapasową aplikacji jest odrzucany z wyjaśnieniem. Gdy w polu jest już tekst, aplikacja pyta o zastąpienie (dotyczy też wklejania). Nowy `AiImport` w `core` z 5 testami.
- **Przegląd kodu i poprawki błędów:**
  - Liczby były zaokrąglane po dokładnym rozwoju binarnym, więc np. 1,005 dawało „1” zamiast „1,01”; teraz używany jest najkrótszy zapis dziesiętny.
  - Kilka wyników tego samego parametru z jednego dnia: „ostatni” w Przeglądzie zależał od losowego id, a w porównaniu dni od kolejności dodania. Teraz wszędzie jest to ostatnio dodany (sortowanie stabilne).
  - Przypomnienie o kopii zapasowej (baner na ekranie Leki) pomijało użytkowników, którzy mają tylko leki, badania, EKG albo analizy (liczyło tylko ciśnienie i odhaczenia).
  - Eksport CSV badań i raport dla AI podawały zawsze zakres parametru, nawet gdy wynik miał własny zakres z badania; tak samo tabela pojedynczych wyników w raporcie dla lekarza.
  - „Wszystko” w raporcie za cały okres zaczynało się od dnia założenia aplikacji, a nie od najstarszego badania lub EKG.
  - Markdown w odpowiedzi AI: bloki kodu (```), odnośniki `[tekst](adres)` (zostaje tekst z adresem) i tabele bez początkowej kreski `|` są teraz poprawnie obsługiwane; nagłówek wewnątrz bloku kodu nie dzieli już tekstu na sekcje.
- **Poprawki interfejsu:**
  - **Stan zakładek przeżywa przełączanie** (wybrany dzień na Lekach, zakres 7/30/90 dni w Ciśnieniu, widok i filtry w Badaniach, przewinięcie). Wcześniej każde przejście do innej zakładki wszystko resetowało.
  - **Formularz ciśnienia nie zostawia starej godziny:** data, godzina i pora pomiaru podążają za zegarem, dopóki ich nie zmienisz (wcześniej po całym dniu w otwartej aplikacji nowy pomiar dostawał poranną godzinę).
  - Ekran Leki ma skrót **„Dodaj lek ›”** pod listą dnia (wcześniej dodawanie było tylko w Ustawieniach, a przycisk tylko przy pustej liście). Pola szklanek wody mają wysokość 48 dp i opisy z poprawną odmianą („1 szklanka”, „5 szklanek”) oraz stanem wypite/niewypite dla czytnika ekranu.

## 0.9.9-preview

Przebudowa Badań pod obserwowanie wyników w czasie, także przez wiele lat. Część rzeczy pojawia się dopiero wraz z przyrostem danych (tendencje od trzech wyników, porównanie z rokiem wcześniej po roku badań, okno czasu po ponad roku).

- **Cztery widoki zamiast trzech:** **Przegląd | Mapa | Daty | EKG**.
- **Przegląd:** przy każdym parametrze **poprzedni wynik, zmiana (▲/▼, liczba i procent)** i **tendencja** słowami („rośnie od 4 badań”, „maleje”, „stabilnie”; od trzech wyników). Pogrubiona jest zmiana istotna (co najmniej 10% zakresu odniesienia, a bez zakresu 10% poprzedniej wartości). Filtry: **Poza zakresem**, **Zmienione od poprzedniego**, **Przypięte**. **Przypięte parametry** mają osobną kartę na górze (przypinasz w szczegółach parametru albo w jego edycji). Gdy wyniki obejmują ponad rok, jest wybór okresu miniwykresów: Rok, 3 lata, Wszystko.
- **Mapa wyników:** parametry w wierszach, **wszystkie dni badań w kolumnach** (przewijane w bok, nazwy parametrów zostają po lewej, otwiera się na najnowszych). Pole jest zielone w zakresie, pomarańczowe poza zakresem (▲ powyżej, ▼ poniżej), bez koloru bez zakresu, kreska: nie badano. Filtr „Tylko poza zakresem”. Dzięki temu po latach całą historię widać na jednym ekranie.
- **Porównaj dni:** gotowe skróty **„Ostatnie i poprzednie”, „Ostatnie i sprzed roku”, „Ostatnie 4”** (sprzed roku, gdy jest badanie w oknie ±75 dni) obok ręcznego wyboru do 4 dni; pod nazwą parametru jest zmiana między pierwszym a ostatnim z wybranych dni, a filtr **„Tylko zmienione”** zostawia istotne zmiany.
- **Szczegóły parametru:** wykres z oknem **Rok | 3 lata | Wszystko** (gdy wyniki obejmują ponad rok), **„Nałóż rok temu”** (szara przerywana linia z wynikami sprzed roku przesuniętymi o rok, gdy da się je nałożyć), zdanie o **tendencji** i o **wyniku sprzed roku** z różnicą, przypinanie.
- **Historia podzielona także na lata:** przełącznik okresów (Ciśnienie, EKG, Daty, historia parametru) ma czwarty widok **Lata**; w historii parametru karta okresu pokazuje liczbę wyników, zakres wartości i liczbę poza zakresem.
- **Zakres odniesienia przy wyniku:** wynik może mieć własny zakres z danego badania (pole „Zakres z tego badania” w edycji wyniku; skan zapisuje go, gdy różni się od zakresu parametru). Ocena „poza zakresem” liczy się według zakresu wyniku, a bez niego według zakresu parametru, więc stare wyniki nie są oceniane według dzisiejszych norm. Starsze kopie wczytują się bez zmian (pola opcjonalne), a nowe pola trafiają do kopii zapasowej tylko wtedy, gdy są ustawione (`pin`, `lo`, `hi` wyniku).
- `core`: `LabTrends.kt` (tendencja, zmiana, wynik sprzed roku, podsumowania lat, okna czasu, skróty porównania, filtry), `labsModel(..., filter)`, rozszerzony `labCompare` o zmianę; 8 nowych testów, w tym kopia zapasowa z nowymi polami i wczytanie starej kopii.
- Nie zrobiono (zostaje w planach): tabela trendów w raporcie dla lekarza, własne zestawy parametrów inne niż grupy.

## 0.9.8-preview

- **Wybór daty w Badania → Parametry.** Lista „Wyniki z dnia” (domyślnie „Najnowsze”: każdy parametr z ostatniej daty) pozwala wybrać dzień badań. Wtedy każdy parametr pokazuje **ostatni wynik z tego dnia lub wcześniejszy** (stan na dzień; wykres i zmiana kończą się na tym dniu), a przełącznik **„Tylko wyniki z tego dnia”** zostawia tylko parametry zbadane dokładnie wtedy. Parametry bez wyniku do tego dnia trafiają do „Parametry bez wyników”.
- **Porównanie dni.** Przycisk **„Porównaj dni”** (od dwóch dni z wynikami) pokazuje tabelę: parametry w wierszach (grupami, alfabetycznie), wybrane dni w kolumnach od najstarszego do najnowszego (do 4 dni, domyślnie dwa najnowsze). Wartości poza zakresem są pomarańczowe, kreska oznacza, że parametru tego dnia nie badano. Przy kilku wynikach jednego parametru z tego samego dnia pokazany jest ostatni dodany.
- `core`: `labsModel(sort, asOf, exact)`, `labDays`, `labCompare` z testami.

## 0.9.7-preview

- **Badania → Parametry są posortowane.** Wewnątrz każdej grupy parametry są teraz **alfabetycznie** (polskie sortowanie: Ć po C, Ż na końcu), a nie w kolejności dodania. Nad listą jest przełącznik **Grupami | A–Z | Najnowsze**: „A–Z” to jedna lista wszystkich parametrów alfabetycznie, „Najnowsze” to jedna lista od ostatnio badanych. W listach płaskich wyniki poza zakresem mają pomarańczową ocenę w wierszu (osobna karta „poza zakresem” jest tylko w widoku Grupami). Strzałki „poprzedni/następny” w szczegółach parametru idą w wybranej kolejności.
- `core`: `LabSort` i sortowanie w `labsModel`, test kolejności.

## 0.9.6-preview

- **Badania dzielą się na okresy tak jak ciśnienie i EKG.** Zakładka **Według dat** ma przełącznik **Dni | Tygodnie | Miesiące**, zwijane karty okresów z podsumowaniem (np. „8 wyników · dni badań: 2 · poza zakresem: 1”) i filtr **„Tylko poza zakresem”**. W widoku „Dni” ostatnie 90 dni jest rozwinięte dzień po dniu (badania są rzadsze niż pomiary ciśnienia), starsze w zwiniętych kartach tygodniowych.
- **Historia jednego parametru** (ekran szczegółów, „Wyniki, od najnowszego”): do 12 wyników zwykła lista jak dotąd, a dłuższa jest dzielona tym samym przełącznikiem (okno „Dni” to ostatni rok). Podsumowanie okresu pokazuje zakres wartości, np. „3 wyniki · 4,1–4,8 mmol/l · poza zakresem: 1”.
- `core`: `labGroupSummary` (podsumowanie okresu wyników) z testem. Widok „Parametry” (ostatnie wyniki w grupach) bez zmian.

## 0.9.5-preview

- **Poprawki z przeglądu układu na wąskim ekranie** (zrzuty 320 dp, czcionka 130%, patrz 0.9.3). Zrzuty pokazały, że:
  - `FitText` z 0.9.3 nie wystarczał (szerokość była poprawiana dopiero w kolejnej klatce, więc etykiety nadal były ucięte, m.in. „Wszystk”, „Skanuj wynik”, „Dodaj r”). Teraz szerokość tekstu jest mierzona od razu w układzie (`BoxWithConstraints` + miernik tekstu), czcionka zmniejsza się do 11 sp, a dopiero potem tekst się łamie.
  - w Raporcie przycisk „Własny zakres” znikał, bo data zajmowała cały wiersz; data ma teraz wagę, a przycisk zachowuje szerokość.
  - na ekranie Leki trzecia statystyka („woda”) była ściskana i łamana w środku wyrazu; trzy statystyki dzielą wiersz po równo.
  - wartości w statystykach (np. „130/83”) zmniejszają się, zamiast dotykać sąsiedniej kolumny.

## 0.9.4-preview

- Poprawka testów zrzutów ekranu (brakujący import `HistoryState`), przez co zrzuty nie powstawały od 0.9.2. Bez zmian w aplikacji względem 0.9.3.

## 0.9.3-preview

- **Etykiety mieszczą się w przyciskach i przełącznikach.** Na wąskim telefonie lub przy powiększonej czcionce systemowej słowo „Wszystko” w przełączniku zakresu łamało się w środku („Wszystk-o”). Nowy `FitText` zmniejsza czcionkę etykiety (do 11 sp), żeby mieściła się w jednym wierszu, a dopiero potem ją łamie; używają go przełączniki (`SegRow`), przyciski i pigułki. Segmenty przełącznika mają szerokość proporcjonalną do długości etykiety i wysokość 48 dp (było 44 dp, poniżej zalecanego rozmiaru dotyku).
- Nowe zrzuty ekranu w CI „waski-*” (320 dp szerokości, czcionka 130%): ciśnienie, historia w miesiącach, leki, badania, EKG, raport, ustawienia, blokada. Służą do wyłapywania takich rozjazdów, zanim trafią na telefon.

## 0.9.2-preview

- **Długie listy dzielą się na okresy.** Lista „Zapisane pomiary” (Ciśnienie) i lista zapisów EKG (Badania → EKG) mają przełącznik **Dni | Tygodnie | Miesiące**. „Dni”: ostatnie 7 dni rozwinięte dzień po dniu, starsze pomiary w **zwiniętych kartach tygodniowych**. „Tygodnie” i „Miesiące”: same karty okresów (tydzień od poniedziałku), dotknięcie rozwija pozycje, a pozycje są pogrupowane dniami. W Tygodniach rozwinięty jest najnowszy tydzień, w Miesiącach wszystko zwinięte.
- Karta okresu ma jednowierszowe podsumowanie, np. „42 pomiary · średnio 138/88 · tętno 71 · powyżej progu: 9” albo „12 zapisów · tętno 58–96/min · do omówienia: 2”; gdy w okresie są pomiary na progu lub powyżej (EKG: z oznaczeniami), podsumowanie jest pomarańczowe. Karty mają stan „rozwinięte/zwinięte” dla czytnika ekranu.
- Filtr **„Tylko podwyższone”** (ciśnienie) i **„Tylko z oznaczeniami”** (EKG) pokazuje wyłącznie pozycje na progu lub powyżej, albo z oznaczeniami do omówienia z lekarzem. Wybór widoku i rozwinięte karty zostają po obrocie ekranu.
- Historia pomiarów nie zależy już od zakresu 7/30/90 dni (ten zakres nadal wyznacza wykres i podsumowanie nad nią): lista zawsze obejmuje wszystkie pomiary, a jej długość ogranicza grupowanie. Wykres i eksport CSV bez zmian.
- `core`: `History.kt` (grupowanie po dniach, tygodniach i miesiącach, polskie nazwy okresów, podsumowania), 3 nowe testy. Nowe zrzuty ekranu w CI: widok tygodni i miesięcy.

## 0.9.1-preview

- **Odpowiedź AI w stałym formacie, ostylowana w raporcie.** Polecenie dla AI ma nową sekcję „Format odpowiedzi”: model ma odpowiedzieć w Markdown z **ustalonymi nagłówkami** (Podsumowanie, Sprawy pilne, Interakcje lek–lek, Interakcje z jedzeniem i napojami, Pory dnia i harmonogram, Duplikaty i dawki, Powiązania z wynikami (i EKG), Systematyczność, Pytania do lekarza), **tabelami** (kolumny podane w poleceniu), **ramkami** (`> **Pilne:** …`, `> **Do omówienia:** …`, `> **Informacja:** …`), **znacznikami** `[WYSOKIE]`, `[ŚREDNIE]`, `[NISKIE]` i limitem długości. Do polecenia dołączony jest krótki szkielet układu (treść zmyślona).
- **Renderer w raporcie** rozpoznaje te elementy: kolorowe ramki (Pilne czerwona, Do omówienia pomarańczowa, Informacja zielona; każda linia z etykietą to osobna ramka), **plakietki ważności** w tekście i tabelach (także małymi literami i bliskie odmiany: WYSOKA, POWAŻNA, UMIARKOWANA, SŁABA…), a sekcje Podsumowanie, Sprawy pilne i Pytania do lekarza dostają **wyróżnioną kartę**. Stałe nagłówki działają z wyłączaniem sekcji i skracaniem („Tylko podsumowanie i pytania”). Nieznane znaczniki i zwykłe cytaty wyglądają jak dotąd; HTML w odpowiedzi nie jest wykonywany (jest zamieniany na tekst).
- **Szczegółowość odpowiedzi** (Raport → Dla AI): „Krótko (ok. 1 strony)”, czyli ok. 350 słów i 3–5 punktów podsumowania, albo „Szczegółowo” (ok. 1000 słów, 5–8 punktów). Zapisywana w kopii (`ai.detail`, starsze pliki: szczegółowo).
- Dane wzorcowe polecenia AI w testach zaktualizowane celowo (nowa sekcja formatu). 3 nowe testy renderera.
- Nie zrobiono (opcjonalne z propozycji): importer sformatowanego tekstu ze schowka (schowek zwykle daje czysty tekst) oraz podgląd analizy w aplikacji; podgląd stylu jest w podglądzie raportu dla lekarza.

## 0.9.0-preview

Dopracowanie modułu OCR (odczyt leku ze zdjęcia opakowania oraz wyników badań ze zdjęcia).

- **Wstawianie rozpoznanego tekstu do wybranego pola.** W edytorze leku rozpoznane wiersze są przyciskami; dotknięty napis trafia do pola wskazanego przełącznikiem (Nazwa, Substancja, Wskazówka) albo do pola, które ostatnio dotknąłeś (dotknij pola Substancja, potem napisu). Wstawiany tekst jest czyszczony pod pole: w nazwie bez WIELKICH LITER, ®/™ (także „°”, który OCR czyta zamiast ®) i z dopisaną mocą z opakowania, w substancji bez etykiety „Substancja czynna:” i bez mocy.
- **Ręczne zaznaczanie na zdjęciu** („Zaznacz na zdjęciu” w edytorze leku): zdjęcie z obrysowanymi rozpoznanymi napisami; dotknięcie napisu bierze go, a narysowanie palcem prostokąta odczytuje zaznaczony obszar jeszcze raz, z powiększeniem do 4 razy (dokładniej niż przy całym zdjęciu). Tekst trafia do wybranego pola; można zaznaczyć kilka napisów po kolei. Edytor otwiera się ze zdjęciem także wtedy, gdy automatyczny odczyt nic nie znalazł.
- **Lepszy odczyt zdjęć** (leki i wyniki badań): dwa odczyty tego samego zdjęcia, z oryginału i ze wzmocnionego kontrastu w skali szarości (pomaga przy słabym świetle, połysku i bladym druku); wygrywa odczyt z większą liczbą pewnie rozpoznanych znaków (ocena ważona pewnością z ML Kit). Strony PDF nadal czytane jednym przejściem (są renderowane czysto).
- **Wyniki badań ze zdjęcia: ręczne zaznaczenie tabeli.** Gdy odczyt nie znalazł wyników, przycisk „Zaznacz tabelę na zdjęciu” pozwala narysować prostokąt wokół tabeli; obszar jest odczytywany z powiększeniem i trafia do zwykłego ekranu sprawdzania wyników.
- Znaki na brzegach nazwy: znikają wszystkie znaki niebędące literą ani cyfrą (wcześniej tylko wybrane).
- 2 nowe testy (czyszczenie tekstu wstawianego do pól, ocena jakości odczytu), razem 141 testów logiki.

## 0.8.5-preview

Poprawki odczytu leku ze zdjęcia po teście na prawdziwym opakowaniu (nazwa handlowa w jednym wierszu z mocą, pod nią nazwa substancji; odczyt wybrał nazwę substancji albo szum z OCR).

- **Nazwa handlowa w wierszu z mocą** („Nazwa® 20 mg”): moc jest wycinana przed oceną napisu, więc wiersz nie odpada jako „zawierający mg”. Wiersze ze znakiem ® lub ™ są na pierwszym miejscu, potem największe napisy.
- **Substancja czynna pod nazwą handlową** (bez etykiety „Substancja czynna”): wiersz wyglądający na nazwę substancji (sól, np. „…chlorowodorek”, albo rzeczownik w dopełniaczu) trafia do pola Substancja, a nie jest proponowany jako nazwa leku.
- **Śmieci z OCR** (wąskie, wysokie ramki, napisy bez samogłosek, wiersze z przecinkiem) nie są już proponowane jako nazwa.
- **„Pokaż cały rozpoznany tekst”** w edytorze: wszystkie odczytane wiersze od góry jako przyciski, dotknięcie użyje wiersza jako nazwy (gdy odczyt się pomyli, można wskazać właściwy napis zamiast przepisywać). Dzięki temu widać też, co dokładnie rozpoznał OCR.
- 3 nowe testy na zmyślonych tekstach opakowań (zmyślone nazwy; prawdziwych nazw leków w repozytorium nie ma).

## 0.8.4-preview

- Dokumentacja: w README (sekcja Plany) lista kontrolna do testów na telefonie, rzeczy do zrobienia po testach, pomysły do decyzji i rozstrzygnięcia (HeartKit). Bez zmian w aplikacji.

## 0.8.3-preview

- **Wydruk PDF EKG oznacza miejsca zdarzeń na przebiegu.** Każde zdarzenie z listy (przedwczesne uderzenie, przerwa w rytmie, zakłócenie) ma na wykresie **numer** w kółku, a przedwczesne uderzenia i przerwy także **pomarańczowy pas z przerywanymi brzegami** (przedwczesne: ±0,35 s wokół uderzenia; przerwa: od uderzenia przed nią do następnego); zakłócenia zostają na szarym tle z numerem. Te same numery są na liście zdarzeń nad wykresem (np. „1. Przedwczesne uderzenie, 10,6 s”), a pod wykresem jest objaśnienie. Zdarzenie przechodzące przez granicę pasa 10 s ma numer w obu pasach. Dotyczy zarówno osobnego dokumentu EKG (A4 poziomo), jak i sekcji EKG w raporcie dla lekarza. Czytelne także w druku czarno-białym (numery i przerywane brzegi).
- 1 nowy test (numery, pasy, lista, zapis bez zdarzeń).

## 0.8.2-preview

- **Jedna lista leków ze stanem zapasu (bez dublowania).** Ustawienia → Leki to teraz jedna lista: nazwa, dawkowanie, a gdy zapas jest śledzony, linia „Zapas: zostało N, starczy do …” z paskiem. Dotknięcie leku otwiera edycję, gdzie uzupełniasz zapas. Usunięto osobną kartę „Stan zapasów”.
- **Kolory paska zapasu:** zielony (wystarczy), **pomarańczowy** (poniżej progu ostrzeżenia z Ustawień → Przypomnienia), **czerwony** (krytycznie mało: połowa progu, najwyżej 3 dni, co najmniej 1 dzień; przy wyłączonym ostrzeganiu pasek zawsze zielony). Ten sam kolor ma linia z opisem zapasu.
- **Ekran Leki bez długiej karty na dole:** zamiast niej odnośnik „Sprawdź zapasy leków ›” (otwiera Ustawienia → Leki). Gdy coś się kończy, na górze ekranu Leki jest ostrzeżenie z odnośnikiem „Sprawdź zapasy i uzupełnij ›”.
- 1 nowy test (poziomy kolorów paska).

## 0.8.1-preview

- **Podgląd stanu zapasów leków.** Wpisana liczba tabletek nie była nigdzie widoczna poza linią przy dawce. Teraz jest karta **„Zapas leków”** na dole ekranu Leki oraz **„Stan zapasów”** na górze Ustawienia → Leki (dotknięcie wiersza otwiera edycję leku, żeby poprawić liczbę po przeliczeniu opakowań). Każdy wiersz pokazuje, ile zostało, na ile dni starczy według planu i do kiedy, z paskiem (skala do 30 dni; pomarańczowy poniżej progu ostrzeżenia). Lista jest posortowana od leku, któremu zabraknie najszybciej, i nie zawiera leków zakończonych. Linia „Zapas” jest też przy każdym leku na liście w Ustawieniach.
- 1 nowy test (kolejność i zakończone leki).

## 0.8.0-preview

- **Dodawanie leku ze zdjęcia opakowania** (Ustawienia → Leki → „Ze zdjęcia”, także w pustej liście leków): aparat albo galeria, rozpoznawanie tekstu na telefonie (ML Kit, nic nie jest wysyłane). Z tekstu odczytywane są **nazwa** (największy napis na opakowaniu, z alternatywami do wyboru), **moc** (np. 10 mg, 5 mg/ml), **substancja czynna**, **jednostka dawki** (tabl., kaps., ml, sasz., plaster…) i **liczba sztuk w opakowaniu**, która od razu ustawia zapas leku. Wynik otwiera się w edytorze leku jako propozycja z ostrzeżeniem „sprawdź”; dawkowanie ustawia użytkownik. Aplikacja nie ma bazy leków (działa bez internetu), więc nie podpowiada dawkowania ani interakcji, tylko odczytuje to, co jest wydrukowane na opakowaniu.
- Logika (`MedScan` w module `core`): wybór nazwy po wysokości napisu z odrzucaniem napisów pomocniczych (tabletki, producent, data ważności, numery), normalizacja WIELKICH LITER, obsługa płynów, kapsułek i plastrów, odczyt substancji także z następnej linii i z ulotkowego „Substancją czynną leku jest…”. 6 nowych testów na zmyślonych tekstach opakowań.

## 0.7.3-preview

- Trend tętna EKG: brakował pierwszego podpisu daty (północ dnia pierwszego zapisu wypadała przed osią). Naprawione.

## 0.7.2-preview

- **Trend tętna z zapisów EKG jest skalowalny jak wykres ciśnienia:** wybór zakresu (30 dni, 90 dni, rok, wszystko), stała skala czasu (co najmniej 7 dp na dzień), więc przy wielu zapisach wykres jest szerszy i przewija się palcem w bok (otwiera się na najnowszych), a oś tętna zostaje po lewej. Podpisy dat dobierane do skali. Punkty zapisów z oznaczeniami są pomarańczowe (wcześniej podpis mówił błędnie „czerwone”).

## 0.7.1-preview

- Poprawka testów zrzutów ekranu (zdublowana nazwa testu), które w 0.7.0 nie powstały. Bez zmian w aplikacji.

## 0.7.0-preview

Siedem nowych funkcji.

1. **Blokada aplikacji** (Ustawienia → Blokada aplikacji): odcisk palca, twarz albo blokada ekranu telefonu przez systemowe okno uwierzytelniania (AndroidX Biometric). Włączenie i wyłączenie wymagają potwierdzenia. Opóźnienie: zaraz, 30 s lub 5 min (czas liczony zegarem monotonicznym); opcja ukrycia w ostatnich aplikacjach i blokady zrzutów ekranu. Ustawienia są tylko na tym telefonie, poza kopią zapasową. Ekran blokady zasłania całą aplikację, także edytory i komunikaty, a czytnik ekranu nie czyta tego, co jest pod spodem.
2. **Zapas leków:** pole „Ile zostało w opakowaniu” w edycji leku, odliczanie odhaczonych dawek, prognoza „starczy na około N dni” (według planu, z dawkami z kolejnych dni), baner na ekranie Leki, linia „Zapas” przy leku. Nowe pola leku w kopii (`stock`, `stockDate`; starsze pliki wczytują się bez zmian).
3. **Powiadomienia o kopii zapasowej i kończącym się zapasie** (niezależne od przypomnień o dawkach), z progami w Ustawieniach → Przypomnienia (zapas: 7 dni, kopia: 30 dni, 0 = wyłączone). Planowane na dzień, w którym stają się aktualne, potem codziennie do załatwienia sprawy. Neutralna treść na zablokowanym ekranie. Nowe ustawienia w kopii (`remind.stock`, `remind.backup`).
4. **Trend tętna z zapisów EKG:** wykres nad listą zapisów (od dwóch zapisów), z wyróżnionymi punktami zapisów z oznaczeniami do omówienia.
5. **Eksport CSV** (Ustawienia → Kopie zapasowe i dane): ciśnienie, wyniki badań, dawki z ostatnich 90 dni, podsumowanie EKG. Średnik, przecinek dziesiętny, UTF-8 z BOM, CRLF, ochrona przed formułami arkusza.
6. **Skrót na ikonie i widżet „dodaj pomiar ciśnienia”:** otwierają ekran dodawania pomiaru. Widżet pokazuje tylko czas ostatniego pomiaru (bez wartości) i odświeża się po zapisie danych.
7. **Wykres ciśnienia: czerwone punkty** dla pomiarów na progu podwyższonego ciśnienia lub powyżej (próg z Ustawień), z podpisem pod wykresem.

Inne: nowa zależność `androidx.biometric` i `androidx.fragment` (Apache-2.0, wpis w licencjach); uprawnienie `USE_BIOMETRIC`; aplikacja nadal bez uprawnienia INTERNET. Nowe zrzuty ekranów w CI (dane, blokada, trend EKG). 12 nowych testów (zapas, przypomnienia systemowe, CSV, trend EKG, zasady blokady, kopia z nowymi polami).

## 0.6.12-preview

- **Szybkie usuwanie EKG z listy.** Przy każdym zapisie w Badania → EKG jest przycisk „Usuń” (jak przy pomiarach ciśnienia), z pytaniem o potwierdzenie. Nie trzeba wchodzić w zapis. Stuknięcie w sam wiersz nadal otwiera zapis.

## 0.6.11-preview

- **Regresja z 0.6.9: głębokie skoki w przeciwną stronę (ruch, odklejenie elektrody) były liczone jako uderzenia** (na wykresie pojawiały się trójkąty przy zakłóceniach, a z nimi fałszywe odstępy RR). Ratowanie dużych uderzeń przed uznaniem za zakłócenie dotyczy teraz tylko wychyleń tego samego kierunku co zwykły QRS; skoki przeciwne zostają zakłóceniem. Test: duże uderzenie tego samego kierunku jest uderzeniem, głęboki skok przeciwny jest zakłóceniem i nie tworzy uderzenia.
- **Podgląd EKG: opis „Pokazane na wykresie” mówi prawdę.** Pojawia się tylko, gdy zdarzenie faktycznie mieści się w widocznym oknie; po przesunięciu widoku karta wraca do „Pokaż na wykresie ›”, a nad mapą jest przycisk „Wróć do zdarzenia: …”.
- **Mniej przypadkowych zmian widoku:** przesuwanie jednym palcem używa standardowego detektora z progiem ruchu (dotknięcie i pionowe przewijanie ekranu nic nie zmieniają), powiększanie to osobny detektor dwóch palców, a mapa zapisu reaguje na przeciągnięcie, nie na samo dotknięcie (wcześniej przypadkowy dotyk przy przewijaniu strony mógł przestawić widok na koniec zapisu).
- Nowy zrzut ekranu `ekg-powiekszenie-zdarzenie` (widok otwarty na pierwszym zdarzeniu) do kontroli w CI.

## 0.6.10-preview

- **Decyzja: zostajemy przy własnych algorytmach EKG.** Modele HeartKit (TensorFlow Lite) nie będą dodawane: były trenowane na EKG z plastra i mogłyby pogarszać odczyt zapisów odtworzonych z zegarka, a własne reguły są jawne, opisane w aplikacji i sprawdzone testami. Usunięto je z planów w README; licencja HeartKit pozostaje w wykazie jako oceniona i niedołączona. Bez zmian w kodzie.

## 0.6.9-preview

Poprawki z niezależnego przeglądu modułu EKG i całej aplikacji (każdą uwagę sprawdzono w kodzie, kilka potwierdzono uruchomieniem).

**EKG, analiza**
- **Przerwy dłuższe niż 3 s były niewidoczne** (zapis z przerwą 3,2 s lub 4,5 s dostawał „Rytm regularny”). Odstępy 3–10 s bez zakłócenia są teraz zgłaszane jako przerwa (nie wchodzą do SDNN i RMSSD).
- **Duże, szerokie lub odwrócone uderzenie (np. komorowe) było uznawane za zakłócenie**, więc wychodziło „Rytm regularny”. Wychylenie z zespołem o stromości zwykłego QRS w pobliżu (i amplitudą co najmniej 0,5 mV) zostaje uderzeniem do oceny; powolne falowanie i szum nadal są zakłóceniem.
- **Zapis słabej jakości** (zakłócenia w ponad 35% czasu albo niska korelacja kształtu) nie dostaje już oznaczenia „Rytm regularny”, tylko „Zapis słabej jakości”.
- **Błędna skala czasu dla stron poziomych:** obraz był ograniczany osobno w szerokości i wysokości, a skala liczona z nominalnych 300 dpi, więc A4 poziomo dawał czas skrócony o ok. 15% i tętno zawyżone. Teraz jedna skala dla obu osi i faktyczna rozdzielczość obrazu. Edytor ostrzega, gdy tętno z przebiegu różni się od tętna z zegarka o ponad 15%.
- Pasy dużo krótsze od typowego (ikona, plama, pojedyncza kreska) nie są doklejane do przebiegu (przesuwały całą oś czasu). Zapisy krótsze niż 3 s nie są importowane.
- **Uszkodzony zapis wektorowy** w kopii (przepełnienie indeksu) rzucał wyjątek i unieważniał wczytywanie całego pliku; teraz takie jedno EKG jest pomijane, a reszta danych się wczytuje.
- Mediana ruchoma (usuwanie dryfu) liczona oknem przesuwnym zamiast sortowania okna dla każdej próbki; wynik analizy jest zapamiętywany (po identyfikatorze i zawartości), więc lista EKG, raporty i raport dla AI nie liczą go od nowa przy każdym odświeżeniu.
- Opis metody zgodny z kodem: stromość (energia pochodnej 4×, nachylenie 2×), rozdzielczość 4 ms przy 250 Hz, zakres odstępów RR 0,25–3,0 s, warunki koloru piksela, pasy poziome i pionowe, ograniczenie słabych uderzeń.
- Liczby w tekstach z kropką dziesiętną zawsze w układzie `Locale.ROOT`; wykres w PDF: zakres amplitudy dopasowany do wysokości pasa (nie wchodzi w następny pas); informacja, gdy zapis jest dłuższy niż 30 s (wykres pokazuje pierwsze 30 s).

**Interfejs**
- Edytory pełnoekranowe uwzględniają wcięcie ekranu (`safeDrawing`), czytnik ekranu nie czyta zasłoniętej aplikacji, komunikaty są widoczne nad klawiaturą.
- Badania, zakładka EKG: bez przycisków „Skanuj wyniki” i „Dodaj ręcznie” (dotyczą wyników badań). „Wstecz” w szczegółach parametru wraca do listy badań.
- Import EKG: komunikat, gdy nie odczytano daty z wydruku; ostrzeżenie o zapisie z tą samą datą i godziną (duplikat). Potwierdzenie wczytania kopii podaje też liczbę wyników badań i EKG.
- Raport dla lekarza: zdanie „Brak zapisów EKG w wybranym okresie” (gdy EKG są, ale poza okresem) i informacja, że pokazano najnowsze z większej liczby; podpowiedź o limitach (6 dla lekarza, 5 dla AI).
- „Kopiuj JSON” nie wysypuje aplikacji przy bardzo dużej kopii (podpowiedź: „Zapisz JSON”); pliki tymczasowe udostępnienia są usuwane przy starcie aplikacji.
- Cele dotykowe co najmniej 48 dp (małe przyciski, „Usuń to EKG”, „Jak to jest liczone”), mapa zapisu wyższa; tekstowe wartości statystyk (np. „umiarkowana”) mniejszą czcionką, bez łamania wyrazu.
- 5 nowych testów (przerwy powyżej 3 s, duże i odwrócone uderzenia, analiza przy 250 Hz, uszkodzony zapis wektorowy w kopii, ikona doklejana jako pas) i rozszerzony test raportu.

## 0.6.8-preview

- **Poprawka: dotknięcie nieprawidłowości pokazywało zły fragment wykresu.** Podgląd EKG był przewijalnym paskiem, którego położenie zależało od chwilowego układu ekranu, więc przejście do zdarzenia bywało nietrafione (np. do zakłóceń na końcu zapisu zamiast do przedwczesnego uderzenia). Podgląd przepisano: położenie okna (sekunda przy lewej krawędzi i liczba widocznych sekund) jest teraz stanem, a rysowana jest tylko widoczna część. Dotknięcie karty zawsze ustawia zdarzenie na środku okna (co najmniej 4 s, dla dłuższych zdarzeń z zapasem) i zaznacza je pasem.
- **Przeciąganie i powiększanie:** jeden palec przesuwa wykres poziomo (ruch pionowy nadal przewija ekran), dwa palce powiększają wokół punktu dotyku (od całego zapisu do 2 s). Przyciski „Całość, 10 s, 5 s, 2 s” zachowują środek bieżącego zdarzenia.
- **Mapa zapisu** pod wykresem: pokazuje okno i zdarzenia (żółte: wymagające uwagi); dotknięcie przeskakuje do wskazanego miejsca.
- Okno podglądu (`EcgViewport`) leży w module `core`: ograniczanie do zapisu, przejście do zdarzenia, powiększanie z zachowaniem sekundy pod palcem, przesuwanie.
- Podpis osi czasu przy prawej krawędzi nie jest już ucinany.
- 3 nowe testy (przejście do każdego zdarzenia, w tym przy brzegach zapisu; powiększanie; przesuwanie i krótkie zapisy).

## 0.6.7-preview

- **Eksport EKG do PDF.** W edytorze zapisu przycisk „Eksport PDF” (obok „Powiększ przebieg”) i w zakładce Raport → Dla lekarza lista zapisów EKG z wybranego okresu z przyciskiem „PDF” przy każdym. Powstaje samodzielny dokument jednego zapisu: **A4 poziomo, przebieg w skali papieru** (25 mm/s i 10 mm/mV, 100% skali, więc 10 s to 250 mm), wskaźniki, wyniki ogólne i zdarzenia z czasem (przedwczesne uderzenia, przerwy, zakłócenia), notatka, opis metody i zastrzeżenie, że to nie jest badanie EKG ani diagnoza. Zapis do PDF lub druk przez okno systemowe, jak w raporcie dla lekarza. Do eksportu trafiają bieżące wartości z formularza (data, godzina, tętno, ocena, notatka), także dla zapisu jeszcze niezapisanego.
- **Sekcja EKG w raporcie dla lekarza** ma teraz też zdarzenia z czasem (zamiast powtarzania ich w ogólnych wynikach).
- Wydruk w skali wymaga drukowania „w 100%” (bez dopasowania do strony) i pozycji poziomej; aplikacja ustawia A4 poziomo.
- 1 nowy test (dokument EKG: skala papieru, A4 poziomo, zdarzenia, ucieczka znaków HTML, sekcja w raporcie).

## 0.6.6-preview

- **Lista nieprawidłowości pod wykresem w podglądzie EKG.** Pod powiększanym przebiegiem są teraz karty z opisem każdej wykrytej nieprawidłowości i jej położeniem w czasie: przedwczesne uderzenia (z odstępami RR i opisem kształtu), przerwy w rytmie i zakłócenia pominięte w analizie. **Dotknięcie karty powiększa wykres, przewija go do tego miejsca i zaznacza je** (pas z pionowymi liniami). Ogólne wyniki, które dotyczą całego zapisu (wolne lub szybkie tętno, rytm nieregularny, odstępy jak przy migotaniu), mają osobne karty z przyciskiem „pokaż całość”. Gdy nic nie wykryto, widać o tym informację.
- Analiza zwraca teraz zdarzenia z czasem (`EcgEvent`), posortowane w kolejności zapisu.
- 1 nowy test (czasy i opisy zdarzeń, przerwa, zakłócenie, kolejność).

## 0.6.5-preview

- **Zapis EKG wektorowy: wierny i mały.** Przebieg (250 próbek/s) jest zapisywany jako punkty załamania linii (uproszczenie Ramera, Douglasa i Peuckera, błąd pionowy do 0,02 mV, czyli ok. 2 piksele wydruku w 300 dpi): na zmierzonym wydruku 30 s to ok. 4,5 KB (1657 punktów z 7410) wobec 9,9 KB poprzedniego zapisu z równymi próbkami i 93 KB pierwotnej listy liczb. Pomiar: błąd względem natywnych obrazów z PDF to 0,050 mV, tak samo jak dla równych próbek (0,049 mV), bo o wierności decyduje rastrowa kopia linii w PDF, a nie zapis. Szczyty R zostają zachowane. Przebieg w pamięci jest sprowadzany do punktu stałego zapisu, więc wielokrotne zapisywanie i odczyt nie zmieniają go ani o jedną próbkę. Zapisy w starszych formatach (lista liczb, zapis różnicowy) wczytują się i są przepakowywane.
- **Mniej pamięci przy renderowaniu 300 dpi.** Strona PDF nie jest trzymana jako duża bitmapa ani jako tablica pikseli: czytana wierszami zamienia się od razu na maskę jednobajtową (ok. 8,7 MB zamiast 35 MB tablicy pikseli) i jest zwalniana, a OCR nagłówka ma osobny, mały render 200 dpi. Szacunkowy szczyt pamięci spada z ok. 100 MB do ok. 44 MB (wartość policzona z rozmiarów, nie zmierzona na telefonie).
- Częstotliwość próbkowania zapisu 250 Hz (wcześniej 125 Hz): dokładniejsze położenie szczytów R i pomiar szerokości QRS (rozdzielczość 4 ms zamiast 8 ms).
- 4 nowe testy (granica błędu i rozmiar zapisu wektorowego, brak dryfu przy wielokrotnym zapisie, uszkodzone dane, zgodność digitalizacji z maski i z pikseli).

## 0.6.4-preview

- **Podgląd EKG z powiększaniem.** W edytorze zapisu przycisk „Powiększ przebieg” otwiera jeden ciągły pas całego zapisu: przesuwasz go palcem, dwoma palcami powiększasz i zmniejszasz (od całego zapisu do 2 s na ekranie), a przyciski „Całość, 10 s, 5 s, 2 s” ustawiają skalę jednym ruchem. Siatka jak na papierze (mała kratka 0,04 s i 0,1 mV), trójkąty przy uderzeniach, szare tło przy zakłóceniach, podpisy sekund.
- **Renderowanie PDF w 300 dpi** (wcześniej 200): według pomiaru błąd odtworzenia przebiegu spada z 0,12 do 0,05 mV (README). Gdy brakuje pamięci, aplikacja sama wraca do 200 dpi. OCR nagłówka działa na zmniejszonej kopii 200 dpi, żeby nie trzymać w pamięci kilku dużych bitmap.
- **Licencje składników zewnętrznych.** Nowy plik `THIRD-PARTY-NOTICES.md` (pełne teksty i obowiązki) oraz sekcja „Licencje i źródła algorytmów” w O aplikacji: Phosphor Icons (MIT, z notą praw autorskich), Compose i AndroidX (Apache-2.0), Kotlin i biblioteki kotlinx (Apache-2.0), ML Kit (warunki Google), publikacje, na których oparto algorytmy. Zapisano też dane o HeartKit (BSD-3-Clause, Copyright (c) 2022 Ambiq) wraz z obowiązkami na wypadek jego dołączenia; **HeartKit nie jest dołączony do aplikacji**.
- **Modele HeartKit (TensorFlow Lite) nie zostały dodane**: pliki modeli są w Model Zoo, który nie jest dostępny ze środowiska budowania, więc nie dało się sprawdzić formatu wejścia, normalizacji ani klas ani przetestować wnioskowania. Szczegóły i warunki w README (Plany).
- 2 nowe testy (digitalizacja w skali 300 dpi w rozsądnym czasie, spójność danych o licencjach).

## 0.6.3-preview

- **Zwarty zapis EKG w kopii zapasowej.** Przebieg był zapisywany jako czytelna lista liczb i jedno 30-sekundowe EKG zajmowało w kopii około 93 KB (100 zapisów to prawie 9 MB, a plik danych jest serializowany przy każdej zmianie, ok. pół sekundy). Teraz przebieg jest pakowany (różnice kolejnych próbek, zmienna długość, base64) i zajmuje około 8 KB, bez utraty dokładności. Zapisy w starym formacie wczytują się i przepakują przy następnym zapisie danych; uszkodzony zapis jest pomijany, a reszta kopii się wczytuje.
- **Zmierzona wierność odtworzenia przebiegu** (opis w README): porównanie z natywnymi obrazami pasów zapisanymi w PDF (454 ppi) na jednym wydruku z zegarka.
- 2 nowe testy (pakowanie bez strat i rozmiar, wczytywanie starego formatu i uszkodzonego zapisu).

## 0.6.2-preview

- **EKG: wzorzec losowej nieregularności odstępów RR.** Trzy wskaźniki z literatury o wykrywaniu migotania przedsionków z samych odstępów między uderzeniami (znormalizowane RMSSD, odsetek punktów zwrotnych, entropia próbkowa) dają oznaczenie „Odstępy jak przy migotaniu przedsionków”, gdy spełnione są wszystkie trzy. Bigeminia, trigeminia, zmienność oddechowa i pojedyncze przedwczesne uderzenie nie są tak oznaczane. Na sygnałach syntetycznych wzorzec jest wykrywany w ok. 90% zapisów losowych, bez fałszywych oznaczeń w zdrowym rytmie. **Progi nie były walidowane na prawdziwych zapisach z migotaniem** (brak dostępu do baz PhysioNet w środowisku budowania) i aplikacja nie rozpoznaje migotania, więc oznaczenie jest tylko sygnałem do konsultacji.
- **Kształt uderzeń i szerokość QRS.** Z czystych uderzeń powstaje szablon; zgodność kształtu z szablonem wpływa na ocenę jakości zapisu, a przedwczesne uderzenie dostaje opis „kształt odmienny (możliwe komorowe)” albo „zbliżony (możliwe przedsionkowe lub nadkomorowe)”. Szerokość QRS (z rozdzielczością 8 ms, zwykle niższa niż pomiar kliniczny) służy do porównania uderzeń.
- Detektor uderzeń ma niższy próg (25% zamiast 40% mediany maksimów), żeby nie pomijać szerokich zespołów o łagodniejszych zboczach (typowych dla pobudzeń komorowych). Na sprawdzonym prawdziwym wydruku wynik się nie zmienił.
- Nowe wskaźniki są w widoku zapisu, w raporcie dla lekarza (szerokość QRS) i dla AI (wskaźniki i kształt). Opis algorytmów w aplikacji i README jest rozszerzony, a test pilnuje zgodności liczb z kodem.
- 6 nowych testów (wzorzec jak przy migotaniu, wzorce regularne, własności wskaźników, kształt przedwczesnego uderzenia, szerokość i jakość, opis metody).

## 0.6.1-preview

- **Przyciski na dole okien edycji nie chowają się już za paskiem systemowym** (zgłoszone dla ekranu „Nowe EKG z zegarka”). Pełnoekranowe edytory (EKG, lek, wynik, analiza AI i inne) są rysowane w głównym oknie aplikacji zamiast w osobnym oknie dialogu, więc marginesy pasków systemowych i klawiatury działają tak samo jak na zwykłych ekranach. Komunikaty są widoczne także nad edytorem.
- **Czytelniejszy wynik analizy EKG:** wskaźniki w trzech kafelkach, lista „Co wykryto” z ikoną, pogrubionym tytułem i opisem, ramka „Ważne” z krótkimi punktami zamiast jednego bloku tekstu.
- **Pole „Ocena zegarka” zawiera już tylko ocenę rytmu** (OCR sklejał w nim kolumny nagłówka, np. „Rytm zatokowy Średnie tętno:73”).
- **Opis obliczeń i algorytmów:** w aplikacji (rozwijane „Jak to jest liczone”), w README, w skrócie w raporcie dla lekarza i dla AI. Test pilnuje, żeby liczby w opisie zgadzały się ze stałymi w kodzie.
- **EKG w raporcie dla AI:** nowa pigułka „EKG z zegarka” w zakładce Raport → Dla AI. Do raportu trafiają wskaźniki (tętno, zmienność RR, jakość, zakłócenia), wyniki analizy i kolejne odstępy RR w milisekundach, ale nie surowy przebieg. Polecenie dla modelu dostaje punkt o EKG (z zakazem oceny QT i ST oraz prośbą o wskazanie, kiedy potrzebne jest pełne EKG, szczególnie przy lekach wydłużających QT i zaburzeniach elektrolitów). Raport bez zapisów EKG jest identyczny jak wcześniej.
- Komunikaty EKG używają polskiego przecinka dziesiętnego, a „Rytm regularny” nie pojawia się już obok wykrytego przedwczesnego uderzenia.
- 4 nowe testy (czyszczenie oceny rytmu, raport AI z EKG i bez, kopia z flagą, zgodność opisu metody z kodem).

## 0.6.0-preview

- **EKG z zegarka.** W zakładce Badania nowa karta „EKG”: wczytujesz PDF wyeksportowany z aplikacji zegarka lub opaski (jedno odprowadzenie, zwykle 30 s). Aplikacja na telefonie odtwarza przebieg z obrazu (czerwona linia na siatce, 25 mm/s i 10 mm/mV), odczytuje z nagłówka datę, godzinę, tętno i ocenę rytmu zegarka (OCR, bez imienia, płci, wieku, wzrostu i wagi), a potem liczy tętno, odstępy między uderzeniami (RR) i ich zmienność.
- **Wskazuje kandydatów do omówienia z lekarzem:** tętno poniżej 50 lub powyżej 100/min, rytm wyraźnie nieregularny (możliwe migotanie przedsionków albo częste pobudzenia dodatkowe), przedwczesne uderzenia z dłuższą przerwą po nich, przerwy w rytmie. Zakłócenia ruchowe są rozpoznawane i pomijane w analizie (zaznaczone na przebiegu). Aplikacja nie mierzy odstępu QT ani odcinka ST i nie rozpoznaje niedokrwienia; każdy wynik ma tę adnotację i wskazówkę, kiedy nie czekać na analizę.
- Przebieg (125 próbek/s, setne części mV) i dane zapisu są w kopii zapasowej, w tym zaszyfrowanej (nowe pole `ecgs`, starsze kopie wczytują się bez zmian). Wskaźniki liczy się na żądanie, więc ulepszenia algorytmu działają także na starych zapisach.
- **Raport dla lekarza:** sekcja „EKG z zegarka” (pigułka „EKG z zegarka” w zakładce Raport) z wskaźnikami, wynikiem oceny zegarka i przebiegiem w układzie jak na wydruku, z oznaczonymi uderzeniami.
- Algorytm napisany od zera w module `core` (bez bibliotek zewnętrznych, bez sieci), sprawdzony na jednym prawdziwym wydruku z zegarka (tętno z odtworzonego przebiegu zgodne z podanym przez zegarek, zakłócenia ruchowe pomijane) oraz na zmyślonych sygnałach w 15 nowych testach (rytm regularny, nieregularny, przedwczesne uderzenie, bradykardia, tachykardia, pauza, artefakt, krótki zapis, odtworzenie z obrazu pionowego i poziomego, kopia zapasowa, raport, ucieczka znaków HTML). Prawdziwy wydruk nie jest częścią repozytorium.

## 0.5.2-preview

Przegląd kodu aplikacji i poprawki znalezionych problemów.

- **Bezpieczniejszy zapis danych:** zapis przez `AtomicFile` (synchronizacja z dyskiem, poprzedni dobry plik zostaje, gdy zapis się przerwie), zapis także przy opuszczeniu ekranu (nie tylko przy zatrzymaniu), ostrzeżenie w aplikacji, gdy zapis na dysk się nie udał (np. brak miejsca). Uszkodzony plik danych jest odkładany jako jedna kopia (`state.uszkodzony.json`) zamiast nowego pliku przy każdym starcie.
- **Przypomnienia:** okno alarmów jest kroczące, więc po każdym przypomnieniu uzupełnia się o kolejne dni (wcześniej wygasały po 14 dniach bez otwarcia aplikacji). Alarmy ustawiają się od nowa po zmianie strefy czasu, zmianie zegara i zmianie zgody na dokładne alarmy. Błąd ustawiania alarmów nie przerywa już uruchomienia aplikacji (wcześniej mógł powodować awarię przy każdym starcie). Od Androida 13 dokładne alarmy nie wymagają prośby (`USE_EXACT_ALARM`). Po wczytaniu kopii z włączonymi przypomnieniami ekran ustawień pokazuje przyciski „Zezwól na powiadomienia” i „Zezwól na dokładne alarmy”, jeśli brakuje zgód.
- **Prywatność:** powiadomienia o lekach pokazują na zablokowanym ekranie wersję neutralną, gdy ukryta jest wrażliwa treść; skopiowany raport i kopia JSON są oznaczone w schowku jako wrażliwe (Android 13+); pliki tymczasowe z udostępniania i aparatu są kasowane przy starcie aplikacji.
- **Formularze nie tracą wpisanych danych** przy obrocie ekranu, zmianie motywu lub rozmiaru czcionki (aktywność sama obsługuje zmiany konfiguracji). Edycja istniejącej analizy AI nie otwiera się już po obrocie jako nowa.
- **Klawiatura** nie zasłania pól wpisywania na Androidzie 15 (odstęp na klawiaturę).
- **OCR:** poprawione zmniejszanie dużych zdjęć i stron PDF oraz komunikat zamiast awarii, gdy zdjęcie jest za duże dla pamięci telefonu.
- Drobne: pola liczbowe w Ustawieniach nie zapisują danych samym otwarciem ekranu; pola wyboru dawek i wyników skanu są dla TalkBack przełącznikami z odczytywanym stanem; wczytanie uszkodzonego pliku pokazuje komunikat zamiast awarii; podgląd i druk raportu zwalniają WebView.
- CI sprawdza, że zbudowany APK nie ma uprawnienia INTERNET.
- **Poprawki logiki (przegląd modułu `core`):**
  - Raport dla lekarza nie liczy już dzisiejszych dawek, których pora jeszcze nie minęła, jako braków (zgodność z planem była zaniżona, np. 54% zamiast 56%; raport dla AI liczył to już poprawnie). Wzorcowe pliki raportów z poprzedniej wersji zostały w tych trzech liczbach świadomie zaktualizowane.
  - Statystyki i raporty za długie okresy (ponad 800 dni) uwzględniają teraz najnowsze dni; wcześniej po cichu ucinany był koniec okresu.
  - Dawka przyjęta po północy (pora 23:30, przyjęcie 00:15) liczy się jako +45 minut spóźnienia, a nie -1395.
  - Zmiana daty kontroli przenosi wpisany wynik razem z kontrolą (wcześniej wynik znikał z dziennika badań).
  - Wczytanie pliku z wynikami nie kasuje zakresów odniesienia, gdy plik ich nie ma.
  - Kopie z absurdalnymi wartościami ciśnienia (np. miliardy) są odrzucane przy wczytaniu zamiast zawieszać wykresy; plik z bardzo głębokim zagnieżdżeniem JSON daje komunikat zamiast awarii.
  - Odszyfrowanie: sprawdzanie liczby iteracji przed zamianą na liczbę całkowitą (ogromna wartość zawijała się do małej), górny limit 2 mln, błędny base64 daje komunikat o błędnym pliku.
  - Liczby: „5f”, „5d” czy „0x1p3” nie są już przyjmowane jako liczby.
  - Skan wyników: LDL nie trafia do parametru HDL (dopasowanie nazw „prawie takich samych” działa tylko dla nazw nieznanych), nazwy z kwalifikatorem („nie-HDL”, „zjonizowany”, „w moczu”) nie są mylone z podstawowym badaniem, zapis „< 0,5” z odstępem zachowuje znak „<”.
  - Analiza AI: tekst typu „koszt $5 i $10” nie jest traktowany jak wzór, nagłówek „## Gen C#” zachowuje znak „#”, a bardzo długie linie nie zamrażają ekranu.
  - 12 nowych testów regresji.
- README: procedura wydania aplikacji (Google Play i inne drogi).

## 0.5.1-preview

- **Poprawka komunikatów (snackbar) w ciemnym motywie:** po wczytaniu kopii pojawiała się jasna belka bez widocznego tekstu. Styl tekstu w motywie miał na stałe ustawiony jasny kolor, który wygrywał z kolorem paska. Teraz tekst bierze kolor z kontenera, więc na jasnym pasku jest ciemny. Dodane zrzuty testowe komunikatu w obu motywach.
- **Obtainium:** każda kompilacja ma teraz własne wydanie w Releases z unikalnym tagiem `v<wersja>-b<numer>` (wcześniej jedno wydanie było kasowane i tworzone od nowa pod tym samym tagiem, więc Obtainium nie widział zmiany). Zostaje 5 ostatnich wydań kompilacji, starsze są usuwane. Instrukcja dodania aplikacji w README.
- **Podpis jawnie plikiem klucza:** build podaje do Gradle ścieżkę klucza (`-PlekiKeystore`), zamiast polegać na domyślnym kluczu debug, i po zbudowaniu sprawdza, że podpis APK zgadza się z kluczem z pliku (inaczej przerywa build). Wcześniej APK mógł dostać inny podpis niż klucz z sekretu.
- **Stały klucz podpisu:** workflow używa klucza z sekretu `DEBUG_KEYSTORE_BASE64`, żeby aktualizacje wchodziły na wierzch bez odinstalowywania. Opis wydania pokazuje odcisk certyfikatu (SHA-256) albo ostrzega, gdy APK jest podpisany kluczem tymczasowym. Pierwsze przejście na stały klucz wymaga jednorazowej reinstalacji (kopia zapasowa danych przed odinstalowaniem).

## 0.5.0-preview

- **Wykres ciśnienia w czasie, przewijany w poziomie.** Stała skala czasu zamiast ściskania całego okresu na szerokości ekranu: oś ciśnienia zostaje po lewej, wykres otwiera się na najnowszych dniach i przesuwa palcem. Zakres: 7, 30, 90 dni, rok lub wszystko. Do 45 dni pojedyncze pomiary, dłużej słupek min–max dla każdego dnia i linia średnich, podpisy tygodni lub miesięcy, przerywane linie progów.
- **Raport dla lekarza przy długich okresach:** wykres cięty na kawałki po 91 dni, zestawienie tygodniowe (powyżej ok. 6 miesięcy miesięczne) ze średnimi, zakresami, tętnem i liczbą pomiarów podwyższonych i niskich zamiast tabeli każdego pomiaru. Raporty do 45 dni są bez zmian (nadal identyczne z poprzednimi wersjami).
- **Analiza AI jako uzupełnienie raportu dla lekarza.** Pole do wklejenia odpowiedzi modelu AI (przycisk „Wklej ze schowka”), tytuł i data, kilka analiz do wyboru. Markdown i wzory LaTeX są porządkowane do zwykłego tekstu. Długą odpowiedź można skrócić, wyłączając całe sekcje; domyślnie zostają podsumowanie, sprawy pilne, wnioski, zalecenia i pytania do lekarza. W raporcie analiza ma na końcu osobny nagłówek i adnotację, że to tekst AI, a nie ocena lekarska.
- **Analizy są częścią kopii zapasowej** (także zaszyfrowanej), nowe pole `analyses` z wartością domyślną, więc starsze kopie wczytują się bez zmian.
- Testy: czyszczenie LaTeX i Markdown, sekcje i skracanie, geometria i podpisy wykresu dla tygodnia, 90 dni i roku, raport roczny, raport z analizą, zapis i odczyt kopii (także zaszyfrowanej) z analizami. Razem 59 testów logiki.

## 0.4.0-preview

- **Dodawanie wyników badań ze zdjęcia lub PDF (OCR).** W zakładce Badania przycisk „Skanuj wyniki”: zdjęcie z aparatu, zdjęcia z galerii (do 6) albo plik PDF (do 12 stron). Tekst rozpoznaje ML Kit na telefonie (model dołączony do aplikacji), więc nic nie jest wysyłane, a zdjęcia i pliki nie są zapisywane. Aplikacja składa wiersze tabeli z położenia tekstu, odczytuje nazwę, wynik, jednostkę i zakres odniesienia, rozpoznaje datę pobrania i dopasowuje parametry do tych z aplikacji (znane nazwy polskie i skróty, np. HGB, WBC, K, Na) albo proponuje nowe.
- **Ekran sprawdzania przed zapisem:** każdy wynik można poprawić, odznaczyć albo przypisać do innego parametru. Ostrzeżenia: inna jednostka niż w aplikacji (np. mg/dl zamiast mmol/l; takie wyniki są domyślnie odznaczone), wynik z tego dnia już zapisany, duża zmiana względem poprzedniego wyniku (pomyłka w przecinku), znaki „<” i „>”. Widoczny jest też oryginalny wiersz i cały rozpoznany tekst (można go skopiować).
- 19 nowych testów rozpoznawania (układy tabel, przecinki i kropki, skróty, flagi H/L, daty, jednostki, dopasowanie, ostrzeżenia, zapis). Trzy układy (tabela z nagłówkiem, lista „Nazwa: wynik jednostka (zakres)” i „nazwa nad wynikiem”) są sprawdzane na prawdziwym wyniku silnika OCR z typowymi pomyłkami (np. „ulU/ml”, „25-0H”, „Sód” odczytane jako „pos”). Wszystkie próbki są zmyślone.
- Gdy OCR przekręci nazwę badania, aplikacja zgaduje parametr po jednostce i zakresie odniesienia (np. mmol/l i 136–145 to sód), ale oznacza to ostrzeżeniem i domyślnie odznacza wynik do sprawdzenia. Poprawiane są też typowe pomyłki w jednostkach (mmo1/l, mg/d1, mmol/I).
- **Przeprojektowany interfejs:** czytelny górny pasek z ikoną zasad, komunikaty (snackbar) w kolorach aplikacji (wcześniej w ciemnym motywie tekst był niewidoczny na jasnym tle), przyciski w trzech stylach (główny, tonalny, kontur), przełączane pigułki zamiast długich list pól wyboru, zaokrąglone karty.
- **Raport:** okres wybierany jednym ruchem (7, 14, 30 dni, wszystko lub własny zakres) i dwie zakładki „Dla lekarza” oraz „Dla AI” zamiast jednej długiej strony.
- **Ustawienia:** strona główna z grupami (Plan, Badania, Aplikacja) i podstrony z podsumowaniem na każdym wierszu (Leki, Pory dnia, Kontrole, Parametry badań, Ogólne, Przypomnienia, Kopie zapasowe, O aplikacji), z przyciskiem wstecz.
- Leki: wybór daty ikoną kalendarza zamiast szerokiego pola. Badania: przyciski „Skanuj wyniki” i „Dodaj ręcznie” na górze. Jednostka wody („1 l”) nie jest już w czcionce, w której „l” wygląda jak „1”.
- Rozmiar APK: tylko architektury arm64-v8a i armeabi-v7a (telefony), bez x86. Przed zawężeniem plik miał 51 MB, głównie przez natywne biblioteki OCR.
- Manifest jawnie usuwa uprawnienie INTERNET, gdyby dopisała je jakaś biblioteka.
- Zrzuty ekranów w CI w wersji z kilkoma „plasterkami” przewijanych ekranów w czytelnej rozdzielczości, także ekran wyboru źródła i sprawdzania skanu.

## 0.3.0-preview

Aplikacja napisana od nowa jako **natywna aplikacja na Androida** (Kotlin i Jetpack Compose). Capacitor i wersja webowa zostały usunięte.

- **Nowy identyfikator aplikacji** `pl.asystent.leki`: można ją zainstalować obok wersji 0.2 (Capacitor), więc dane da się bezpiecznie przenieść przez kopię zapasową, bez odinstalowywania starej.
- **Pełna zgodność z dotychczasową aplikacją:** te same funkcje (leki, pory dnia, zmiany dawkowania z historią, pominięte dawki, stoper po dawce, woda, ciśnienie, badania, kontrole, raport dla lekarza, raport dla AI, przypomnienia, kopie zapasowe) i ten sam format kopii. Kopie JSON i zaszyfrowane z poprzednich wersji wczytują się bez zmian.
- **Logika w osobnym module `core`** (czysty Kotlin) z 27 testami jednostkowymi. Raporty (dla lekarza i dla AI) są sprawdzane test po teście z wynikami poprzedniej wersji: wychodzą identyczne znak w znak. Testowane są też wczytywanie starych kopii, szyfrowanie zgodne z poprzednią wersją, przypomnienia i operacje na danych.
- **Brak uprawnienia INTERNET.** Aplikacja nie ma technicznej możliwości łączenia się z siecią. Dane nie są wysyłane do chmury (kopia zapasowa Androida wyłączona), a rozpoznawanie tekstu (OCR) w planach działa na urządzeniu.
- Przypomnienia przez alarmy systemowe (przeżywają restart telefonu i aktualizację), z kontrolą zgody na powiadomienia i na dokładne alarmy.
- Raport dla lekarza: podgląd i druk lub zapis PDF z menu Androida. Raport dla AI: kopiowanie i udostępnianie jako plik `.md`.
- Zapis kopii przez systemowy wybór pliku i „Udostępnij”; wczytywanie z pliku (kopia, kopia zaszyfrowana, plik z wynikami badań).
- Dane zapisywane atomowo (plik tymczasowy i zamiana); uszkodzony plik jest odkładany obok, a aplikacja pokazuje komunikat zamiast po cichu tracić dane.
- Wymaga Androida 8.0 lub nowszego (wcześniej 6.0).
- Testy renderowania ekranów (Paparazzi): zrzuty widoków Leki, Ciśnienie, Badania, Raport i Ustawienia (także w trybie ciemnym i na pustych danych) trafiają przy każdym buildzie do wydania „zrzuty-ekranow”, żeby sprawdzać układ bez telefonu.
- Workflow: testy `core`, budowanie przez Gradle, wydanie w Releases po każdym wypchnięciu (`v<wersja>`), opcjonalny stały klucz podpisu z sekretu `DEBUG_KEYSTORE_BASE64`.

## 0.2.0-preview

- **Ikona aplikacji:** własna ikona (kapsułka na zielonym tle), adaptacyjna i klasyczna, ekran startowy w kolorze aplikacji oraz monochromatyczna ikona powiadomień. Rysunek w `assets/*.svg`, pliki PNG w `native/res`.
- **Raport dla AI** (zakładka Raport): tekst w Markdown z gotowym poleceniem dla modelu (interakcje lek–lek, interakcje z jedzeniem, dobór pór dnia i odstępów, duplikaty i dawki, powiązania z badaniami i ciśnieniem, systematyczność, pytania do lekarza) oraz danymi: leki i harmonogram dnia, zmiany dawkowania, zgodność z planem z godzinami przyjęcia, ciśnienie, wyniki badań, kontrole, notatki. Wybór sekcji, pole na kontekst medyczny (wiek, choroby, alergie), imię domyślnie pominięte. Kopiowanie do schowka, zapis pliku `.md` i podgląd.
- Nowe ustawienia `settings.ai` w kopii zapasowej (starsze kopie wczytują się z wartościami domyślnymi).
- `npm run check` sprawdza też zgodność numeru wersji (`package.json` i `APP_VERSION`) i obecność wpisu w CHANGELOG.
- Workflow sam publikuje APK w zakładce Releases (wydanie testowe `v<wersja>`, odświeżane przy każdym wypchnięciu). Wcześniej wydanie powstawało tylko po ręcznym tagu, więc Releases było puste.
- Dodano `CLAUDE.md` z zasadami pracy (m.in. aktualizacja README przy każdej zmianie).

## 0.1.0-preview

Pierwsza publiczna wersja, aplikacja startuje pusta.

- Usunięto wszystkie dane osobowe i domyślne dane medyczne z kodu (imię i nazwisko, leki, zasady, kontrole, wyniki, daty).
- Usunięto jednorazowe migracje ze starych wersji i podpowiedź zmiany konkretnego leku.
- Usunięto synchronizację z własnym serwerem (nie działała w wersji na Androida i wymagała osobnego skryptu).
- Fonty Geist i ikony Phosphor są teraz wbudowane (wcześniej pobierane z Google Fonts i unpkg), więc aplikacja działa bez internetu i niczego nie ujawnia stronom trzecim.
- Kod podzielony na `index.html`, `css/app.css` i `js/app.js`, dodana polityka CSP.
- Przypomnienia: aplikacja wykrywa brak zgody na powiadomienia (np. po wczytaniu kopii na nowym telefonie) i pokazuje komunikat.
- Naprawiono dodawanie wyniku badania, gdy lista parametrów jest pusta lub wskazany parametr już nie istnieje.
- Ekran startowy z pustą listą leków otwiera od razu formularz nowego leku.
- Neutralne płciowo teksty (powody pominięcia dawki).
- Workflow: `npm ci`, kontrola składni, nazwa pliku z wersją, suma SHA-256, wydanie po tagu `v*`, opcjonalny stały klucz podpisu.
- Numer wersji aplikacji (`versionName`, `versionCode`) jest ustawiany automatycznie.
