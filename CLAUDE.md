# Zasady pracy nad projektem

- **Przy każdej zmianie aktualizuj dokumentację:** `README.md` (funkcje, struktura, ograniczenia, instrukcje) oraz wpis w `CHANGELOG.md`. Zmiana bez zaktualizowanego README jest niedokończona.
- Numer wersji jest w `gradle.properties` (`appVersionName`). `./gradlew checkChangelog` pilnuje, żeby CHANGELOG miał wpis `## <wersja>`; workflow uruchamia to przy każdym buildzie.
- Repozytorium nie może zawierać danych osobowych ani zdrowotnych (imiona, leki, wyniki, daty z prawdziwego życia). Dane testowe i przykłady mają być zmyślone i neutralne.
- Aplikacja nie ma uprawnienia INTERNET i nie łączy się z siecią. Nie dodawaj zależności ani funkcji wymagających internetu (analityka, CDN, zdalne modele).
- Logika (model, harmonogram, statystyki, raporty, kopie zapasowe, kryptografia) leży w module `core` bez zależności od Androida i musi mieć testy w `core/src/test`. Interfejs (Compose) jest w module `app`.
- Format kopii zapasowej (wersja 3) musi pozostać wczytywalny, także pliki z poprzednich wersji (`core/src/test/resources/fixtures`). Nowe pola dodawaj z wartościami domyślnymi w `Backup.normalize()`.
- Teksty w interfejsie po polsku, neutralne płciowo.
- Przed wypchnięciem uruchom lokalnie testy modułu `core` (`./gradlew :core:test`, gdy jest dostępny SDK, albo osobny projekt z samym `core`). Moduł `app` buduje CI.

# Stan projektu (aktualizuj przy większych zmianach)

