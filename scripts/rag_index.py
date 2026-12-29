"""Build a local SQLite RAG index from Markdown/text documents in knowledge/.

Supports two backends:
  - tfidf  (default): zero external deps, fast (<1s) on CPU/GitHub runners, great for CVE/CWE/CLI terms.
  - ollama: dense vector embeddings via Ollama /api/embeddings.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import sqlite3
import sys
import urllib.error
import urllib.request
from collections import Counter
from pathlib import Path
from typing import Any

from scripts.config_loader import load_config

TOKEN_RE = re.compile(r"[a-zA-Z0-9][a-zA-Z0-9_.\-:/]{1,}")
STOPWORDS = frozenset(
    {
        "the",
        "and",
        "for",
        "with",
        "that",
        "this",
        "from",
        "are",
        "was",
        "were",
        "have",
        "has",
        "had",
        "not",
        "but",
        "you",
        "your",
        "can",
        "will",
        "use",
        "using",
        "into",
        "when",
        "what",
        "how",
        "why",
        "all",
        "any",
        "its",
        "they",
        "them",
        "their",
        "should",
        "must",
        "also",
    }
)


def tokenize(text: str) -> list[str]:
    tokens = []
    for raw in TOKEN_RE.findall(text.lower()):
        tok = raw.strip(".,:;()[]{}\"'")
        if len(tok) >= 2 and tok not in STOPWORDS:
            tokens.append(tok)
    return tokens


def chunk_markdown(
    text: str,
    source: str,
    chunk_size: int = 900,
    overlap: int = 150,
) -> list[dict[str, str]]:
    """Split markdown by headings first, then slide within oversized sections."""
    sections: list[tuple[str, str]] = []
    heading = Path(source).stem
    buffer: list[str] = []

    for line in text.splitlines():
        if line.startswith("#"):
            if buffer:
                body = "\n".join(buffer).strip()
                if body:
                    sections.append((heading, body))
                buffer = []
            heading = line.lstrip("#").strip() or heading
        else:
            buffer.append(line)

    if buffer:
        body = "\n".join(buffer).strip()
        if body:
            sections.append((heading, body))

    chunks: list[dict[str, str]] = []
    safe_size = max(100, chunk_size)
    safe_overlap = max(0, min(overlap, safe_size // 2))

    for sec_heading, body in sections:
        if len(body) <= safe_size:
            chunks.append(
                {"source": source, "heading": sec_heading, "content": body}
            )
            continue
        start = 0
        while start < len(body):
            end = min(len(body), start + safe_size)
            piece = body[start:end].strip()
            if piece:
                chunks.append(
                    {"source": source, "heading": sec_heading, "content": piece}
                )
            if end >= len(body):
                break
            start = end - safe_overlap

    return chunks


def fetch_ollama_embedding(
    host: str, model: str, text: str, timeout: int = 60
) -> list[float]:
    url = f"{host.rstrip('/')}/api/embeddings"
    payload = json.dumps({"model": model, "prompt": text}).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            data = json.loads(resp.read().decode("utf-8"))
    except urllib.error.URLError as exc:
        raise RuntimeError(
            f"Failed to fetch embedding from Ollama at {url}: {exc}"
        ) from exc
    embedding = data.get("embedding")
    if not isinstance(embedding, list) or not embedding:
        raise RuntimeError(f"Ollama returned invalid embedding for model {model}")
    return [float(x) for x in embedding]


def build_index(
    knowledge_dir: Path,
    index_path: Path,
    backend: str = "tfidf",
    chunk_size: int = 900,
    overlap: int = 150,
    ollama_host: str = "http://127.0.0.1:11434",
    embed_model: str = "nomic-embed-text",
    timeout: int = 60,
) -> dict[str, Any]:
    if backend not in {"tfidf", "ollama"}:
        raise ValueError(f"Unsupported RAG backend: {backend}")
    if not knowledge_dir.is_dir():
        raise FileNotFoundError(f"Knowledge directory not found: {knowledge_dir}")

    doc_files = sorted(
        p
        for p in knowledge_dir.rglob("*")
        if p.is_file() and p.suffix.lower() in {".md", ".txt", ".rst"}
    )
    all_chunks: list[dict[str, str]] = []
    for doc_path in doc_files:
        rel = doc_path.relative_to(knowledge_dir).as_posix()
        text = doc_path.read_text(encoding="utf-8", errors="replace")
        all_chunks.extend(
            chunk_markdown(
                text=text, source=rel, chunk_size=chunk_size, overlap=overlap
            )
        )

    doc_freq: Counter[str] = Counter()
    tokenized_chunks: list[list[str]] = []
    for chunk in all_chunks:
        toks = tokenize(f"{chunk['heading']} {chunk['content']}")
        tokenized_chunks.append(toks)
        for tok in set(toks):
            doc_freq[tok] += 1

    num_docs = max(1, len(all_chunks))
    idf = {
        term: math.log((1 + num_docs) / (1 + df)) + 1.0
        for term, df in doc_freq.items()
    }

    index_path.parent.mkdir(parents=True, exist_ok=True)
    if index_path.exists():
        index_path.unlink()

    conn = sqlite3.connect(str(index_path))
    try:
        conn.execute(
            """
            CREATE TABLE meta (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE chunks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source TEXT NOT NULL,
                heading TEXT NOT NULL,
                content TEXT NOT NULL,
                tf_json TEXT NOT NULL,
                embedding_json TEXT
            )
            """
        )
        conn.executemany(
            "INSERT INTO meta (key, value) VALUES (?, ?)",
            [
                ("backend", backend),
                ("embed_model", embed_model if backend == "ollama" else ""),
                ("num_docs", str(len(doc_files))),
                ("num_chunks", str(len(all_chunks))),
                ("idf_json", json.dumps(idf)),
            ],
        )

        for chunk, toks in zip(all_chunks, tokenized_chunks):
            counts = Counter(toks)
            total = max(1, len(toks))
            tf_norm = {k: v / total for k, v in counts.items()}
            emb_json = None
            if backend == "ollama":
                emb = fetch_ollama_embedding(
                    host=ollama_host,
                    model=embed_model,
                    text=f"{chunk['heading']}\n\n{chunk['content']}",
                    timeout=timeout,
                )
                emb_json = json.dumps(emb)
            conn.execute(
                """
                INSERT INTO chunks (source, heading, content, tf_json, embedding_json)
                VALUES (?, ?, ?, ?, ?)
                """,
                (
                    chunk["source"],
                    chunk["heading"],
                    chunk["content"],
                    json.dumps(tf_norm),
                    emb_json,
                ),
            )
        conn.commit()
    finally:
        conn.close()

    return {
        "backend": backend,
        "documents": len(doc_files),
        "chunks": len(all_chunks),
        "vocabulary_size": len(idf),
        "index_path": str(index_path),
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build SQLite RAG index.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--knowledge-dir", default=None)
    parser.add_argument("--index-path", default=None)
    parser.add_argument("--backend", choices=["tfidf", "ollama"], default=None)
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    rag_cfg = cfg.get("rag", {})
    ollama_cfg = cfg.get("ollama", {})

    stats = build_index(
        knowledge_dir=Path(args.knowledge_dir or rag_cfg.get("knowledge_dir", "knowledge")),
        index_path=Path(args.index_path or rag_cfg.get("index_path", "build/rag_index.db")),
        backend=args.backend or rag_cfg.get("backend", "tfidf"),
        chunk_size=int(rag_cfg.get("chunk_size_chars", 900)),
        overlap=int(rag_cfg.get("chunk_overlap_chars", 150)),
        ollama_host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
        embed_model=str(ollama_cfg.get("embed_model", "nomic-embed-text")),
        timeout=int(ollama_cfg.get("timeout_seconds", 60)),
    )
    print(json.dumps(stats, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
