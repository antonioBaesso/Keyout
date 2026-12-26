#!/usr/bin/env bash
# Portão de qualidade: arquitetura, lint, testes e build.
set -euo pipefail
cd "$(dirname "$0")/.."

python3 harness/check_arch.py

found=0
if [[ -x ./gradlew ]]; then
  found=1
  ./gradlew --quiet lintDebug testDebugUnitTest assembleDebug
fi

[[ $found == 1 ]] || echo "AVISO: nenhum gradlew encontrado; só a arquitetura foi verificada."
