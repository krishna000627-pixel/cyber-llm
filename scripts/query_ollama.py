"""Query a local Ollama server with optional RAG context, multi-turn history, and timing metadata."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

from scripts.config_loader import load_config
from scripts.crypto_utils import (
    EncryptionError,
    decrypt_message_envelope,
    is_encrypted_body,
    wrap_encrypted_assistant,
)
from scripts.rag_query import format_context, search_index

REPLY_MARKER = "<!-- cyber-llm-reply -->"
META_RE = re.compile(r"<!--\s*cyber-llm-meta:\s*(\{.*?\})\s*-->", flags=re.DOTALL)
DETAILS_RE = re.compile(r"<details>[\s\S]*?</details>", flags=re.IGNORECASE)
HEADER_RE = re.compile(r"^###\s+cyber-llm Response[^\n]*\n*", flags=re.IGNORECASE)
SLASH_RE = re.compile(r"^/cyber(?:-fast|-review)?\s*", flags=re.IGNORECASE)
OPT_TAG_RE = re.compile(r"^<!--\s*cyber-opts:\s*(\{.*?\})\s*-->\s*", flags=re.DOTALL)


def extract_prompt_options(raw_prompt: str) -> tuple[str, dict[str, Any]]:
    """Extract optional /cyber prefix and <!-- cyber-opts: {...} --> JSON header."""
    text = raw_prompt.strip()
    text = SLASH_RE.sub("", text).strip()
    opts: dict[str, Any] = {}
    match = OPT_TAG_RE.match(text)
    if match:
        try:
            parsed = json.loads(match.group(1))
            if isinstance(parsed, dict):
                opts = parsed
        except json.JSONDecodeError:
            pass
        text = text[match.end() :].strip()
    text = SLASH_RE.sub("", text).strip()
    return text, opts


def clean_message_for_history(
    body: str,
    encryption_key: str | None = None,
) -> tuple[str, str]:
    """Convert raw GitHub issue/comment Markdown (encrypted or legacy) into (role, clean_text)."""
    trimmed = body.strip()
    if is_encrypted_body(trimmed):
        if not encryption_key or not encryption_key.strip():
            raise EncryptionError("Encrypted history message found, but CHAT_ENCRYPTION_KEY is missing.")
        role, env = decrypt_message_envelope(trimmed, encryption_key)
        text = str(env.get("text", "")).strip()
        return role, text
    if trimmed.startswith(REPLY_MARKER):
        text = trimmed[len(REPLY_MARKER) :].strip()
        text = META_RE.sub("", text).strip()
        text = HEADER_RE.sub("", text).strip()
        text = DETAILS_RE.sub("", text).strip()
        return "assistant", text
    cleaned, _ = extract_prompt_options(trimmed)
    return "user", cleaned


def load_history_messages(
    history_file: Path | None,
    max_turns: int = 6,
    max_chars_per_msg: int = 2400,
) -> list[dict[str, str]]:
    """Load and truncate prior conversation turns into Ollama chat messages."""
    if not history_file or not history_file.is_file() or max_turns <= 0:
        return []
    try:
        raw = json.loads(history_file.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return []
    if not isinstance(raw, list):
        return []

    messages: list[dict[str, str]] = []
    for item in raw:
        if not isinstance(item, dict):
            continue
        role = item.get("role")
        content = str(item.get("content", "")).strip()
        if role not in {"user", "assistant"} or not content:
            continue
        if len(content) > max_chars_per_msg:
            content = content[:max_chars_per_msg].rstrip() + "\n...(truncated)"
        messages.append({"role": role, "content": content})

    # Keep most recent N * 2 messages (each turn = user + assistant)
    limit = max(0, max_turns * 2)
    return messages[-limit:] if limit > 0 else []


def split_reasoning_trace(content: str) -> tuple[str, str]:
    """Separate <think>...</think> blocks from the final answer."""
    match = re.search(r"<think>([\s\S]*?)</think>", content, flags=re.IGNORECASE)
    if not match:
        return "", content.strip()
    thought = match.group(1).strip()
    final = (content[: match.start()] + content[match.end() :]).strip()
    return thought, (final or content.strip())


def call_ollama_chat(
    host: str,
    model: str,
    system_prompt: str,
    user_prompt: str,
    history: list[dict[str, str]] | None = None,
    temperature: float = 0.2,
    repeat_penalty: float = 1.15,
    num_predict: int = 1800,
    num_ctx: int = 4096,
    timeout: int = 720,
) -> str:
    url = f"{host.rstrip('/')}/api/chat"
    messages: list[dict[str, str]] = []
    if system_prompt.strip():
        messages.append({"role": "system", "content": system_prompt.strip()})
    if history:
        messages.extend(history)
    messages.append({"role": "user", "content": user_prompt})

    payload = {
        "model": model,
        "stream": False,
        "options": {
            "temperature": temperature,
            "repeat_penalty": repeat_penalty,
            "num_predict": num_predict,
            "num_ctx": num_ctx,
        },
        "messages": messages,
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


def format_reply_markdown(
    model: str,
    answer: str,
    duration_s: int,
    citations: list[str] | None = None,
    history_used: int = 0,
    encryption_key: str | None = None,
) -> str:
    thought, final_answer = split_reasoning_trace(answer)
    if encryption_key and encryption_key.strip():
        return wrap_encrypted_assistant(
            {
                "model": model,
                "duration_s": max(0, duration_s),
                "history_msgs": history_used,
                "rag_hits": len(citations or []),
                "text": final_answer,
                "reasoning": thought or None,
                "sources": list(citations or []),
            },
            encryption_key,
        )
    meta = {
        "duration_s": max(0, duration_s),
        "model": model,
        "history_msgs": history_used,
        "rag_hits": len(citations or []),
    }
    parts = [
        REPLY_MARKER,
        f"<!-- cyber-llm-meta: {json.dumps(meta)} -->",
        f"### cyber-llm Response (`{model}`)",
        "",
        final_answer,
    ]
    if thought:
        parts.extend(["", "<details><summary>Reasoning Trace</summary>", "", thought, "", "</details>"])
    if citations:
        parts.extend(["", "<details><summary>RAG Sources Used</summary>", "", *citations, "", "</details>"])
    return "\n".join(parts) + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Query Ollama with RAG & multi-turn history.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--prompt", default=None, help="Prompt text (or use USER_PROMPT / --prompt-file).")
    parser.add_argument("--prompt-file", default=None, help="Read prompt text from file (preferred).")
    parser.add_argument("--opts-file", default=None, help="Optional JSON file containing prompt options.")
    parser.add_argument("--model", default=None)
    parser.add_argument("--display-model", default=None)
    parser.add_argument("--system-prompt-file", default=None)
    parser.add_argument("--history-file", default=None)
    parser.add_argument("--max-history-turns", type=int, default=None)
    parser.add_argument("--top-k", type=int, default=None)
    parser.add_argument("--temperature", type=float, default=None)
    parser.add_argument("--num-ctx", type=int, default=None)
    parser.add_argument("--no-rag", action="store_true")
    parser.add_argument("--output-file", default=None)
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    ollama_cfg = cfg.get("ollama", {})
    rag_cfg = cfg.get("rag", {})
    paths_cfg = cfg.get("paths", {})
    project_cfg = cfg.get("project", {})

    encryption_key = os.environ.get("CHAT_ENCRYPTION_KEY", "").strip() or None

    if args.prompt_file and Path(args.prompt_file).is_file():
        raw_question = Path(args.prompt_file).read_text(encoding="utf-8").strip()
    else:
        raw_question = (args.prompt or os.environ.get("USER_PROMPT", "")).strip()
    if not raw_question:
        print("Error: prompt is empty. Pass --prompt-file, --prompt, or set USER_PROMPT.", file=sys.stderr)
        return 1

    if is_encrypted_body(raw_question):
        if not encryption_key:
            print("Error: encrypted prompt received but CHAT_ENCRYPTION_KEY is not set.", file=sys.stderr)
            return 1
        _, env = decrypt_message_envelope(raw_question, encryption_key)
        question = str(env.get("text", "")).strip()
        opts = env.get("opts") if isinstance(env.get("opts"), dict) else {}
    else:
        question, opts = extract_prompt_options(raw_question)

    if args.opts_file and Path(args.opts_file).is_file():
        try:
            file_opts = json.loads(Path(args.opts_file).read_text(encoding="utf-8"))
            if isinstance(file_opts, dict):
                opts = {**file_opts, **opts}
        except (OSError, json.JSONDecodeError):
            pass

    if not question:
        print("Error: prompt is empty after removing command prefix.", file=sys.stderr)
        return 1

    use_rag = (not args.no_rag) and bool(opts.get("use_rag", True))
    top_k = int(args.top_k if args.top_k is not None else opts.get("top_k", rag_cfg.get("top_k", 4)))
    top_k = max(1, min(10, top_k))

    max_turns = int(
        args.max_history_turns
        if args.max_history_turns is not None
        else opts.get("history_turns", ollama_cfg.get("max_history_turns", 6))
    )
    max_turns = max(0, min(12, max_turns))

    temperature = float(
        args.temperature
        if args.temperature is not None
        else opts.get("temperature", ollama_cfg.get("temperature", 0.2))
    )
    temperature = max(0.0, min(1.5, temperature))

    repeat_penalty = float(opts.get("repeat_penalty", ollama_cfg.get("repeat_penalty", 1.15)))
    repeat_penalty = max(1.0, min(1.5, repeat_penalty))

    num_predict = int(opts.get("num_predict", ollama_cfg.get("num_predict", 1800)))
    num_predict = max(256, min(4096, num_predict))

    num_ctx = int(
        args.num_ctx
        if args.num_ctx is not None
        else opts.get("num_ctx", ollama_cfg.get("num_ctx", 4096))
    )
    num_ctx = max(1024, min(16384, num_ctx))

    history = load_history_messages(
        Path(args.history_file) if args.history_file else None,
        max_turns=max_turns,
    )

    context = ""
    citations: list[str] = []
    if use_rag:
        index_path = Path(rag_cfg.get("index_path", "build/rag_index.db"))
        if index_path.is_file():
            # Include last user message snippet to make follow-up RAG queries smarter
            rag_query = question
            if len(question.split()) < 8 and history:
                prev_user = next((m["content"] for m in reversed(history) if m["role"] == "user"), "")
                if prev_user:
                    rag_query = f"{prev_user[:200]} {question}"
            hits = search_index(
                index_path=index_path,
                query=rag_query,
                top_k=top_k,
                ollama_host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
                timeout=int(ollama_cfg.get("timeout_seconds", 480)),
            )
            context = format_context(hits)
            citations = [f"- `{h['source']}` — {h['heading']} (`{h['score']}`)" for h in hits]

    env_system = os.environ.get("SYSTEM_PROMPT_OVERRIDE", "").strip()
    if env_system:
        system_prompt = env_system
    elif isinstance(opts.get("system_prompt"), str) and opts["system_prompt"].strip():
        system_prompt = opts["system_prompt"].strip()
    elif args.system_prompt_file and Path(args.system_prompt_file).is_file():
        system_prompt = Path(args.system_prompt_file).read_text(encoding="utf-8").strip()
    else:
        system_prompt_path = Path(paths_cfg.get("system_prompt", "prompts/system_cyber.txt"))
        system_prompt = (
            system_prompt_path.read_text(encoding="utf-8").strip()
            if system_prompt_path.is_file()
            else ""
        )

    model = args.model or os.environ.get("OLLAMA_MODEL") or str(
        project_cfg.get("ollama_model_name", ollama_cfg.get("base_model", "qwen2.5:3b"))
    )
    display_model = args.display_model or os.environ.get("DISPLAY_MODEL") or model

    start = time.monotonic()
    answer = call_ollama_chat(
        host=str(ollama_cfg.get("host", "http://127.0.0.1:11434")),
        model=model,
        system_prompt=system_prompt,
        user_prompt=build_user_prompt(question, context),
        history=history,
        temperature=temperature,
        repeat_penalty=repeat_penalty,
        num_predict=num_predict,
        num_ctx=num_ctx,
        timeout=int(ollama_cfg.get("timeout_seconds", 720)),
    )
    duration_s = int(round(time.monotonic() - start))

    output_md = format_reply_markdown(
        model=display_model,
        answer=answer,
        duration_s=duration_s,
        citations=citations,
        history_used=len(history),
        encryption_key=encryption_key,
    )

    if args.output_file:
        out_path = Path(args.output_file)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(output_md, encoding="utf-8")
    else:
        print(output_md)
    return 0


if __name__ == "__main__":
    sys.exit(main())
