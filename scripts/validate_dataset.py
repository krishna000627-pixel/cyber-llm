"""Validate instruction-tuning JSONL datasets before fine-tuning."""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from pathlib import Path
from typing import Any


VALID_ROLES = frozenset({"system", "user", "assistant"})


def _validate_messages_record(record: dict[str, Any], line_no: int) -> tuple[str | None, str]:
    messages = record.get("messages")
    if not isinstance(messages, list) or len(messages) < 2:
        return f"Line {line_no}: 'messages' must be a list with at least 2 entries.", ""
    roles = []
    parts = []
    for idx, msg in enumerate(messages):
        if not isinstance(msg, dict):
            return f"Line {line_no}: message[{idx}] must be an object.", ""
        role = msg.get("role")
        content = msg.get("content")
        if role not in VALID_ROLES:
            return f"Line {line_no}: message[{idx}] has invalid role '{role}'.", ""
        if not isinstance(content, str) or not content.strip():
            return f"Line {line_no}: message[{idx}] content must be a non-empty string.", ""
        roles.append(role)
        parts.append(f"{role}:{content.strip()}")
    if "user" not in roles or "assistant" not in roles:
        return f"Line {line_no}: 'messages' must contain both 'user' and 'assistant'.", ""
    return None, "\n".join(parts)


def _validate_alpaca_record(record: dict[str, Any], line_no: int) -> tuple[str | None, str]:
    instruction = record.get("instruction")
    output = record.get("output")
    inp = record.get("input", "")
    if not isinstance(instruction, str) or not instruction.strip():
        return f"Line {line_no}: 'instruction' must be a non-empty string.", ""
    if not isinstance(output, str) or not output.strip():
        return f"Line {line_no}: 'output' must be a non-empty string.", ""
    if inp is not None and not isinstance(inp, str):
        return f"Line {line_no}: 'input' must be a string when present.", ""
    return None, f"{instruction.strip()}\n{(inp or '').strip()}\n{output.strip()}"


def validate_jsonl_file(path: Path) -> dict[str, Any]:
    if not path.is_file():
        return {"ok": False, "errors": [f"Dataset not found: {path}"], "count": 0}

    errors: list[str] = []
    seen_hashes: set[str] = set()
    duplicates = 0
    count = 0
    total_chars = 0

    for line_no, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
        line = raw.strip()
        if not line:
            continue
        try:
            record = json.loads(line)
        except json.JSONDecodeError as exc:
            errors.append(f"Line {line_no}: invalid JSON ({exc}).")
            continue
        if not isinstance(record, dict):
            errors.append(f"Line {line_no}: each line must be a JSON object.")
            continue

        if "messages" in record:
            err, fingerprint_src = _validate_messages_record(record, line_no)
        elif "instruction" in record or "output" in record:
            err, fingerprint_src = _validate_alpaca_record(record, line_no)
        else:
            err = f"Line {line_no}: expected 'messages' or 'instruction'/'output' keys."
            fingerprint_src = ""

        if err:
            errors.append(err)
            continue

        digest = hashlib.sha256(fingerprint_src.encode("utf-8")).hexdigest()
        if digest in seen_hashes:
            duplicates += 1
        seen_hashes.add(digest)
        count += 1
        total_chars += len(fingerprint_src)

    if count == 0 and not errors:
        errors.append("Dataset contains zero valid records.")

    return {
        "ok": len(errors) == 0,
        "path": str(path),
        "count": count,
        "duplicates": duplicates,
        "avg_chars": round(total_chars / count, 1) if count else 0.0,
        "errors": errors,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate JSONL SFT dataset.")
    parser.add_argument("dataset", nargs="?", default="datasets/sample_cyber_sft.jsonl")
    args = parser.parse_args(argv)

    result = validate_jsonl_file(Path(args.dataset))
    print(json.dumps(result, indent=2))
    return 0 if result["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
