# cyber-llm

A custom defensive cybersecurity LLM starter combining **Ollama**, **local RAG**, and **LoRA/QLoRA fine-tuning**, wired directly to **GitHub Actions**.

It runs out of the box on **GitHub-hosted runners (`ubuntu-latest`)** and can switch to your own PC/GPU **self-hosted runner** later by changing one repository variable (`RUNNER_LABEL`).

## How It Works

```text
GitHub Trigger (workflow_dispatch / Issue / PR comment: /cyber ...)
        │
        ▼
GitHub Actions Runner (default: ubuntu-latest | optional: self-hosted)
        ├── Builds local SQLite RAG index from knowledge/*.md
        ├── Starts Ollama & creates custom `cyber-llm` model from Modelfile
        ├── Queries `cyber-llm` with top-k RAG context
        └── Posts Markdown reply to Issue / PR / Job Summary + uploads artifact
```

## Important Note About GitHub-Hosted Runners ("GitHub Computer")

GitHub's free `ubuntu-latest` VMs are **CPU-only and ephemeral**:
- **Private repos (Free plan):** 2 vCPU, 7 GB RAM, ~14 GB free disk, 2,000 Actions minutes/month.
- **Public repos:** 4 vCPU, 16 GB RAM (free minutes, but **always review security controls** so strangers cannot trigger jobs).

Because of this:
- Default **Ollama model** is Cisco's **`Foundation-Sec-8B-Reasoning`** (`hf.co/fdtn-ai/Foundation-Sec-8B-Reasoning-Q4_K_M-GGUF:Q4_K_M`, **4.58 GiB** Q4_K_M — purpose-built for cybersecurity reasoning, threat triage, CVE/MITRE mapping, and fits comfortably in 16 GB public GitHub runners). Swap to `qwen2.5:3b` or `qwen2.5:1.5b` for faster replies / 7 GB private runners.
- Default **LoRA base model** is `Qwen/Qwen2.5-0.5B-Instruct` with small `max_steps` for CPU smoke-test training.
- RAG defaults to zero-dependency **`tfidf`** (builds in `<1s`, matches CVE/CWE IDs and flags accurately). Switch to `ollama` (`nomic-embed-text`) anytime for dense semantic embeddings.
- Outputs (RAG index, replies, LoRA adapters) are saved as **GitHub Actions Artifacts** because runner disk resets after each job.

## Repository Layout

| Path | Purpose |
| --- | --- |
| `.github/workflows/ci.yml` | Validates YAML, JSONL datasets, Python syntax, unit tests, and trainer dry-run |
| `.github/workflows/cyber-query.yml` | Runs Ollama + RAG on `workflow_dispatch`, Issue `/cyber ...`, or PR comment `/cyber ...` |
| `.github/workflows/rag-index.yml` | Rebuilds `build/rag_index.db` when `knowledge/` changes and uploads artifact |
| `.github/workflows/lora-train.yml` | Validates dataset, runs LoRA/QLoRA training, uploads adapter artifact |
| `.github/workflows/android-build.yml` | Builds the native Kotlin Android chat app (`cyber-llm-chat-debug.apk`) |
| `android/` | Native Kotlin + Jetpack Compose Android chat app connected to GitHub Issues & Actions |
| `configs/default.yaml` | Central configuration for Ollama, RAG, LoRA, and file paths |
| `knowledge/` | Defensive security docs indexed for RAG (add your own Markdown notes here) |
| `datasets/sample_cyber_sft.jsonl` | Sample instruction-tuning JSONL dataset (messages format) |
| `prompts/system_cyber.txt` | Defensive cybersecurity analyst system prompt |
| `ollama/Modelfile.template` | Template used to create the custom `cyber-llm` Ollama model |
| `scripts/` | Python CLI tools for indexing, querying, validation, Modelfile export, and LoRA training |
| `tests/test_pipeline.py` | Unit tests (runs offline with stdlib `unittest`) |

## Quick Setup (GitHub)

1. Create a **private** GitHub repository (recommended).
2. Push this folder:
   ```bash
   git remote add origin https://github.com/<you>/cyber-llm.git
   git branch -M main
   git push -u origin main
   ```
3. In your GitHub repo, open **Actions**:
   - **CI** runs automatically on push.
   - **RAG Index** runs automatically when files in `knowledge/` change.
   - **Cyber LLM Query** → click **Run workflow**, enter a defensive security question, and read the reply in the **Job Summary** (or open an Issue / comment on a PR starting with `/cyber ...`).
   - **LoRA Fine-Tune** → click **Run workflow**, keep `max_steps` small (`5`–`10`) on CPU runners, and download the `lora-adapter-<run_id>` artifact.

## Upgrading to Your Own PC / GPU Later

1. Register a self-hosted runner in **Settings → Actions → Runners** (keep the repo **private**).
2. Set a repository variable in **Settings → Secrets and variables → Actions → Variables**:
   - `RUNNER_LABEL` = `self-hosted`
3. Update `configs/default.yaml` (e.g., `ollama.base_model: qwen2.5-coder:7b`, `training.base_model: Qwen/Qwen2.5-7B-Instruct`, `training.use_qlora: true`).

## Local Verification (Zero GPU / Offline)

```bash
python3 -m scripts.validate_dataset datasets/sample_cyber_sft.jsonl
python3 -m scripts.rag_index --backend tfidf
python3 -m scripts.rag_query --query "GitHub Actions command injection"
python3 -m scripts.export_modelfile --base-model qwen2.5:3b
python3 -m scripts.train_lora --dry-run
python3 -m unittest discover -s tests -v
```

## Security Controls Built In

- Minimal explicit `permissions:` per workflow.
- All untrusted Issue/PR/input text is passed via `env:` and read from `os.environ` (no `${{ ... }}` shell injection inside `run:`).
- Issue/PR comment triggers allow only `OWNER`, `MEMBER`, or `COLLABORATOR` accounts and skip bot comments to prevent loops.
- Customizable system prompt in `prompts/system_cyber.txt` (edit freely to adjust behavior and formatting).
