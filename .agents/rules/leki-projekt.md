---
trigger: always_on
description: "Stałe zasady projektu Asystent leków (Jack4B/leki): stos, moduły, prywatność, język, DoD."
---

# Asystent leków: zasady stałe

- **Stos:** Kotlin 2.0.21, AGP 8.7.3, Compose + Material 3 (BOM 2024.12.01), kotlinx-serialization 1.7.3, `minSdk 26`, `targetSdk/compileSdk 35`. Java 17 w `:app`, toolchain JVM 21 w `:core`.
- **Moduły:** tylko `:core` (czysty Kotlin, zero Androida, tu cała logika i testy) i `:app` (Compose, platforma Androida). Nie dodawaj modułów, Room, Hilt, Koin, Navigation Compose ani WorkManager.
- **Stan:** `AppState` (`core/.../Model.kt`), mutacje to czyste funkcje w `Actions.kt`, zapis przez `Store` (`app/.../Store.kt`): `store.update { it.xxx() }` (aktywna osoba) albo `store.updateProfile(id) { … }`.
- **Kopia JSON v3** musi wczytywać stare pliki i fixtures (`core/src/test/resources/fixtures`). Nowe pola: wartość domyślna w `Backup.normalize()`/odczycie, zapis tylko gdy różne od domyślnej. Nie zmieniaj wersji formatu.
- **Brak uprawnienia INTERNET** (CI sprawdza APK). Żadnej sieci, analityki, zdalnych bibliotek. Bluetooth jest lokalny.
- **Teksty UI po polsku, neutralne płciowo.** Aplikacja jest dziennikiem, nie wyrobem medycznym: nie stawiaj diagnoz. Progi użytkownika (domyślnie 135/85 i 90/60) i stałe ostrzeżenia ≥180/110 oraz <90/50 zostają bez zmian.
- **Dane w repo tylko zmyślone.** Żadnych prawdziwych pomiarów, dat, adresów MAC, numerów seryjnych, logów z urządzenia. Repo jest publiczne.
- **Edycje punktowe:** nie przepisuj w całości dużych plików (`BpScreen.kt`, `Backup.kt`). Zależności tylko przez `gradle/libs.versions.toml`, z uzasadnieniem (co daje, rozmiar, licencja, brak sieci).
- **Commity:** Conventional Commits (`feat(core): …`, `test: …`, `docs: …`). Małe commity, testy zielone przed każdym.
- **Git:** pracuj na gałęzi `feat/…`. **Nie pushuj na domyślną** `ccr-f03160aa-sp7qz7`. Push gałęzi roboczej, otwarcie PR i publikację wydania rób tylko w kamieniu M9, za każdym razem po „dalej” właściciela. Nie uruchamiaj „Zbuduj APK” na gałęzi domyślnej (zawsze publikuje wydanie). Z gałęzi `feat/` „Opublikuj wydanie testowe” tylko po „dalej” w M9. Każdy push buduje APK w CI, więc nie wypychaj „na próbę”.
- Pełne zasady repo: @[CLAUDE.md](../../CLAUDE.md)
