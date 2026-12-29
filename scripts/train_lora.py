"""LoRA / QLoRA fine-tuning script for cyber-llm.

Automatically uses 4-bit QLoRA when CUDA + bitsandbytes are available and requested,
or falls back to CPU-friendly LoRA (for small models on GitHub-hosted runners).
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any

from scripts.config_loader import load_config
from scripts.validate_dataset import validate_jsonl_file


def _record_to_text(record: dict[str, Any], tokenizer: Any) -> str:
    if "messages" in record:
        messages = record["messages"]
    else:
        instruction = record["instruction"].strip()
        inp = (record.get("input") or "").strip()
        user_content = f"{instruction}\n\n{inp}" if inp else instruction
        messages = [
            {"role": "user", "content": user_content},
            {"role": "assistant", "content": record["output"].strip()},
        ]

    if hasattr(tokenizer, "apply_chat_template") and getattr(tokenizer, "chat_template", None):
        return tokenizer.apply_chat_template(
            messages, tokenize=False, add_generation_prompt=False
        )
    return "\n\n".join(f"### {m['role'].capitalize()}\n{m['content']}" for m in messages)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Fine-tune a LoRA adapter for cyber-llm.")
    parser.add_argument("--config", default="configs/default.yaml")
    parser.add_argument("--base-model", default=None)
    parser.add_argument("--dataset", default=None)
    parser.add_argument("--output-dir", default=None)
    parser.add_argument("--max-steps", type=int, default=None)
    parser.add_argument("--epochs", type=float, default=None)
    parser.add_argument("--use-qlora", action="store_true")
    parser.add_argument("--dry-run", action="store_true", help="Validate config & dataset without loading PyTorch.")
    args = parser.parse_args(argv)

    cfg = load_config(args.config)
    train_cfg = cfg.get("training", {})

    base_model = args.base_model or str(train_cfg.get("base_model", "Qwen/Qwen2.5-0.5B-Instruct"))
    dataset_path = Path(args.dataset or train_cfg.get("dataset_path", "datasets/sample_cyber_sft.jsonl"))
    output_dir = Path(args.output_dir or train_cfg.get("output_dir", "build/lora-adapter"))
    max_seq_length = int(train_cfg.get("max_seq_length", 512))
    epochs = float(args.epochs if args.epochs is not None else train_cfg.get("num_train_epochs", 1))
    batch_size = int(train_cfg.get("per_device_train_batch_size", 1))
    grad_accum = int(train_cfg.get("gradient_accumulation_steps", 4))
    lr = float(train_cfg.get("learning_rate", 2e-4))
    lora_r = int(train_cfg.get("lora_r", 8))
    lora_alpha = int(train_cfg.get("lora_alpha", 16))
    lora_dropout = float(train_cfg.get("lora_dropout", 0.05))
    max_steps = int(args.max_steps if args.max_steps is not None else train_cfg.get("max_steps", -1))
    want_qlora = bool(args.use_qlora or train_cfg.get("use_qlora", False))

    validation = validate_jsonl_file(dataset_path)
    if not validation["ok"]:
        print("Dataset validation failed:", file=sys.stderr)
        print(json.dumps(validation, indent=2), file=sys.stderr)
        return 1

    if args.dry_run:
        print(
            json.dumps(
                {
                    "dry_run": True,
                    "base_model": base_model,
                    "dataset": validation,
                    "output_dir": str(output_dir),
                    "use_qlora": want_qlora,
                    "max_steps": max_steps,
                    "epochs": epochs,
                },
                indent=2,
            )
        )
        return 0

    try:
        import torch
        from datasets import Dataset
        from peft import LoraConfig, get_peft_model, prepare_model_for_kbit_training
        from transformers import (
            AutoModelForCausalLM,
            AutoTokenizer,
            DataCollatorForLanguageModeling,
            Trainer,
            TrainingArguments,
        )
    except ImportError as exc:
        print(
            f"Missing training dependency: {exc}. "
            "Install requirements-train.txt before running training.",
            file=sys.stderr,
        )
        return 1

    has_cuda = torch.cuda.is_available()
    use_qlora = want_qlora and has_cuda
    print(f"Starting LoRA training | model={base_model} | cuda={has_cuda} | qlora={use_qlora}")

    tokenizer = AutoTokenizer.from_pretrained(base_model, use_fast=True)
    if tokenizer.pad_token is None:
        tokenizer.pad_token = tokenizer.eos_token

    model_kwargs: dict[str, Any] = {}
    if use_qlora:
        from transformers import BitsAndBytesConfig

        model_kwargs["quantization_config"] = BitsAndBytesConfig(
            load_in_4bit=True,
            bnb_4bit_quant_type="nf4",
            bnb_4bit_compute_dtype=torch.bfloat16 if torch.cuda.is_bf16_supported() else torch.float16,
            bnb_4bit_use_double_quant=True,
        )
        model_kwargs["device_map"] = "auto"
    elif has_cuda:
        model_kwargs["torch_dtype"] = torch.bfloat16 if torch.cuda.is_bf16_supported() else torch.float16
        model_kwargs["device_map"] = "auto"
    else:
        model_kwargs["torch_dtype"] = torch.float32

    model = AutoModelForCausalLM.from_pretrained(base_model, **model_kwargs)
    model.config.use_cache = False
    if use_qlora:
        model = prepare_model_for_kbit_training(model)

    lora_config = LoraConfig(
        r=lora_r,
        lora_alpha=lora_alpha,
        lora_dropout=lora_dropout,
        bias="none",
        task_type="CAUSAL_LM",
        target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"],
    )
    model = get_peft_model(model, lora_config)
    model.print_trainable_parameters()

    raw_records = [
        json.loads(line)
        for line in dataset_path.read_text(encoding="utf-8").splitlines()
        if line.strip()
    ]
    texts = [_record_to_text(rec, tokenizer) for rec in raw_records]
    ds = Dataset.from_dict({"text": texts})

    def tokenize_fn(batch: dict[str, list[str]]) -> dict[str, Any]:
        return tokenizer(
            batch["text"],
            truncation=True,
            max_length=max_seq_length,
            padding="max_length",
        )

    tokenized = ds.map(tokenize_fn, batched=True, remove_columns=["text"])

    output_dir.mkdir(parents=True, exist_ok=True)
    training_args = TrainingArguments(
        output_dir=str(output_dir / "checkpoints"),
        num_train_epochs=epochs,
        max_steps=max_steps,
        per_device_train_batch_size=batch_size,
        gradient_accumulation_steps=grad_accum,
        learning_rate=lr,
        logging_steps=1,
        save_strategy="no",
        fp16=has_cuda and not torch.cuda.is_bf16_supported(),
        bf16=has_cuda and torch.cuda.is_bf16_supported(),
        use_cpu=not has_cuda,
        report_to=[],
    )

    trainer = Trainer(
        model=model,
        args=training_args,
        train_dataset=tokenized,
        data_collator=DataCollatorForLanguageModeling(tokenizer=tokenizer, mlm=False),
    )
    train_result = trainer.train()

    model.save_pretrained(str(output_dir))
    tokenizer.save_pretrained(str(output_dir))
    metrics_path = output_dir / "train_metrics.json"
    metrics_path.write_text(
        json.dumps(
            {
                "base_model": base_model,
                "cuda": has_cuda,
                "qlora": use_qlora,
                "samples": len(raw_records),
                "metrics": train_result.metrics,
            },
            indent=2,
        ),
        encoding="utf-8",
    )
    print(f"Saved LoRA adapter and metrics to {output_dir}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
