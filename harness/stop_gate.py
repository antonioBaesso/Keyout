#!/usr/bin/env python3
"""Impede o Claude de encerrar com a verificação falhando (uma nova tentativa, sem loop).

Pula a verificação se o código está igual ao da última que passou. Comparar com ela, e não com o
último commit, faz com que código já commitado também seja verificado.
"""
import hashlib
import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CODE = {".kt", ".kts", ".java", ".xml", ".toml", ".properties", ".pro", ".keep", ".py", ".sh", ".jar"}


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, check=True).stdout


def fingerprint():
    digest = hashlib.sha256()
    for name in sorted(set(git("ls-files", "-z", "-co", "--exclude-standard").split("\0"))):
        path = ROOT / name
        is_code = name.startswith("app/") or name == "gradlew" or path.suffix in CODE
        if is_code and not name.startswith(".idea/") and path.is_file():
            digest.update(name.encode() + b"\0" + hashlib.sha256(path.read_bytes()).digest())
    return digest.hexdigest()


def main():
    if json.load(sys.stdin).get("stop_hook_active"):
        return 0
    try:
        current = fingerprint()
        stamp = ROOT / git("rev-parse", "--git-path", "keyout-verified").strip()
    except (OSError, subprocess.CalledProcessError):
        current = stamp = None  # sem git não dá para comparar: verifica sempre
    if stamp and stamp.is_file() and stamp.read_text() == current:
        return 0

    result = subprocess.run(["bash", str(ROOT / "harness/verify.sh")], capture_output=True, text=True)
    if result.returncode != 0:
        print("verify.sh falhou. Corrija antes de encerrar:\n" + (result.stdout + result.stderr)[-4000:],
              file=sys.stderr)
        return 2
    if stamp:
        stamp.write_text(current)
    return 0


if __name__ == "__main__":
    sys.exit(main())
