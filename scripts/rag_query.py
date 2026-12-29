"""Query the SQLite RAG index built by scripts/rag_index.py."""

from __future__ import annotations

import argparse
import json
import math
import sqlite3
import sys
from collections import Counter
from pathlib import Path
from typing import Any

from scripts.config_loader import load_config
from scripts.rag_index import fetch_ollama_embedding, tokenize


def _cosine_dense(a: list[float], b: list[float]) -> float:
    if len(a) != len(b) or not a:
        return 0.0
    dot = sum(x * y for x, y in zip(a, b))
    na = math.sqrt(sum(x * x for x in a))
    nb = math.sqrt(sum(y * y for y in b))
    if na == 0.0 or nb == 0.0:
        return 0.0
    return dot / (na * nb)


def _cosine_sparse(a: dict[str, float], b: dict[str, float]) -> float:
    if not a or not b:
        return 0.0
    dot = sum(val * b.get(term, 0.0) for term, val in a.items())
    if dot == 0.0:
        return 0.0
    na = math.sqrt(sum(v * v for v in a.values()))
    nb = math.sqrt(sum(v * v for v in b.values()))
    if na == 0.0 or nb == 0.0:
        return 0.0
    return dot / (na * nb)


def search_index(
    index_path: Path,
    query: str,
    top_k: int = 4,
    ollama_host: str = "http://127.0.0.1:11434",
    timeout: int = 60,
) -> list[dict[str, Any]]:
    if not index_path.is_file():
        raise FileNotFoundError(
            f"RAG index not found: {index_path}. Run scripts/rag_index.py first."
        )

    conn = sqlite3.connect(str(index_path))
    try:
        meta = dict(conn.execute("SELECT key, value FROM meta").fetchall())
        rows = conn.execute(
            "SELECT source, heading, content, tf_json, embedding_json FROM chunks"
        ).fetchall()
    finally:
        conn.close()

    backend = meta.get("backend", "tfidf")
    idf: dict[str, float] = json.loads(meta.get("idf_json", "{}"))
    scored: list[dict[str, Any]] = []

    if backend == "ollama":
        embed_model = meta.get("embed_model", "nomic-embed-text")
        q_emb = fetch_ollama_embedding(
            host=ollama_host, model=embed_model, text=query, timeout=timeout
        )
        for source, heading, content, _, emb_json in rows:
            if not emb_json:
                continue
            score = _cosine_dense(q_emb, json.loads(emb_json))
            if score > 0.0:
                scored.append(
                    {
                        "source": source,
                        "heading": heading,
                        "content": content,
                        "score": round(score, 4),
                    }
                )
    else:
        q_toks = tokenize(query)
        q_counts = Counter(q_toks)
        q_total = max(1, len(q_toks))
        q_vec = {
            tok: (cnt / q_total) * idf.get(tok, 1.0)
            for tok, cnt in q_counts.items()
        }
        for source, heading, content, tf_json, _ in rows:
            tf = json.loads(tf_json)
            d_vec = {tok: val * idf.get(tok, 1.0) for tok, val in tf.items()}
            score = _cosine_sparse(q_vec, d_vec)
            if score > 0.0:
                scored.append(
                    {
                        "source": source,
                        "heading": heading,
                        "content": content,
                        "score": round(score, 4),
                    }
                )

    scored.sort(key=lambda item: item["score"], reverse=True)
    return scored[: max(1, top_k)]


def format_context(hits: list[dict[str, Any]]) -> str:
    if not hits:
        return ""
    blocks = []
    for idx, hit in enumerate(hits, start=1):
        blocks.append(
            f"[{idx}] {hit['source']} — {hit['heading']} (score={hit['score']})\n"
            f"{hit['content']}"
        )
    return "\n\n---\n\n".join(blocks)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Search the SQLite RAG index.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--index-path", default=None)
    parser.add_argument("--top-k", type=int, default=None)
    parser.add_argument("--query", required=True)
    parser.add_argument("--json", action="store_true", dest="as_json")
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    rag_cfg = cfg.get("rag", {})
    ollama_cfg = cfg.get("ollama", {})

    hits = search_index(
        index_path=Path(args.index_path or rag_cfg.get("index_path", "build/rag_index.db")),
        query=args.query,
        top_k=args.top_k or int(rag_cfg.get("top_k", 4)),
        ollama_host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
        timeout=int(ollama_cfg.get("timeout_seconds", 60)),
    )
    if args.as_json:
        print(json.dumps(hits, indent=2))
    else:
        print(format_context(hits) or "No matching chunks found.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
