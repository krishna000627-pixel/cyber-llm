"""Configuration loader with optional PyYAML support and stdlib fallback."""

from __future__ import annotations

from pathlib import Path
from typing import Any

DEFAULT_CONFIG_PATH = Path("configs/default.yaml")


def _parse_scalar(raw: str) -> Any:
    value = raw.strip()
    if value == "" or value.lower() in {"null", "none", "~"}:
        return None
    if value.lower() == "true":
        return True
    if value.lower() == "false":
        return False
    if (value.startswith('"') and value.endswith('"')) or (
        value.startswith("'") and value.endswith("'")
    ):
        return value[1:-1]
    try:
        return int(value)
    except ValueError:
        pass
    try:
        return float(value)
    except ValueError:
        pass
    return value


def _minimal_yaml_load(text: str) -> dict[str, Any]:
    """Parse simple 2-level nested YAML mappings when PyYAML isn't installed."""
    root: dict[str, Any] = {}
    current_section: dict[str, Any] | None = None

    for raw_line in text.splitlines():
        stripped = raw_line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        indent = len(raw_line) - len(raw_line.lstrip(" "))
        if ":" not in stripped:
            continue
        key, _, rest = stripped.partition(":")
        key = key.strip()
        val_str = rest.strip()
        if " #" in val_str and not (
            val_str.startswith('"') or val_str.startswith("'")
        ):
            val_str = val_str.split(" #", 1)[0].strip()

        if indent == 0:
            if val_str == "":
                section: dict[str, Any] = {}
                root[key] = section
                current_section = section
            else:
                root[key] = _parse_scalar(val_str)
                current_section = None
        elif current_section is not None:
            current_section[key] = _parse_scalar(val_str)

    return root


def load_config(path: str | Path | None = None) -> dict[str, Any]:
    cfg_path = Path(path) if path else DEFAULT_CONFIG_PATH
    if not cfg_path.is_file():
        raise FileNotFoundError(f"Config file not found: {cfg_path}")
    text = cfg_path.read_text(encoding="utf-8")
    try:
        import yaml  # type: ignore

        loaded = yaml.safe_load(text)
        if not isinstance(loaded, dict):
            raise ValueError(f"Expected mapping in {cfg_path}")
        return loaded
    except ImportError:
        return _minimal_yaml_load(text)
