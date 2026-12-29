"""Unit tests for cyber-llm pipeline (stdlib unittest, zero network)."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path

from scripts.config_loader import load_config
from scripts.crypto_utils import (
    ENC_MARKER,
    EncryptionError,
    REPLY_MARKER,
    decrypt_message_envelope,
    generate_key_b64,
    is_encrypted_body,
    is_valid_key,
    wrap_encrypted_assistant,
    wrap_encrypted_user,
)
from scripts.export_modelfile import render_modelfile
from scripts.query_ollama import (
    build_user_prompt,
    clean_message_for_history,
    extract_prompt_options,
    format_reply_markdown,
    load_history_messages,
    split_reasoning_trace,
)
from scripts.rag_index import build_index, chunk_markdown
from scripts.rag_query import format_context, search_index
from scripts.validate_dataset import validate_jsonl_file


class TestPipeline(unittest.TestCase):
    def test_load_default_config(self) -> None:
        cfg = load_config("configs/default.yaml")
        self.assertEqual(cfg["project"]["ollama_model_name"], "cyber-llm")
        self.assertEqual(
            cfg["ollama"]["base_model"],
            "hf.co/fdtn-ai/Foundation-Sec-8B-Reasoning-Q4_K_M-GGUF:Q4_K_M",
        )
        self.assertEqual(cfg["rag"]["backend"], "tfidf")

    def test_split_reasoning_trace(self) -> None:
        thought, final = split_reasoning_trace(
            "<think>Check CWE-78 risk.</think>\nUse shell=False with an argument list."
        )
        self.assertEqual(thought, "Check CWE-78 risk.")
        self.assertEqual(final, "Use shell=False with an argument list.")
        thought2, final2 = split_reasoning_trace("Plain answer without tags.")
        self.assertEqual(thought2, "")
        self.assertEqual(final2, "Plain answer without tags.")

    def test_extract_prompt_options_and_history_clean(self) -> None:
        raw = '/cyber-fast <!-- cyber-opts: {"use_rag": false, "history_turns": 4, "mode": "fast", "temperature": 0.4} -->\nHi there'
        cleaned, opts = extract_prompt_options(raw)
        self.assertEqual(cleaned, "Hi there")
        self.assertEqual(opts["mode"], "fast")
        self.assertEqual(opts["temperature"], 0.4)
        self.assertEqual(opts["history_turns"], 4)
        self.assertFalse(opts["use_rag"])

        role, msg = clean_message_for_history(
            '<!-- cyber-llm-reply -->\n<!-- cyber-llm-meta: {"duration_s": 55} -->\n'
            '### cyber-llm Response (`8B`)\n\nFinal answer.\n\n'
            '<details><summary>Reasoning Trace</summary>\nsecret thought\n</details>'
        )
        self.assertEqual(role, "assistant")
        self.assertEqual(msg, "Final answer.")

        with tempfile.TemporaryDirectory() as tmp:
            hf = Path(tmp) / "history.json"
            hf.write_text(
                json.dumps([
                    {"role": "user", "content": "q1"},
                    {"role": "assistant", "content": "a1"},
                    {"role": "user", "content": "q2"},
                    {"role": "assistant", "content": "a2"},
                ]),
                encoding="utf-8",
            )
            hist = load_history_messages(hf, max_turns=1)
            self.assertEqual(len(hist), 2)
            self.assertEqual(hist[0]["content"], "q2")

        md = format_reply_markdown("8B", "<think>hmm</think>\nDone.", 42, ["- `a.md`"], 2)
        self.assertIn('"duration_s": 42', md)
        self.assertIn("Reasoning Trace", md)
        self.assertIn("RAG Sources Used", md)

    def test_sample_dataset_valid(self) -> None:
        res = validate_jsonl_file(Path("datasets/sample_cyber_sft.jsonl"))
        self.assertTrue(res["ok"], res["errors"])
        self.assertGreaterEqual(res["count"], 5)
        self.assertEqual(res["duplicates"], 0)

    def test_dataset_validation_errors_and_alpaca(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            bad = Path(tmp) / "bad.jsonl"
            bad.write_text(
                '{"instruction":"Explain XSS","output":"Escape output."}\n'
                '{"messages":[{"role":"user","content":"Only user"}]}\n'
                'not json\n',
                encoding="utf-8",
            )
            res = validate_jsonl_file(bad)
            self.assertFalse(res["ok"])
            self.assertEqual(res["count"], 1)
            self.assertEqual(len(res["errors"]), 2)

    def test_chunk_markdown_splits_headings_and_long_text(self) -> None:
        md = "# Title\n\n## Sec A\n" + ("word " * 80) + "\n## Sec B\nShort body."
        chunks = chunk_markdown(md, source="doc.md", chunk_size=150, overlap=30)
        self.assertGreaterEqual(len(chunks), 3)
        self.assertTrue(any(c["heading"] == "Sec B" for c in chunks))
        self.assertTrue(all(c["source"] == "doc.md" for c in chunks))

    def test_rag_index_and_query_roundtrip(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            index_path = Path(tmp) / "rag.db"
            stats = build_index(
                knowledge_dir=Path("knowledge"),
                index_path=index_path,
                backend="tfidf",
            )
            self.assertGreaterEqual(stats["documents"], 3)
            self.assertGreater(stats["chunks"], 0)

            hits = search_index(
                index_path=index_path,
                query="Argon2id password hashing",
                top_k=3,
            )
            self.assertTrue(hits)
            self.assertEqual(hits[0]["source"], "owasp-top-10.md")
            ctx = format_context(hits)
            prompt = build_user_prompt("How to hash passwords?", ctx)
            self.assertIn("RAG CONTEXT", prompt)
            self.assertIn("owasp-top-10.md", prompt)

    def test_export_modelfile(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "Modelfile"
            render_modelfile(
                template_path=Path("ollama/Modelfile.template"),
                system_prompt_path=Path("prompts/system_cyber.txt"),
                output_path=out,
                base_model="qwen2.5:1.5b",
                temperature=0.1,
                num_ctx=2048,
            )
            text = out.read_text(encoding="utf-8")
            self.assertIn("FROM qwen2.5:1.5b", text)
            self.assertIn("PARAMETER temperature 0.1", text)
            self.assertIn("PARAMETER num_ctx 2048", text)
            self.assertIn("cyber-llm", text)

    def test_sample_dataset_has_no_syntax_issues(self) -> None:
        lines = Path("datasets/sample_cyber_sft.jsonl").read_text(encoding="utf-8").splitlines()
        parsed = [json.loads(line) for line in lines if line.strip()]
        self.assertTrue(all("messages" in item for item in parsed))

    def test_e2e_crypto_roundtrip_and_tamper(self) -> None:
        key = generate_key_b64()
        other_key = generate_key_b64()
        self.assertTrue(is_valid_key(key))
        self.assertFalse(is_valid_key("not-a-key"))

        try:
            wrapped_user = wrap_encrypted_user(
                "Explain SSRF mitigation",
                key,
                opts={"mode": "fast", "use_rag": False},
                title="SSRF Mitigation",
            )
        except EncryptionError as exc:
            if "cryptography" in str(exc):
                self.skipTest("cryptography package not installed locally")
            raise

        self.assertTrue(wrapped_user.startswith("/cyber\n"))
        self.assertIn(ENC_MARKER, wrapped_user)
        self.assertNotIn("SSRF", wrapped_user)
        self.assertTrue(is_encrypted_body(wrapped_user))

        role, env = decrypt_message_envelope(wrapped_user, key)
        self.assertEqual(role, "user")
        self.assertEqual(env["text"], "Explain SSRF mitigation")
        self.assertEqual(env["title"], "SSRF Mitigation")
        self.assertEqual(env["opts"]["mode"], "fast")

        # Wrong key must fail
        with self.assertRaises(EncryptionError):
            decrypt_message_envelope(wrapped_user, other_key)

        # History helper decrypts cleanly
        h_role, h_text = clean_message_for_history(wrapped_user, encryption_key=key)
        self.assertEqual((h_role, h_text), ("user", "Explain SSRF mitigation"))

        # Encrypted assistant reply hides answer, reasoning, and sources
        reply_md = format_reply_markdown(
            "foundation-sec-8b-reasoning",
            "<think>Internal secret trace</think>\nBlock private IP ranges.",
            19,
            citations=["- `owasp-top-10.md` — SSRF (`0.90`)"],
            history_used=2,
            encryption_key=key,
        )
        self.assertTrue(reply_md.startswith(f"{REPLY_MARKER}\n{ENC_MARKER}\n"))
        self.assertNotIn("Block private IP", reply_md)
        self.assertNotIn("Internal secret trace", reply_md)

        r_role, r_env = decrypt_message_envelope(reply_md, key)
        self.assertEqual(r_role, "assistant")
        self.assertEqual(r_env["text"], "Block private IP ranges.")
        self.assertEqual(r_env["reasoning"], "Internal secret trace")
        self.assertEqual(r_env["duration_s"], 19)
        self.assertEqual(r_env["history_msgs"], 2)
        self.assertEqual(len(r_env["sources"]), 1)

        # Tampered payload must fail GCM authentication
        tampered = reply_md[:-4] + ("AAAA" if not reply_md.endswith("AAAA\n") else "BBBB") + "\n"
        with self.assertRaises(EncryptionError):
            decrypt_message_envelope(tampered, key)

        # Direct helper check
        wrapped_a = wrap_encrypted_assistant({"text": "ok"}, key)
        self.assertEqual(clean_message_for_history(wrapped_a, encryption_key=key), ("assistant", "ok"))


if __name__ == "__main__":
    unittest.main()
