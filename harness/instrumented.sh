#!/usr/bin/env bash
# Testes instrumentados com o Device Owner ativo. Só em emulador e com os APKs já compilados.
set -euo pipefail
cd "$(dirname "$0")/.."

PKG=br.com.antoniobaesso.keyout
serial=$(adb get-serialno)
[[ $serial == emulator-* ]] || { echo "Só em emulador; o aparelho é '$serial'."; exit 1; }

adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# Logo após ligar, o Android pode recusar o Device Owner dizendo que há contas: tenta por até 1 minuto.
for attempt in {1..12}; do
  adb shell dpm list-owners | grep -q "$PKG" && break
  if ! result=$(adb shell dpm set-device-owner "$PKG/.AdminReceiver" 2>&1); then
    echo "Tentativa $attempt: $(grep -m1 -E 'Exception:|Error' <<< "$result" || echo "$result")"
    adb shell dumpsys account | grep -m3 -E 'Accounts:|Account \{' || true
    sleep 5
  fi
done
adb shell dpm list-owners | grep -q "$PKG" || { echo "O Device Owner não foi ativado."; exit 1; }

# O "am instrument" termina com 0 mesmo quando um teste falha: o resultado está no texto.
output=$(adb shell am instrument -w "$PKG.test/androidx.test.runner.AndroidJUnitRunner")
echo "$output"
grep -q "^OK (" <<< "$output"
