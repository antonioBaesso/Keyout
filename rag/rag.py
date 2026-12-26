#!/usr/bin/env python3
"""RAG local: trechos de Markdown/YAML indexados com SQLite FTS5 (BM25).

Uso no terminal:  python3 rag/rag.py "como expor estado no ViewModel"
Como servidor MCP: python3 rag/rag.py --mcp
"""
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ["rag/docs", "contracts"]
EXTENSIONS = {".md", ".txt", ".yaml", ".yml"}
MAX_CHARS = 1800


def chunks(text: str):
    """Divide por títulos e depois por tamanho, mantendo o título em cada parte."""
    for section in re.split(r"(?m)^(?=#{1,3} )", text):
        section = section.strip()
        if not section:
            continue
        title = section.splitlines()[0][:100]
        part = ""
        for paragraph in section.split("\n\n"):
            if part and len(part) + len(paragraph) > MAX_CHARS:
                yield part
                part = title + "\n\n"
            part += paragraph + "\n\n"
        yield part.strip()


def build_index() -> sqlite3.Connection:
    # Reindexa a cada consulta: simples e sempre atualizado para bases pequenas.
    db = sqlite3.connect(":memory:")
    db.execute("CREATE VIRTUAL TABLE docs USING fts5(source UNINDEXED, body, "
               "tokenize='unicode61 remove_diacritics 2')")
    for folder in SOURCES:
        for file in sorted((ROOT / folder).rglob("*")):
            if file.is_file() and file.suffix in EXTENSIONS:
                source = file.relative_to(ROOT).as_posix()
                db.executemany("INSERT INTO docs VALUES (?, ?)",
                               [(source, c) for c in chunks(file.read_text(errors="ignore"))])
    return db


def search(query: str, k: int = 5) -> str:
    words = [w for w in re.findall(r"\w+", query) if len(w) > 2]
    if not words:
        return "Consulta vazia."
    match = " OR ".join(f'"{w}"' for w in words)
    rows = build_index().execute(
        "SELECT source, body FROM docs WHERE docs MATCH ? ORDER BY bm25(docs) LIMIT ?",
        (match, max(1, min(k, 10)))).fetchall()
    if not rows:
        return "Nada encontrado na base local. Consulte a documentação oficial."
    return "\n\n---\n\n".join(f"[{source}]\n{body}" for source, body in rows)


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
    else:
        print(search(" ".join(sys.argv[1:])))
