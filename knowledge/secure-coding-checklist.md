# Secure Coding & GitHub Actions Checklist

## GitHub Actions Hardening
- Set explicit, minimal `permissions:` at the workflow or job level (start with `permissions: {}` or `contents: read`).
- Never interpolate untrusted event fields like `${{ github.event.issue.body }}`, `${{ github.event.comment.body }}`, or `${{ github.head_ref }}` directly inside `run:` shell commands. Assign them to `env:` variables and quote them safely.
- Avoid `pull_request_target` with checkout of untrusted PR code; if commenting on PRs, keep checkout strictly separated from secret-bearing jobs.
- Gate comment-triggered workflows by verifying `author_association` (`OWNER`, `MEMBER`, or `COLLABORATOR`) and ignore bot accounts to prevent infinite loops.
- Store credentials only in GitHub Secrets, never commit `.env` files, private keys, or raw model API tokens.

## Python & API Security
- Use `subprocess.run(args, shell=False, check=True)` instead of `os.system` or `shell=True`.
- Use `yaml.safe_load` instead of `yaml.load`.
- Set explicit HTTP request timeouts (`timeout=...`) on all outbound network calls.
- Validate uploaded/parsed file paths against a base directory (`Path.resolve().is_relative_to(base_dir)`) to prevent path traversal.
- Validate JSONL/dataset schemas strictly before feeding files to training jobs.
