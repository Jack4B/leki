---
trigger: always_on
description: "Twarde zakazy przy integracji ciśnieniomierza Braun BUA6350 (BLE)."
---

# Braun BUA6350: twarde zakazy

1. **Nigdy** nie zapisuj do charakterystyki resetu fabrycznego `598040AF-4DE1-45F2-853F-9ABA929FCFD2`.
2. **Nigdy** nie zapisuj do TI OAD (`F000FFC0/FFC1/FFC2-0451-4000-B000-000000000000`) ani do innych usług aktualizacji firmware (`D874AEA1…`, `BDF86A20…`). Kod ma **twardą listę zakazanych zapisów** (`WriteBlocklist`) i test, że jest zablokowana.
3. **Nie kasuj pamięci urządzenia** (`2DF251D7…`): ani domyślnie, ani przyciskiem w UI v1.
4. **Nie startuj pomiaru zdalnie** (nie napełniamy mankietu bez udziału człowieka). `53EBC2CE…` nie jest używane w v1. Oficjalna apka pisze tam `01` tylko jako odpowiedź na kod błędu „timeout” (4); my też tego nie robimy.
5. **Bajty 5–6 rekordu to NIE ciśnienie średnie (MAP).** Nie zapisuj ich jako MAP, nie rysuj, nie wstawiaj do raportu (`isPlausibleMap` albo `null`).
6. **Bit 0 statusu = nieregularny rytm serca zgłoszony przez urządzenie.** Etykieta w UI: „wykryto nieregularny rytm serca (sygnalizacja urządzenia, nie diagnoza)”. Zawsze zapisuj też `statusRaw`.
7. Synchronizacja **nie wymaga** parowania hashem ani bondingu, nie polega na pomiarze na żywo ani na MTU 256 (na tym egzemplarzu MTU = 23).
8. Nie loguj w wersji release wartości ciśnienia, pełnego MAC ani surowych bajtów. Nie kopiuj kodu aplikacji Braun Healthy Heart.
