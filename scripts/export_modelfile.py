"""Render an Ollama Modelfile from ollama/Modelfile.template."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from scripts.config_loader import load_config


def render_modelfile(
    template_path: Path,
    system_prompt_path: Path,
    output_path: Path,
    base_model: str,
    temperature: float = 0.2,
    num_ctx: int = 4096,
) -> Path:
    template = template_path.read_text(encoding="utf-8")
    system_prompt = system_prompt_path.read_text(encoding="utf-8").strip()

    rendered = (
        template.replace("{{BASE_MODEL}}", base_model)
        .replace("{{TEMPERATURE}}", str(temperature))
        .replace("{{NUM_CTX}}", str(num_ctx))
        .replace("{{SYSTEM_PROMPT}}", system_prompt)
    )
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text(rendered, encoding="utf-8")
    return output_path


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate Ollama Modelfile.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--base-model", default=None, help="Ollama tag or path to .gguf file")
    parser.add_argument("--output", default=None)
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    ollama_cfg = cfg.get("ollama", {})
    paths_cfg = cfg.get("paths", {})

    out = render_modelfile(
        template_path=Path(paths_cfg.get("modelfile_template", "ollama/Modelfile.template")),
        system_prompt_path=Path(paths_cfg.get("system_prompt", "prompts/system_cyber.txt")),
        output_path=Path(args.output or paths_cfg.get("modelfile_output", "build/Modelfile")),
        base_model=args.base_model or str(ollama_cfg.get("base_model", "qwen2.5:3b")),
        temperature=float(ollama_cfg.get("temperature", 0.2)),
        num_ctx=int(ollama_cfg.get("num_ctx", 4096)),
    )
    print(f"Wrote Modelfile to {out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
