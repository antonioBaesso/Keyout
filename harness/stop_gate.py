#!/usr/bin/env python3
"""Impede o Claude de encerrar com a verificação falhando (uma nova tentativa, sem loop)."""
import json
import subprocess
import sys
from pathlib import Path

event = json.load(sys.stdin)
if event.get("stop_hook_active"):
    sys.exit(0)

result = subprocess.run(
    ["bash", str(Path(__file__).with_name("verify.sh"))], capture_output=True, text=True
)
if result.returncode != 0:
    print("verify.sh falhou. Corrija antes de encerrar:\n" + (result.stdout + result.stderr)[-4000:],
          file=sys.stderr)
    sys.exit(2)
