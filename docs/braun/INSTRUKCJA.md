# Instrukcja: Antigravity w repo `leki` (gałąź `feat/braun-bua6350`)

Materiały są już w repozytorium na gałęzi **`feat/braun-bua6350`**. Nie kopiujesz zipu. Prompt do wklejenia: **`docs/braun/PROMPT-ANTIGRAVITY.md`**. Skille i reguły: `.agents/` w korzeniu repo. Opcjonalna, nieobowiązująca lista uwag UX: `docs/ux/UX-UWAGI.md` (to nie są makiety do odwzorowania).

## Ważne: ten sam katalog co praca Claude’a

Claude (Opus) zostawił **lokalne, raczej niezacommitowane** zmiany w `:core` (`BraunBp.kt`, testy, model `Bp`, raport). Tej pracy nie ma na GitHubie. Antigravity musi otworzyć **ten sam folder**, w którym ta praca leży.

**Nie wykonuj** na brudnym drzewie: `git checkout`, `git pull`, `git reset --hard`, `git clean -fd`. Łatwo nadpisać parser i testy.

## Bezpieczna kolejność (skopiuj i wykonaj u siebie)

W katalogu repo, w którym widać zmiany Claude’a (`git status` powinien pokazać `BraunBp.kt` albo zmodyfikowany `Model.kt`):

```bash
cd /ścieżka/do/leki
git status
git branch --show-current
git diff --stat

# 1) Zapis pracy Claude’a (bez local.properties i bez sekretów)
git add core app gradle.properties CHANGELOG.md README.md THIRD-PARTY-NOTICES.md
git status   # sprawdź listę; nie dodawaj local.properties, *.jks, logów z telefonu
git commit -m "feat(core): parser, model Bp i import pomiarów z Brauna"

# 2) Dopiero teraz pobierz materiały z GitHuba
git fetch origin

# 3) Scal materiały (prompt, skille) do bieżącej gałęzi, potem ustaw nazwę
git merge origin/feat/braun-bua6350 --no-edit
git checkout -B feat/braun-bua6350
```

Jeśli `git merge` zgłosi konflikty w plikach, których Claude nie ruszał (np. tylko nowe `docs/`), zwykle wystarczy zaakceptować wersję z `origin/feat/braun-bua6350` dla `docs/` i `.agents/`. **Nie porzucaj** zmian w `core/`.

Jeśli nie możesz teraz commitować, a musisz tylko schować zmiany na chwilę:

```bash
git stash push -u -m "praca Claude przed fetch"
git fetch origin
git checkout feat/braun-bua6350
git stash pop
# rozwiąż konflikty, potem commit jak wyżej
```

`stash pop` bywa konfliktowy — **commit (krok 1) jest bezpieczniejszy**.

## Uruchomienie Antigravity

1. Otwórz ten sam folder repo (już na `feat/braun-bua6350`, z commitem Claude’a i scalonymi `docs/`).
2. Customizations → Skills & Rules: 4 reguły, 5 skilli.
3. Model: Orchestrator albo Gemini 4 Neon (thinking High); tryb **Planning**, przegląd planu „Request review”. Lista modeli bywa zmienna — sprawdź w aplikacji.
4. Wklej całość `docs/braun/PROMPT-ANTIGRAVITY.md` jako pierwszą wiadomość. Agent zaczyna od Kroku 0 (przegląd lokalnego kodu), nie od pustego parsera.
5. Zatwierdzaj plan po każdym kamieniu. Po M3–M5 test na telefonie. W M-UX najpierw akceptujesz listę ustaleń i paletę (bez zieleni). Push, PR i wydanie dopiero w M9, po Twoim „dalej” — wtedy Obtainium (z włączonymi wersjami wstępnymi) zobaczy nowe wydanie `Asystent leków …` z plikiem APK.

## Uwagi

- Katalog Antigravity to `.agents/` (starszy `.agent/` też działa). Reguły mają `trigger` w frontmatter, skille mają `description`.
- `docs/braun/` jest w repo **po sanityzacji** (bez prawdziwego MAC i numeru seryjnego). Nie wklejaj z powrotem identyfikatorów z telefonu.
- Skrypt `.agents/skills/verify-before-done/scripts/check-invariants.sh` pilnuje m.in. INTERNET i identyfikatorów.
