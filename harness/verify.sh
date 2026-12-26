#!/usr/bin/env bash
# Portão de qualidade: arquitetura, lint, testes e build.
set -euo pipefail
cd "$(dirname "$0")/.."

python3 harness/check_arch.py

found=0
for dir in . backend; do
  if [[ -x "$dir/gradlew" ]]; then
    found=1
    if [[ "$dir" == . ]]; then tasks="lintDebug testDebugUnitTest assembleDebug"; else tasks="test"; fi
    (cd "$dir" && ./gradlew --quiet $tasks)
  fi
done

[[ $found == 1 ]] || echo "AVISO: nenhum gradlew encontrado; só a arquitetura foi verificada."
