---
trigger: glob
globs: "app/**/*.kt, app/**/AndroidManifest.xml"
description: "Konwencje modułu :app: Compose, uprawnienia, platforma."
---

# Moduł :app

- UI: Compose + Material 3 (`ui/Theme.kt`, `ui/Components.kt`). Teksty po polsku, neutralne płciowo. Paleta: po kamieniu M-UX nowoczesna, **bez zieleni Sage**, wybrana przez właściciela (kontrast WCAG AA). Motyw Jasny / Ciemny / Systemowy (`ThemeMode`, już w Ustawieniach; etykietę „Auto” można zmienić na „Systemowy”). Nie wdrażaj wyglądu z makiet. Dynamic Color najwyżej opcjonalnie, domyślnie wyłączone.
- Zmiany w `BpScreen.kt` punktowe, parametry nowych argumentów z wartościami domyślnymi (test zrzutów `ScreenshotTest` wywołuje `BpScreen(state, store, …)`).
- Manifest: ma `INTERNET` z `tools:node="remove"`; nie ruszaj. Uprawnienia Bluetooth dokładnie wg `.agents/skills/android-ble-gatt`.
- Dane urządzenia (MAC, mapowanie slot→osoba) trzymaj w `SharedPreferences` (wzór: `AutoBackup`), nigdy w `AppState` ani w kopii JSON. `allowBackup=false` i `data_extraction_rules` już wyłączają kopie w chmurze.
- Przypomnienia i alarmy: `AlarmManager`, nie WorkManager.
- Brak lokalnego Android SDK = nie zgaduj: napisz kod ostrożnie (importy, smart-cast, wersje API) i zostaw wynik `assembleDebug` CI. Z SDK uruchom `./gradlew :app:assembleDebug :app:lintDebug`.
