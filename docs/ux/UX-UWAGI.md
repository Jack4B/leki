# Uwagi do UI/UX (nieobowiązujące)

To **nie jest** wzorzec do odwzorowania ani lista prac do odhaczenia. Agent w kamieniu M-UX ma zrobić **własny** przegląd interfejsu, nawigacji i logiki, zaproponować ustalenia i 2–3 palety **bez zieleni Sage**, i dopiero po akceptacji właściciela wdrażać zmiany.

Poniżej luźne obserwacje ze stanu 0.17.0-preview (`Theme.kt`, `MainActivity.kt`, `MedsScreen.kt`, `BpScreen.kt`, `ReportScreen.kt`, `SettingsScreen.kt`, `Components.kt`), które można wziąć pod uwagę albo odrzucić.

- Ciało 15 sp i etykiety 11–12,5 sp bywają drobne; `FitText` potrafi zejść do 11 sp na przyciskach i podpisach zakładek.
- Przełącznik osoby w nagłówku jest ciasny (`widthIn(max = 150.dp)`), długie imię ściska tytuł.
- Plan dnia zbiera podsumowanie, pasek dni, wodę, zapasy i kilka CTA — hierarchia „co zrobić teraz” (Weź porę) czasem ginie.
- Lista leków wymaga dodatkowego wejścia („Wszystkie leki”).
- Ekran ciśnienia jest już gęsty; po dodaniu synchronizacji Brauna łatwo go zapchać, jeśli tylko dopisze się przycisk.
- Raport: dwa tryby i dużo wyborów na jednym widoku utrudniają start od „Przygotuj PDF”.
- Ustawienia są już podzielone na podstrony (to plus); typografia wierszy może być większa.
- Cele 48 dp są w głównych przyciskach i `IconAction`, ale nie wszędzie (`small = true`, niektóre segmenty).
- Kontrast akcentu Sage na bieli jest dobry; `ink3` na tle bywa na granicy 4,5:1. Przy nowej palecie trzymaj WCAG AA.
- Motyw Jasny / Ciemny / Auto (systemowy) już istnieje (`ThemeMode`, Ustawienia → Ogólne) i jest w kopii v3 — nie psuj tego; ewentualnie zmień etykietę „Auto” na „Systemowy”.
