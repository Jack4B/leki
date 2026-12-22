# Cykl v2

Dziennik cyklu w jednym pliku HTML. Bez zależności, bez sieci, dane tylko w przeglądarce.

    npm test        # build + 113 testów (node:test, TypeScript uruchamiany natywnie)
    npm run build   # dist/cykl.html

Wymaga Node >= 22.18 (natywne wykonywanie TypeScript).

## Układ
- src/dates.ts, model.ts, history.ts : daty, import/merge, edycja dnia, segmentacja cykli
- src/predict.ts : rozkład owulacji (splot rozkładów), szanse wg Wilcox 1995, LH (z kontrolą wiarygodności), spóźniony okres liczony od końca własnego zakresu, profile wiekowe (do 45, 46–50, powyżej 50), tryby prognoz (zwykły, antykoncepcja hormonalna, ciąża/karmienie)
- src/health.ts  : FIGO System 1, STRAW+10 zależne od wieku i trybu, trend Theil–Sen z testem Manna–Kendalla
- src/report.ts, analysis.ts : raporty, oś cykli, złożenie analizy
- src/views.ts, charts.ts : czyste renderery (testowalne bez DOM), bezpieczne szablony html``
- src/app.ts : obsługa zdarzeń, motyw, cofnij, swipe
- build.mjs : mały bundler (skleja moduły, zdejmuje typy, wkleja do szablonu)

Klucz localStorage `luna_db_v6` jest taki sam jak w poprzedniej wersji, więc dane przechodzą.

## Rola w aplikacji Asystent leków
Od wersji 0.34 aplikacja ma własne ekrany i obliczenia (`core/.../Cy*.kt`), a ta strona nie wchodzi do APK. Katalog zostaje jako wzorzec obliczeń: `node parity.mjs` tworzy `core/src/test/resources/fixtures/cykl-parity.json` (80 losowanych, wymyślonych dzienników z wynikami), a `CyParityTest` sprawdza, że Kotlin daje to samo. Po zmianie źródeł: `npm test`, potem `node parity.mjs` (CI pilnuje zgodności pliku).

Dane w testach są wymyślone. Nie dodawaj tu prawdziwych dzienników ani ich fragmentów (daty, długości cykli): to dane zdrowotne, a repozytorium ich nie przyjmuje.
