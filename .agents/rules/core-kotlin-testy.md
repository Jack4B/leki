---
trigger: glob
globs: "core/**/*.kt"
description: "Konwencje kodu i testów w module :core (czysty Kotlin)."
---

# Moduł :core

- Zero importów `android.*`. Czas: `java.time` (`LocalDate`, `LocalTime`, `LocalDateTime`), bez stref w modelu (strefa tylko jako tekst `zoneId` przy imporcie z urządzenia).
- Każda nowa funkcja ma test w `core/src/test/kotlin/pl/asystent/leki/core/` (kotlin-test + JUnit 5). Najpierw test, który pada (TDD), potem kod.
- Dane testowe zmyślone (daty 2030–2031, „Jan Testowy”). Wektory bajtów z urządzenia: tylko syntetyczne albo z publicznego zrzutu opisanego w `docs/braun/` (nie z prywatnych logów).
- Walidacja zakresów jak w `Backup`: SYS 30–300, DIA 20–200, puls 20–300 albo brak.
- Szybki cykl: `./gradlew :core:test --tests 'pl.asystent.leki.core.NazwaTest'`, pełne `./gradlew :core:test` przed commitem.
