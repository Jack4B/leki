#!/usr/bin/env bash
# Kontrola zakazów integracji Braun w repo leki. Uruchom z katalogu głównego repo.
set -u
fail=0
bad() { echo "NARUSZENIE: $*"; fail=1; }

if git grep -n 'permission.INTERNET' -- 'app/src/main/AndroidManifest.xml' | grep -v 'tools:node="remove"' | grep -q .; then
  bad "manifest dodaje uprawnienie INTERNET"
fi

FORBID='598040AF|F000FFC[012]|2DF251D7|53EBC2CE'
hits=$(git grep -n -i -E "$FORBID" -- 'app/src/main' 'core/src/main' ':!*Blocklist*' ':!*Uuids*' ':!*BpBle*' ':!*BraunBp*' 2>/dev/null || true)
[ -n "$hits" ] && bad "odwołanie do zakazanego UUID poza listą blokady/definicją UUID: $hits"
hits=$(git grep -n -E '(write|writeCharacteristic)\(.*(FACTORY_RESET|DELETE_READINGS|MEASUREMENT_CONTROL|OAD)' -- 'app/src/main' 2>/dev/null || true)
[ -n "$hits" ] && bad "zapis do zakazanej charakterystyki: $hits"

# Prawdziwe identyfikatory urządzenia (placeholdery XX: XX / XXX.. są dozwolone)
macs=$(git grep -n -I -E '\b([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}\b' -- . ':!.git' 2>/dev/null \
  | grep -v -i -E 'XX:XX:XX:XX:XX:XX|AA:BB:CC:DD:EE:FF|00:11:22:33:44:55|00:00:00:00:00:00|11:22:33:44:55:66' || true)
[ -n "$macs" ] && bad "prawdziwy adres MAC w repo?: $macs"

if git diff --cached --name-only | grep -q -E 'log-[0-9].*\.txt$'; then
  echo "UWAGA: w indeksie jest surowy log — upewnij się, że jest zsanityzowany"
fi

[ $fail -eq 0 ] && echo "check-invariants: OK" || echo "check-invariants: BŁĄD"
exit $fail
