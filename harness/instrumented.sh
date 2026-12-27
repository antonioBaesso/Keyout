#!/usr/bin/env bash
# Testes instrumentados com o Device Owner ativo. Só em emulador e com os APKs já compilados.
set -euo pipefail
cd "$(dirname "$0")/.."

PKG=br.com.antoniobaesso.keyout
serial=$(adb get-serialno)
[[ $serial == emulator-* ]] || { echo "Só em emulador; o aparelho é '$serial'."; exit 1; }

adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell dpm list-owners | grep -q "$PKG" || adb shell dpm set-device-owner "$PKG/.AdminReceiver"

# O "am instrument" termina com 0 mesmo quando um teste falha: o resultado está no texto.
output=$(adb shell am instrument -w "$PKG.test/androidx.test.runner.AndroidJUnitRunner")
echo "$output"
grep -q "^OK (" <<< "$output"
