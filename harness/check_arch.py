#!/usr/bin/env python3
"""Verifica os limites entre camadas e os itens proibidos. Sai com código 2 para o Claude corrigir."""
import os
import re
import sys
from pathlib import Path

ROOT = Path(os.environ.get("CLAUDE_PROJECT_DIR", Path(__file__).resolve().parent.parent))

RULES = [
    (lambda p: "/domain/" in p,
     r"^import\s+(android\.|androidx\.|retrofit2\.|okhttp3\.|[\w.]+\.(data|ui)\.)",
     "domain deve ser Kotlin puro, sem depender de data/ui"),
    (lambda p: p.endswith("ViewModel.kt"),
     r"^import\s+(retrofit2\.|okhttp3\.|[\w.]+\.data\.|androidx\.compose\.ui\.)",
     "ViewModel depende apenas de domain"),
    (lambda p: "/ui/" in p,
     r"^import\s+(retrofit2\.|okhttp3\.|[\w.]+\.data\.)",
     "ui não acessa data nem rede"),
    (lambda p: re.search(r"/src/(test|androidTest)\w*/", p),
     r"@[\w.:]*\bIgnore\b|^import\s+org\.junit\.Ignore\b",
     "teste não pode ser desativado com @Ignore"),
    (lambda p: True,
     r"DISALLOW_FACTORY_RESET|\bno_factory_reset\b",
     "DISALLOW_FACTORY_RESET não pode ser usado durante o desenvolvimento"),
]


def main() -> int:
    errors = []
    for file in (f for pattern in ("*.kt", "*.java", "*.kts") for f in ROOT.rglob(pattern)):
        rel = "/" + file.relative_to(ROOT).as_posix()
        if "/build/" in rel:
            continue
        for number, line in enumerate(file.read_text(errors="ignore").splitlines(), 1):
            if line.strip().startswith(("//", "*")):
                continue  # comentário
            for applies, pattern, message in RULES:
                if applies(rel) and re.search(pattern, line.strip()):
                    errors.append(f"{rel[1:]}:{number}: {message} -> {line.strip()}")
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
