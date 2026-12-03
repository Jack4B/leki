---
name: verify-before-done
description: "Lista kontrolna przed commitem lub ogłoszeniem, że zadanie w repo leki jest skończone: testy core, build app, kontrola zakazów (INTERNET, reset/OAD, dane prywatne, MAP), CHANGELOG, wersja. Użyj przed każdym commitem i przed końcowym raportem."
---

# Weryfikacja przed „gotowe”

Nie pisz „działa”/„przechodzi”, dopóki nie uruchomisz poleceń poniżej i nie zobaczysz wyniku. Podaj w raporcie dokładny wynik (liczba testów, `BUILD SUCCESSFUL`).

## 1. Zawsze
```
./gradlew :core:test          # Windows: gradlew.bat :core:test ; wymaga JDK 21 (toolchain :core)
bash .agents/skills/verify-before-done/scripts/check-invariants.sh
```
Cisza i `BUILD SUCCESSFUL` = sukces. Przy porażce wklej tylko linie z błędem (`FAILED`, `e: plik.kt:LINIA`).

## 2. Gdy zmieniono `app/` albo manifest
```
./gradlew :app:assembleDebug :app:lintDebug
```
Wymaga Android SDK (`local.properties`: `sdk.dir=…`). Bez SDK napisz to wprost w raporcie i zostaw build CI; nie deklaruj, że kompiluje się.

## 3. Przed końcem etapu / PR
- [ ] `gradle.properties`: `appVersionName` wyższy niż ostatnio opublikowany (`0.17.0-preview`), `## <wersja>` w `CHANGELOG.md`, `./gradlew checkChangelog` OK.
- [ ] `README.md` zaktualizowany (funkcja, uprawnienia, ograniczenia, „Do sprawdzenia na telefonie”).
- [ ] Stare fixtures i kopie v3 się wczytują (`BackupTest`, `ParityTest` zielone).
- [ ] Brak `INTERNET`, brak prawdziwych danych zdrowotnych / MAC / seryjnych w śledzonych plikach (`check-invariants.sh`).
- [ ] `git status`: brak `local.properties` i surowych, niezsanityzowanych logów w indeksie. `docs/braun/` może być śledzone (po sanityzacji).
- [ ] Każda nowa funkcja w `core` ma test; test blokady zapisów (reset/OAD/kasowanie) istnieje i przechodzi.
- [ ] Nie pushowano na gałąź domyślną, nie uruchamiano workflow ręcznie.
