"""Query a local Ollama server with optional RAG context and write Markdown output."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

from scripts.config_loader import load_config
from scripts.rag_query import format_context, search_index


def call_ollama_chat(
    host: str,
    model: str,
    system_prompt: str,
    user_prompt: str,
    temperature: float = 0.2,
    num_ctx: int = 4096,
    timeout: int = 180,
) -> str:
    url = f"{host.rstrip('/')}/api/chat"
    payload = {
        "model": model,
        "stream": False,
        "options": {
            "temperature": temperature,
            "num_ctx": num_ctx,
        },
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            data = json.loads(resp.read().decode("utf-8"))
    except urllib.error.URLError as exc:
        raise RuntimeError(f"Could not reach Ollama at {url}: {exc}") from exc

    message = data.get("message") or {}
    content = message.get("content", "").strip()
    if not content:
        raise RuntimeError(f"Empty response from Ollama model '{model}': {data}")
    return content


def build_user_prompt(question: str, context: str) -> str:
    if not context.strip():
        return question.strip()
    return (
        "Use the following local security knowledge snippets as reference context.\n"
        "Cite source filenames and section headings when applicable.\n\n"
        "=== RAG CONTEXT ===\n"
        f"{context}\n"
        "=== END RAG CONTEXT ===\n\n"
        f"User Question:\n{question.strip()}"
    )


def split_reasoning_trace(content: str) -> tuple[str, str]:
    """Separate <think>...</think> blocks from the final answer."""
    match = re.search(r"<think>([\s\S]*?)</think>", content, flags=re.IGNORECASE)
    if not match:
        return "", content.strip()
    thought = match.group(1).strip()
    final = (content[: match.start()] + content[match.end() :]).strip()
    return thought, (final or content.strip())


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Query Ollama with RAG context.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--prompt", default=None, help="Prompt text (or use USER_PROMPT env var).")
    parser.add_argument("--model", default=None)
    parser.add_argument("--no-rag", action="store_true")
    parser.add_argument("--output-file", default=None)
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    ollama_cfg = cfg.get("ollama", {})
    rag_cfg = cfg.get("rag", {})
    paths_cfg = cfg.get("paths", {})
    project_cfg = cfg.get("project", {})

    question = (args.prompt or os.environ.get("USER_PROMPT", "")).strip()
    if not question:
        print("Error: prompt is empty. Pass --prompt or set USER_PROMPT.", file=sys.stderr)
        return 1

    # Strip leading slash commands like "/cyber " or "/cyber-review "
    for prefix in ("/cyber-review", "/cyber"):
        if question.lower().startswith(prefix):
            remainder = question[len(prefix) :].strip()
            if remainder:
                question = remainder
            break

    context = ""
    citations: list[str] = []
    if not args.no_rag:
        index_path = Path(rag_cfg.get("index_path", "build/rag_index.db"))
        if index_path.is_file():
            hits = search_index(
                index_path=index_path,
                query=question,
                top_k=int(rag_cfg.get("top_k", 4)),
                ollama_host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
                timeout=int(ollama_cfg.get("timeout_seconds", 180)),
            )
            context = format_context(hits)
            citations = [f"- `{h['source']}` — {h['heading']} (`{h['score']}`)" for h in hits]

    system_prompt_path = Path(paths_cfg.get("system_prompt", "prompts/system_cyber.txt"))
    system_prompt = system_prompt_path.read_text(encoding="utf-8").strip()
    model = args.model or os.environ.get("OLLAMA_MODEL") or str(
        project_cfg.get("ollama_model_name", ollama_cfg.get("base_model", "qwen2.5:3b"))
    )

    answer = call_ollama_chat(
        host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
        model=model,
        system_prompt=system_prompt,
        user_prompt=build_user_prompt(question, context),
        temperature=float(ollama_cfg.get("temperature", 0.2)),
        num_ctx=int(ollama_cfg.get("num_ctx", 4096)),
        timeout=int(ollama_cfg.get("timeout_seconds", 180)),
    )

    thought, final_answer = split_reasoning_trace(answer)
    parts = [
        "<!-- cyber-llm-reply -->",
        f"### cyber-llm Response (`{model}`)",
        "",
        final_answer,
    ]
    if thought:
        parts.extend(["", "<details><summary>Reasoning Trace</summary>", "", thought, "", "</details>"])
    if citations:
        parts.extend(["", "<details><summary>RAG Sources Used</summary>", "", *citations, "", "</details>"])
    output_md = "\n".join(parts) + "\n"

    if args.output_file:
        out_path = Path(args.output_file)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(output_md, encoding="utf-8")
    else:
        print(output_md)
    return 0


if __name__ == "__main__":
    sys.exit(main())
