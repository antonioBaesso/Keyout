#!/usr/bin/env python3
"""RAG local: trechos de Markdown/YAML indexados com SQLite FTS5 (BM25).

Uso no terminal:  python3 rag/rag.py "como expor estado no ViewModel"
Como servidor MCP: python3 rag/rag.py --mcp
Medir a busca:     python3 rag/rag.py --avaliar
"""
import json
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ["rag/docs", "contracts"]
EXTENSIONS = {".md", ".txt", ".yaml", ".yml"}
MAX_CHARS = 1800
MAX_RESULTS = 10
EVALUATION = ROOT / "rag/avaliacao.json"


def blocks(text: str):
    """Gera (nível, bloco): títulos têm nível de 1 a 3; os demais blocos, separados por linha vazia, nível 0.

    Um bloco de código cercado por crases ou til nunca é partido, e nada dentro dele é título.
    """
    block, fence = [], ""
    for line in text.splitlines():
        marker = re.match(r" {0,3}(`{3,}(?=[^`]*$)|~{3,})", line)
        if fence:
            # Só fecha com a mesma marca, no mínimo do mesmo tamanho e sem texto depois.
            if marker and marker[1].startswith(fence) and not line[marker.end():].strip():
                fence = ""
        elif marker:
            fence = marker[1]
        elif heading := re.match(r"#{1,3} ", line):
            if block:
                yield 0, "\n".join(block)
                block = []
            yield len(heading[0]) - 1, line.strip()
            continue
        elif not line.strip():
            if block:
                yield 0, "\n".join(block)
                block = []
            continue
        block.append(line)
    if block:
        yield 0, "\n".join(block)


def chunks(text: str):
    """Gera (título, trecho): um por seção, ou mais se ela passar de MAX_CHARS.

    Cada trecho começa com o título da seção e os das seções de cima. Título sem texto próprio não vira
    trecho, porque já aparece nos das subseções.
    """
    path, part = [], []

    def flush():
        headings = [heading for _, heading in path]
        title = headings[-1].lstrip("# ") if headings else ""
        return title, "\n\n".join(headings + part)

    for level, block in blocks(text):
        if level:
            if part:
                yield flush()
                part = []
            path = [item for item in path if item[0] < level] + [(level, block)]
        else:
            if part and len(flush()[1]) + len(block) > MAX_CHARS:
                yield flush()
                part = []
            part.append(block)
    if part:
        yield flush()


def build_index() -> sqlite3.Connection:
    # Reindexa a cada consulta: simples e sempre atualizado para bases pequenas.
    db = sqlite3.connect(":memory:")
    db.execute("CREATE VIRTUAL TABLE docs USING fts5(source UNINDEXED, title UNINDEXED, body, "
               "tokenize='unicode61 remove_diacritics 2')")
    for folder in SOURCES:
        for file in sorted((ROOT / folder).rglob("*")):
            if file.is_file() and file.suffix in EXTENSIONS:
                source = file.relative_to(ROOT).as_posix()
                db.executemany("INSERT INTO docs VALUES (?, ?, ?)",
                               [(source, *c) for c in chunks(file.read_text(errors="ignore"))])
    return db


def rank(db: sqlite3.Connection, query: str, k: int):
    """Os k melhores trechos, como (arquivo, título, trecho). None se a consulta não tem palavras úteis."""
    words = [w for w in re.findall(r"\w+", query) if len(w) > 2]
    if not words:
        return None
    match = " OR ".join(f'"{w}"' for w in words)
    return db.execute(
        "SELECT source, title, body FROM docs WHERE docs MATCH ? ORDER BY bm25(docs) LIMIT ?",
        (match, k)).fetchall()


def search(query: str, k: int = 5) -> str:
    rows = rank(build_index(), query, max(1, min(k, MAX_RESULTS)))
    if rows is None:
        return "Consulta vazia."
    if not rows:
        return "Nada encontrado na base local. Consulte a documentação oficial."
    return "\n\n---\n\n".join(f"[{source}]\n{body}" for source, _, body in rows)


def evaluate() -> str:
    """Mede a busca com as perguntas de avaliacao.json, olhando os MAX_RESULTS primeiros trechos."""
    db = build_index()
    cases = json.loads(EVALUATION.read_text())
    positions, failures = [], []
    for case in cases:
        rows = rank(db, case["pergunta"], MAX_RESULTS) or []
        found = [(source, title) for source, title, _ in rows]
        expected = (case["arquivo"], case["titulo"])
        position = found.index(expected) + 1 if expected in found else None
        positions.append(position)
        if position is None or position > 5:
            where = f"posição {position}" if position else f"fora dos {MAX_RESULTS} primeiros"
            failures.append(f"- {case['pergunta']}\n  esperado: {expected[0]} > {expected[1]} ({where})")

    def recall(k):
        hits = sum(1 for p in positions if p and p <= k)
        return f"{hits / len(cases):.0%} ({hits}/{len(cases)})"

    mrr = sum(1 / p for p in positions if p) / len(cases)
    report = [f"recall@1: {recall(1)}", f"recall@5: {recall(5)}", f"MRR:      {mrr:.3f}",
              f"Falharam no recall@5: {len(failures)}"]
    return "\n".join(report + failures)


def serve():
    from mcp.server.mcpserver import MCPServer
    server = MCPServer("rag")

    @server.tool()
    def search_docs(query: str, k: int = 5) -> str:
        """Busca na base do projeto: arquitetura, Android, Compose, versões e especificação do produto."""
        return search(query, k)

    server.run()


if __name__ == "__main__":
    if "--mcp" in sys.argv:
        serve()
    elif "--avaliar" in sys.argv:
        print(evaluate())
    else:
        print(search(" ".join(sys.argv[1:])))