- **Narzędzia (0.28, etap 0b):** AGP 9.5.3 z wbudowanym Kotlinem (nie dodawaj wtyczki `org.jetbrains.kotlin.android`), Gradle 9.9.4 (wrapper), Kotlin 2.4.21, `compileSdk { version = release(37) { minorApiLevel = 1 } }`, targetSdk 35, Compose BOM 2026.12.00 (UI 1.13, Material 3 1.5), core 1.20, lifecycle 2.11, Paparazzi 2.0.0-alpha06. CI instaluje jawnie `platforms;android-37.1` i `build-tools;37.0.0`. Przed podniesieniem wersji biblioteki sprawdź `minCompileSdk` i `minAndroidGradlePluginVersion` w `aar-metadata.properties`. Lokalnie można zbudować `app` z SDK w scratchpadzie (`sdkmanager "platforms;android-37.1" "build-tools;37.0.0"`) i `./gradlew`; Maven Central bywa ograniczany (429), wtedy pomaga lustro w skrypcie startowym Gradle poza repo. targetSdk 36 (Android 16) to osobny krok z testami na telefonie.
- **Wersja:** `appVersionName` w `gradle.properties` (obecnie 0.38.x-preview). Gałąź domyślna to `ccr-f03160aa-sp7qz7` (do niej idą PR; nie pushujemy na nią bezpośrednio). Praca z modułem Cykl jest na `cykl-modul` (PR #1), nowe zmiany na gałęziach `feat/...` i `fix/...`. Każde wypchnięcie buduje APK w CI, więc **łącz zmiany w jeden push** i nie wypychaj „na próbę”.
- **Wydania:** wydanie testowe (prerelease `v<wersja>-b<numer>`) powstaje tylko z gałęzi domyślnej, z tagu `v*` albo po ręcznym uruchomieniu workflow z zaznaczonym „Opublikuj wydanie testowe” (Actions → Zbuduj APK → Run workflow), np. do testów na telefonie z gałęzi roboczej. CI zostawia 5 ostatnich wydań `-b<numer>` i usuwa osierocone tagi `-b<numer>`. Z sesji Claude Code nie da się usuwać wydań ani tagów (proxy zwraca 403): nie próbuj obchodzić tego innymi poświadczeniami.
- **Zgłoszenie do GitHub Support** o usunięcie osieroconych commitów z wcześniejszego wycieku danych (SHA: 203fbf5, 300c5b5, 7958c07, 1324bd5, c5836e4, 8392920, 55a7cf0, b450ad2) wysyła właściciel konta; do tego czasu commity są osiągalne po SHA. Historia gałęzi `cykl-modul` została przepisana (squash), więc nie cofaj się do tych commitów.

## Numeracja i wydania: zasady stałe (błędy już się zdarzyły, nie powtarzać)

Obtainium proponuje **najnowsze wydanie po dacie** i Android odrzuca instalację na niższy `versionCode` („Nie można zainstalować starszej wersji”). `versionCode` = `(major*10000 + minor*100 + patch)*1000 + (przebieg CI % 1000)`.

1. **Nigdy nie uruchamiaj „Run workflow” (`workflow_dispatch`) na gałęzi domyślnej**, także tylko po to, by użyć `delete_tag`: job `release` publikuje tam wydanie zawsze. Akcje pomocnicze (`delete_tag`) uruchamiaj z gałęzi roboczej. (Tak powstało b125 po usunięciu b124.)
2. **Każde scalenie do gałęzi domyślnej tworzy wydanie** z wersją gałęzi domyślnej. Zanim scalisz PR lub uruchomisz cokolwiek na domyślnej, porównaj jej wersję z najwyższą opublikowaną (`gh api repos/<o>/<r>/releases`). Wersja na gałęzi domyślnej nie może być niższa niż opublikowane wydania: najpierw scal domyślną do gałęzi z wyższą wersją albo podbij wersję.
3. **Nową gałąź roboczą zakładaj z aktualnej domyślnej** (po scaleniu innych PR) i **od razu podnoś wersję** powyżej najwyższej opublikowanej; przed `workflow_dispatch` z gałęzi scal do niej gałąź domyślną (inaczej brakuje wzoru numeru i powstaje `versionCode` rzędu 100).
4. **Po każdej akcji w Actions i każdym scaleniu sprawdź listę wydań** (nazwa, `versionCode`, data). Jeśli powstało wydanie z niższym `versionCode` niż to, które użytkownik ma zainstalowane, usuń je od razu (`delete_tag` z gałęzi roboczej) i napisz o tym.
5. CI ma zabezpieczenia: kontrola `versionCode` i `versionName` w gotowym APK oraz **strażnik publikacji** (od 0.15.4: wydanie o `versionCode` niższym od najwyższego opublikowanego nie jest publikowane, a job `release` kończy się błędem). Strażnik nie zastępuje powyższych zasad.
6. Przed ogłoszeniem wydania do testu podaj użytkownikowi tag i `versionCode` oraz sprawdź, że jest wyższy niż poprzednie.

## Co jest zrobione (nie wymaga ponownej pracy)

- Leki, pory dnia, odhaczanie, zapas, przypomnienia (także dla wielu osób), raport dla lekarza i tekst dla AI, badania z odczytem OCR, EKG z zegarka (PDF wektorowy lub obraz), ciśnienie z wykresami, kopie zapasowe (JSON, szyfrowane hasłem, automatyczne do folderu), blokada aplikacji, widżet ciśnienia.
- **Ciśnieniomierz Braun ExactFit 5 Connect (BUA6350, BLE offline, 0.18):** parser, `WriteBlocklist` (twardy zakaz zapisu do resetu/OAD/kasowania pamięci/zdalnego pomiaru), deduplikacja po `originKey` i powiązanie z dawkami ±60 min (`core/.../BpBle.kt`, `BpImport.kt`, `BpMedLink.kt`, `Med.bpRelated`); warstwa Android BLE + FGS `connectedDevice` (`app/.../bp/*`, `BpDeviceSheet.kt`); CSV/PDF/AI z sygnalizacją nieregularnego rytmu (bez MAP/rawHex).
- **Wygląd (0.18):** paleta **Kobalt i Łupek** (jasny `#1E4DB7` / ciemny `#8AB4FF`, bez zieleni Sage, WCAG AA), motyw **Systemowy / Jasny / Ciemny**.
- **Kilka osób** (do 8): osobne dane, wspólny motyw i blokada; kopia całości lub wybranych osób; dopisywanie osób z pliku (`Backup.selectForExport`, `Backup.uniqueName`, `Store.addProfilesFrom`).
- **Moduły aplikacji per osoba:** Ciśnienie, Badania (z EKG) i Cykl można ukryć (`Settings.bpOn/labsOn/cyklOn`); ukryty moduł nie wchodzi do raportów (`effectiveRp/effectiveAi`), dane zostają w kopii. Leki i Raport są zawsze.
- **Sekcja Cykl (natywna od 0.34, etap 3b, makieta B „Fala”):** obliczenia w `core` (`CyModel.kt` wpisy, zapis i edycja; `CyPredict.kt`; `CyHealth.kt` FIGO i STRAW+10; `CyAnalysis.kt`; `CyText.kt` teksty i dane krzywej), ekrany `ui/CyklScreen.kt` (menu, Dziś, `CyEditor` zapisuje zawsze do osoby z ekranu), `CyklWave.kt` (krzywa, `pickAlong`), `CyklCalendar.kt` (miesiąc, arkusz dnia), `CyklCharts.kt`, `CyklData.kt` (`CyklFileTools` wspólne z Ustawieniami). Wzorzec obliczeń to dawny moduł TypeScript w `cykl/` (`npm test`; `node parity.mjs` tworzy `cykl-parity.json` dla `CyParityTest`; CI pilnuje zgodności); po potwierdzeniu właściciela na telefonie można go usunąć i zostawić sam plik danych. Raport z wykresami: `Cykl.kt`/`CyklReport.kt`. Okno płodne z prawdopodobieństwa (≥50% „wysokie ryzyko”, 20–50% „możliwe”) i metody kalendarzowej (od 6 cykli), pasma wieku do 50+ i powyżej, tryby prognoz (zwykły, antykoncepcja hormonalna, ciąża/karmienie), FIGO/STRAW+10.
- **Badania opisowe i obrazowe** (`core/.../Studies.kt`, `docs/plan-badania-opisowe.md`): opis, wnioski i zdjęcia (JPEG w base64 w stanie osoby, z limitami); wybór do raportów (`StudySelection`), do tekstu dla AI trafia sam tekst oczyszczony z numerów PESEL (`Studies.stripIdentifiers`). Prawdziwych wyników, opisów i zdjęć badań nie wkleja się do repo ani testów (dane testowe tylko zmyślone).
- **Tętno z zegarka (0.20):** odczyt z Health Connect na żądanie (`app/.../health/HealthHr.kt`, karta `HeartRateCard`, ekran `HealthPrivacyActivity`), dzienne podsumowania w `core/.../HeartRate.kt` (`AppState.hr`, kopia: pole `hr`) i `Vitals.kt` (saturacja, HRV, oddech; `AppState.vitals`, pole `vitals`); opis względem zakresów ze źródłami i własnej średniej oraz wykresy w `WatchAnalysis.kt` (0.21, zakresy w `WatchRefs` zmieniać tylko ze źródłem i testem); doba z surowych odczytów (niezapisywanych), zdarzenia i korelacja w `WatchTimeline.kt`, wspólny wykres `ui/ZoomChart.kt` dla zegarka i ciśnienia (od 0.22, wygląd z 0.33; okno, podziałka, poziomy, krzywa monotoniczna w `core/.../ChartMath.kt`, dane ciśnienia i dawki w `BpChart.kt`). Biblioteka `connect-client` 1.1.0 (od 0.27, compileSdk 36). Tylko odczyt, bez pracy w tle.
- **Odstęp QT z EKG (0.24, orientacyjnie):** `core/.../EcgQt.kt` (szablon, metoda stycznej, bramka jakości, progi 450/500 ms i wzrost o 60 ms ze źródłami, opisy dla laika), ręczne znaczniki `Ecg.qtOnMs/qtEndMs` (kopia: `qtOn`, `qtEnd`), bez pomiaru przy wzorcu nieregularnym (`afPattern`, 0.25.2), historia QTc przez `EcgQt.QtHistory` (raz na listę zapisów), karta `ui/EcgQtUi.kt`, raporty (lekarz z rysunkiem uderzenia, AI, CSV). Prawdziwych zapisów EKG użytkownika nie wkładać do repo ani testów (testy syntetyczne w `EcgQtTest`).
- **Widok poziomy (0.25) i nawigacja (0.29):** pasek `GlassNav` (od 0.31, `ui/Glass.kt`) pływa nad treścią: pionowo na dole, przy szerokości > wysokości i ≥ 600 dp oraz od 840 dp z boku; ekrany zostawiają mu miejsce przez `LocalBarPadding` i `LocalRailPadding`; przy wysokości < 480 dp niższy nagłówek; zrzuty `szkielet-*` w `ScreenshotTest`. Przewidywany gest Wstecz w `FullScreenBody` (`PredictiveBackHandler`, `enableOnBackInvokedCallback`), ekran startowy `Theme.Leki.Starting` (core-splashscreen), kolory z tapety `Settings.dynamicColor` (`paletteFrom` w `Theme.kt`, raporty zawsze Kobalt); wykres ma pełny ekran (`ChartFullScreen` w `OverlayHost`, ukryte paski systemowe). Ikony tylko przez `scripts/gen-icons.js`.
- **Terminy, druk i AI (0.26):** `Med.expires`/`Med.rxUntil` i `Settings.expiryWarnDays` z przypomnieniem `REMINDER_EXPIRY` (`core/.../Expiry.kt`), prognoza zapasu leków doraźnych z zużycia (`Stock.kt`), osobny kanał powiadomień dla spraw „porządkowych” (`isHousekeepingReminder`), raporty czytelne bez koloru i tryb `Settings.printBw` (klasa `bw` w `DoctorReport.document`), „Najważniejsze liczby” i „Wnioski i plan” w tekście dla AI (`AiFacts.kt`). Propozycja nowego wyglądu i bibliotek: `docs/plan-wyglad.md` (do decyzji, etapami).
- **Ekran Leki i aktualizacja (0.30, etap 2a):** karta „Do załatwienia” (`core/.../Todo.kt`, `TodoCard`), przesuwanie dawek w `DoseRow` (`SwipeToDismissBox`: funkcja `onDismiss` musi być stała przez `remember`, bo biblioteka wywołuje ją ponownie po zmianie funkcji i dawka odhaczyłaby się i cofnęła), haptyka, ruch Expressive. Aktualizacja w „O aplikacji” (`AppUpdate.kt`, `UpdateCard`): tylko otwiera Obtainium albo stronę wydań, bez INTERNET.
- **Łuk dnia i szkło (0.31, etap 2b-1, makieta wariant A):** `core/.../DayArc.kt` (położenia pór, stany, zdanie), `ui/DayHero.kt` (łuk, przesunięcie zmienia dzień), oś czasu w `MedsScreen.kt` (`TimelineRow`, `SlotCard`, `ClosedSlot`), `Modifier.glass` z biblioteką Haze (rozmycie od Androida 12, niżej tło prawie kryjące). Pod dawkami, wynikami i ostrzeżeniami nie dawać szkła. WebView nie może być w `hazeSource` ani w innej warstwie nagrywanej (od 0.31 do 0.32.0 strona migotała i traciła menu); od 0.34 aplikacja nie ma ekranu z WebView (zostaje tylko druk raportu).
- **Arkusz, edytor i czcionka (0.32, etap 2b-2):** `GlassSheet` (przez `OverlayHost`, `OverlayKind.Sheet`, rozmywa `LocalScreenHaze`; `close(potem)` wykonuje czynność raz, po animacji), `HeroEditor` (rośnie z położenia karty `origin`, własne przekształcenie warstwy zamiast `SharedTransitionLayout`), `LocalStillOpen` zatrzymuje animację na zrzutach. Czcionka Inter: w pakiecie `ui` i `MainActivity` używaj `pl.asystent.leki.ui.Text` (nie importuj `androidx.compose.material3.Text`), a do rysowania na `Canvas` `ChartFont.apply`; plik tworzy `scripts/gen-font.py`.
- **Wykresy z celownikiem (0.33, etap 3, makieta wariant A):** `ui/ZoomChart.kt` (zawsze na kobaltowym tle; `ChartSpec` = dane i teksty, `ChartView` = okno i celownik, wspólne z pełnym ekranem `ChartFullScreen`), `ui/ChartHero.kt` (pole z wartością, wykresem i `GlassRanges`), dymek `ChartTip` z `core`; jeden palec = celownik, dwa = przybliżanie i przesuwanie; wyróżnienie punktu zawsze pustym kółkiem. Ekrany Leki i Ciśnienie (`heroTab` w `MainActivity`) mają kobaltowy nagłówek i same prowadzą pole pod paskiem bocznym (`heroBeside`). `WatchScreen` to jedna strona (`WatchDayView`, `WatchTrend`, `VitalCards`).
- **Widżety (0.35, etap 4, makieta wariant A):** treść i chwile odświeżania w `core/.../Widgets.kt` (bez odliczania minut, przycisk od `LEAD_MIN` przed porą), `app/.../widget/`: `WidgetHost` składa widok przez `GlanceAppWidget.compose` i sam woła `updateAppWidget` (bez sesji Glance i WorkManagera, usuniętych w manifeście: nie używaj `update()`, `GlanceAppWidgetReceiver` ani `actionRunCallback`), kompozycja w wątku głównym, a na `refresh().join()` nie wolno tam czekać; `WidgetPrefs` trzyma tylko identyfikatory. Obrazki są białe i dostają kolor przez `ColorFilter.tint` (jasny/ciemny); kształt z samą obwódką musi mieć jawne przezroczyste `solid`. Nazwa odbiornika `.BpWidget` musi zostać. Odhaczanie poza aplikacją tylko przez `DoseActions`.
- **Ustawienia → Wygląd (0.36, makieta A):** palety, kontrast i granice szkła w `core/.../Look.kt` (`Accent`, `Look.colors`, `Look.maxClear`, `Look.alpha`; `LookTest` sprawdza kontrast w całym zakresie, więc nowy kolor dodawaj tylko tam i bez bursztynu, czerwieni i zieleni Sage), w `app` `paletteOf`, `LocalGlass`, ekran `ui/LookScreen.kt`. `Modifier.glass` dostaje krycie dla szkła domyślnego i sam je skaluje; tekst drugiego planu na szkle to `glassInk2`, a tam, gdzie jest go dużo, podaj `floor`. Wygląd jest wspólny dla osób: kopiuj go przez `Settings.withLookOf`, nie pojedynczymi polami.
- **Raport w skrócie (0.37, etap 5, makieta A):** `DoctorReport.build` = strona „w skrócie” (`ReportSummary.kt`, musi mieścić się na jednej A4: wysokość szacuje `medsFit`) + układ oszczędny (`ReportCompact.kt`) albo pełny (`DoctorReport.html`, wzorzec `ParityTest`); ustawienia `ReportParts.summary/compact`. Strona podaje fakty, bez ocen. Po zmianie układu wydrukuj przykłady do PDF i policz strony. Ekran: `ui/ReportScreen.kt`, pole z miniaturami `ui/ReportHero.kt` (rysowane na `Canvas`, nie WebView, bo leżą pod szkłem).
- **Koniec zapasu, godzina z planu i komunikaty (0.38):** `Med.stopEmpty` (wybór w edytorze, domyślnie wyłączony: błędna liczba sztuk nie może sama ukryć leku) i `Med.emptyOn` ustawia `syncEmptied()` po każdej zmianie dnia; koniec leku czytaj przez `Med.lastDay`, nie `end`. „O czasie” = `onTime` w `toggleDose`/`markSlot`, próg `offerOnTime` (15 min). Komunikaty tylko przez `LocalNotice`/`NoticeData` (`ui/Notice.kt`), okna przez `LekiDialog` (`ui/Dialogs.kt`), usuwanie w wierszu listy przez `DeleteIcon`; nie używaj `Snackbar` ani `AlertDialog` z Material wprost.
- **Wygląd, kolejne etapy (zasada właściciela):** w etapach 2b, 3, 4 i 5 najpierw makiety do akceptacji, dopiero potem kod; najnowsze biblioteki Compose/Jetpack, efektowny wygląd ze szkłem (Haze). Szczegóły i granice w `docs/plan-wyglad.md`.
- **Ostrzeżenia bezpieczeństwa:** ciśnienie ≥180/110 i bardzo niskie, EKG słabej jakości bez oceny rytmu, wskazówki o 112, zastrzeżenia „nie antykoncepcja, nie diagnoza”.
- **Prywatność:** brak INTERNET (sprawdzane w CI), `allowBackup=false`, wpisy intymne (stosunek, zabezpieczenie, solo) tylko w dzienniku i kopii, a w raportach tylko na wyraźne życzenie (solo nigdy).

## Czego nie ruszać bez ważnego powodu (i bez testów)

- Format kopii v3 i `Backup.normalize()` (nowe pola tylko z wartościami domyślnymi, zapisywane tylko gdy różne od domyślnych); fixtures w `core/src/test/resources/fixtures` i `ParityTest` (zgodność z poprzednią wersją JS: zmiana tekstu raportu często wymaga świadomej zmiany fixtures).
- Format dziennika cyklu: `entries`/`cycles`/`settings`, typy wpisów (`period_start`, `sex`, `him`, `masturb` itd.); nieznane wpisy i ustawienia muszą przetrwać zapis (`CyTextTest`).
- Reguły prognozy i oceny cyklu zmieniaj tylko ze źródłem i testem; `CyParityTest` ma pozostać zielony (celowa zmiana wymaga też zmiany w `cykl/src` i nowego `parity.mjs`).
- Odhaczenia dawek (`DayRec.taken`) poza planem dnia czytaj przez `plannedTaken`/`isPlannedDose` (`Schedule.kt`): po zmianie pory w zapisie mogą zostać wpisy starej pory. Zmiana pór w `saveMed` przenosi odhaczenia (`moveMarksToNewSlots`), a `deleteSlot` zostawia dawki w starych zmianach dawkowania (zapas i wykresy wstecz bez zmian); testy w `SlotChangeTest`.
- Kryptografia (`Crypto.kt`: PBKDF2-HMAC-SHA256 600 000 iteracji, AES-GCM) i zapis atomowy w `Store`.
- Progi i teksty medyczne (ciśnienie 135/85 i 180/110, FIGO, STRAW+10, okno płodne, EKG, QTc 450/500 ms i wzrost o 60 ms): zmieniaj tylko ze źródłem i testem; nie dodawaj diagnoz ani zaleceń leczenia.
- Pliki w `przyklady/` generuje test `SampleDataTest` (nie edytuj ręcznie; odtwarzanie: `WRITE_SAMPLES=1 ./gradlew :core:test --tests '*SampleDataTest*'`); README ma początek ze zrzutami (z wydania `zrzuty-ekranow`) i opisem plików, więc zmieniając nazwy testów zrzutów, popraw linki.
- Dane w testach i przykładach tylko zmyślone (np. „Jan Testowy”, „Lek A”, daty 2030–2031 w Cyklu). Nigdy nie wklejaj prawdziwych plików użytkownika ani ich fragmentów do repo, testów, README ani wiadomości commitów.

## Co wymaga testów na telefonie (CI i JVM tego nie sprawdzą)

Pełna lista jest w README, sekcja „Do sprawdzenia na telefonie”. Najważniejsze: powiadomienia i alarmy (Realme/Oppo/Xiaomi, Doze), widżet i skrót ciśnienia przy ukrytym module, sekcja Cykl (celownik, zapis dnia, klawiatura, motyw jasny i ciemny, duża czcionka), odczyt EKG i wyników z prawdziwych plików, TalkBack, kopie i wczytanie na drugim telefonie, aktualizacja na wierzch (Obtainium, stały klucz podpisu).

## Znane, niewprowadzone (backlog; szczegóły w CHANGELOG 0.14.3)

Leki doraźne („w razie potrzeby”), kontrast obramowań kontrolek i nazwy pól dla TalkBack, błędy OCR badań (liczba w nazwie badania, kilka zakresów w wierszu), kontrola jednostek przy imporcie wyników z pliku, wykrywanie przedwczesnych uderzeń i szum w EKG, ukrywanie pojedynczych wpisów solo, synchronizacja między telefonami (tylko koncepcja w README).

## Jak pracować (praktyczne)

- Testy `core`: osobny projekt Gradle z samym `core` (poza repo) albo `./gradlew :core:test`; cisza w wyniku = sukces. **Nie kopiuj takiego projektu poleceniem `cp -r`, gdy `core` w nim jest dowiązaniem do repo** (usunięcie plików w kopii kasuje prawdziwe pliki). Wzorzec Cyklu: `cd cykl && npm test && node parity.mjs` (Node ≥ 22.18).
- Kolejność przed wypchnięciem: testy `core`, `npm test` (gdy zmieniono `cykl/`), README i CHANGELOG (wpis `## <wersja>` zgodny z `gradle.properties`), commit, jeden push, sprawdzenie CI i wydania.
- Moduł `app` nie kompiluje się lokalnie bez SDK: czytaj Kotlin ostrożnie (importy, nazwy ikon w `Ph`, smart-cast, lokalne `@Composable`), a o wyniku decyduje CI.
- Podagenci (recenzje, testy) mają być tylko do odczytu repozytorium; własne skrypty i projekty trzymaj poza repo (scratchpad).

## Współpraca z Nexus (reviewer)

- Nie pushuj na gałąź domyślną. Każda zmiana: nowa gałąź `feat/...` lub `fix/...` + PR do domyślnej.
- W opisie PR: co zmieniono, jak testowano (`./gradlew :core:test`), ryzyka.
- Review robi Nexus komentarzami w PR, każdy zaczyna się od `[Nexus]`, z priorytetem P0/P1/P2.
- Przed kolejną pracą nad PR przeczytaj uwagi: `gh pr view <nr> --comments` (w sesjach w chmurze REST, patrz niżej).
- Popraw wszystkie P0 i P1, na każdą uwagę odpowiedz w PR (`gh pr comment`): "Poprawione w <commit>" albo uzasadnienie, czemu nie.
- Nie merguj sam. Merge dopiero po komentarzu `[Nexus] APPROVE` i decyzji Jack4B.
- Jeśli Nexus zrobi commit na gałęzi PR, zrób `git pull` przed dalszą pracą.

Uwagi praktyczne (dopisane przy wdrożeniu tej zasady): w sesjach Claude Code w chmurze `gh pr ...` używa GraphQL, które jest tam zablokowane. Odpowiednik przez REST: `gh api repos/<właściciel>/<repo>/pulls/<nr>/comments` (uwagi do linii), `.../issues/<nr>/comments` (komentarze ogólne i odpowiedzi: `gh api -X POST .../issues/<nr>/comments -f body=...`) albo narzędzia GitHub MCP. Domyślna gałąź tego repozytorium to na razie `ccr-f03160aa-sp7qz7` (0.10.2); aktualna praca jest na `cykl-modul`, więc PR z niej jest pierwszym wdrożeniem tej zasady. Nowe zmiany po scaleniu: nowe gałęzie `feat/...` i `fix/...`. Każde wypchnięcie nadal buduje APK w CI, więc łącz poprawki z uwag w jeden push.

### Otwarte uwagi z review (P2 i testy)

- `state.json` z danymi zdrowotnymi jest jawnym JSON w `filesDir` (`Store.kt`). Blokada biometryczna zasłania tylko UI. Rozważyć szyfrowanie kluczem z Android Keystore z migracją.
- `Store` (po PR #1, wiele osób, `AtomicFile`): uszkodzony plik trafia do `*.uszkodzony.json` i nie jest nadpisywany pustym stanem. Zostaje do sprawdzenia kopiowanie `.bak` i blokada zapisu do decyzji użytkownika.
- Ręczne `Thread {}` w `Reminders.kt` (receivery z `goAsync`, limit ok. 10 s) i w `AutoBackup.maybeRun` (PBKDF2 600 tys. iteracji). Przenieść AutoBackup do WorkManager.
- Brak R8/minifikacji w release (potrzebne przed Google Play, z regułami dla ML Kit i serialization). Brak AAB (`bundleRelease`).
- Job `zrzuty` w CI ma `contents: write` i nadpisuje wydanie `zrzuty-ekranow` przy każdym pushu. Lepiej publikować artefakt z `contents: read`.
- Mieszane JDK: `core` używa toolchain 21, `app` ma `jvmTarget 17`. Ujednolicić albo opisać.
- `abiFilters` bez x86_64: OCR (ML Kit) nie zadziała na emulatorze x86_64. Do testów dodać x86_64 w debug.
- Testy: `app` ma tylko zrzuty Paparazzi (`continue-on-error`). Brak testów `Store` (zapis atomowy, uszkodzony plik), `AutoBackup` (seal/open, rotacja), `Reminders.reschedule`, intencji SEND/VIEW. CI nie uruchamia `lint`.
- Gałąź domyślna ma nazwę wygenerowaną (`ccr-…`). Rozważyć zmianę na `main`. PR #1 (`cykl-modul`, 0.14.x) czeka na scalenie.
- Szyfrowanie danych (opcjonalne, eksperymentalne, 0.15): logika w `core/.../storage` (format, klucze, znacznik, migracja, `StorageReader`), integracja w `Store`, `StorageAndroid.kt` (Keystore, `AndroidFileOps`) i `ui/EncryptionUi.kt`; plan i zasady w `docs/plan-szyfrowanie.md`. Nie zmieniaj kolejności zapisu ani reguł kasowania bez testów przerwań w `core`; w logach nie wolno zapisywać treści danych. Nie loguj wyjątków z `Backup.parseState` ani innych parserów danych (komunikat może zawierać fragment danych): tylko nazwa klasy wyjątku.
- Logika magazynu osób jest w `core` (`Profiles`, `ProfilesTest`). Sam zapis na dysk (`AtomicFile`) zostaje w `Store` (`app`) bez testów na JVM; zadanie `fix/store-tests` może to uzupełnić (Robolectric albo atrapa `FileIo`).

## Tryb pracy (wydajność, tokeny, testy)

- Czytaj tylko potrzebne pliki. Najpierw `rg`/`grep` (np. `rg -n "fun parseState" core/src/main`), potem otwórz konkretny fragment. Nie czytaj `build/`, `.gradle/`, `app/src/test/snapshots/`, PNG z `res/mipmap-*`, `gradle-wrapper.jar` ani dużych fixtures w całości. `README.md` i `CHANGELOG.md` przeszukuj zamiast czytać od początku.
- Małe, skupione zmiany: jeden temat na PR. Edytuj diffem i nie przepisuj całych plików (szczególnie dużych ekranów w `app/.../ui/*Screen.kt` i `core/.../Backup.kt`).
- Pętla testów, od najszybszej:
  1. `./gradlew :core:test --tests 'pl.asystent.leki.core.<Klasa>Test' --offline` dla dotkniętej klasy.
  2. Pełne `./gradlew :core:test --offline` przed PR.
  3. `./gradlew :app:assembleDebug :app:lintDebug` tylko wtedy, gdy zmieniło się coś w `app/` (wymaga Android SDK; bez SDK uruchom `core` w osobnym projekcie albo zostaw to CI).
  Daemon Gradle zostaw włączony (bez `--no-daemon` lokalnie).
- Nowa logika trafia do `core` (czysty Kotlin) z testem w `core/src/test`. Przy błędach stosuj TDD: najpierw test, który pada, potem poprawka. `app` ma tylko UI i wywołania platformy.
- Bez nowych zależności bez uzasadnienia w opisie PR (co daje, rozmiar, licencja, brak sieci). Zależności dodawaj przez `gradle/libs.versions.toml`.
- Podsumowania mają być krótkie. Nie wklejaj całych logów, tylko linie z błędem (np. `FAILED`, `e: file.kt:LINIA`).
- Commity w formacie Conventional Commits: `fix(core): …`, `feat(app): …`, `ci: …`, `docs: …`, `test: …`.

**Definicja ukończenia (DoD):**
- [ ] `./gradlew :core:test` zielone, nowy kod w `core` ma test.
- [ ] Jeśli dotknięto `app/`: build i lint przechodzą (lokalnie albo w CI na gałęzi PR).
- [ ] `appVersionName` podbity, wpis `## <wersja>` w `CHANGELOG.md` (`./gradlew checkChangelog`), `README.md` zaktualizowany.
- [ ] Brak uprawnienia INTERNET, sekretów i prawdziwych danych zdrowotnych w repo.
- [ ] Kopie v3 i starsze fixtures nadal się wczytują.
- [ ] PR opisuje zmiany, testy i ryzyka. Gałąź `feat/`/`fix/`, bez samodzielnego scalania.
