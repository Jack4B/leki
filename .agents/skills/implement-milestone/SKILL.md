---
name: implement-milestone
description: "Procedura wdrażania jednego kamienia milowego integracji Braun BUA6350 w repo leki (test najpierw, mały commit, weryfikacja, raport). Użyj, gdy właściciel pisze /implement-milestone albo prosi o kolejny etap (M0–M9) z PROMPT-ANTIGRAVITY.md."
---

# Jeden kamień milowy

1. Przeczytaj w `docs/braun/PROMPT-ANTIGRAVITY.md` (jeśli jest w repo) sekcję bieżącego M oraz `docs/braun/STATUS-CLAUDE.md`. Użyj skilli `leki-codebase`, `braun-ble-protocol`, `android-ble-gatt`.
2. W trybie Planning napisz krótki plan: pliki do zmiany, testy do dopisania, ryzyka. Dla M0–M2 wystarczy lista; dla M3–M5 wskaż też scenariusze testów na telefonie. Dla **M-UX**: najpierw lista ustaleń (UI, UX, logika, nawigacja) i 2–3 palety bez zieleni — czekaj na wybór; nie odwzorowuj makiet. Dla **M9**: trzymaj się procedury wydania z promptu (PR do gałęzi domyślnej albo ręczne „Opublikuj wydanie testowe” z `feat/`, nigdy `workflow_dispatch` na domyślnej).
3. TDD w `:core`: najpierw test, który pada, potem kod. Dla `:app` najpierw sygnatury i testowalna logika w `:core`, potem cienka warstwa platformy.
4. Małe commity (Conventional Commits). Przed **każdym** commitem uruchom skill `verify-before-done` (co najmniej `:core:test`, przy zmianach w `app/` także `assembleDebug`, jeśli jest SDK).
5. Na końcu M: zaktualizuj `CHANGELOG.md` i `README.md` (jeśli zmiana widoczna), `git status` (bez `local.properties` i surowych logów z telefonu), `git diff --stat`.
6. Raport (po polsku, krótko): co zrobione, jakie testy (liczba, wynik), co niesprawdzone (np. wymaga telefonu), ryzyka, proponowany następny M. **Nie** pushuj, nie otwieraj PR i nie publikuj wydania, dopóki właściciel nie powie „dalej” (to jest kamień M9). Nie pushuj na gałąź domyślną.
