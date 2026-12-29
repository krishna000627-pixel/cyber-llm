"""AES-256-GCM end-to-end encryption helpers shared with the Cyber LLM Android app.

Wire format (GitHub Issue / Comment body):
- User prompt:
    /cyber
    <!-- cyber-llm-enc:v1 -->
    <base64(nonce[12] || ciphertext || tag[16])>
- Assistant reply:
    <!-- cyber-llm-reply -->
    <!-- cyber-llm-enc:v1 -->
    <base64(nonce[12] || ciphertext || tag[16])>

AAD is always UTF-8 bytes of "cyber-llm-enc:v1".
"""

from __future__ import annotations

import base64
import binascii
import json
import os
from typing import Any

ENC_MARKER = "<!-- cyber-llm-enc:v1 -->"
REPLY_MARKER = "<!-- cyber-llm-reply -->"
AAD = b"cyber-llm-enc:v1"
KEY_SIZE = 32
NONCE_SIZE = 12


class EncryptionError(RuntimeError):
    """Raised when encryption/decryption fails or key configuration is invalid."""


def _load_aesgcm() -> Any:
    try:
        from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    except ImportError as exc:
        raise EncryptionError(
            "The 'cryptography' package is required for chat encryption. "
            "Install it with: pip install cryptography"
        ) from exc
    return AESGCM


def generate_key_b64() -> str:
    """Generate a random 256-bit AES key encoded as single-line Base64."""
    return base64.b64encode(os.urandom(KEY_SIZE)).decode("ascii")


def decode_key(key_b64: str) -> bytes:
    """Decode and validate a Base64-encoded 32-byte AES-256 key."""
    cleaned = "".join((key_b64 or "").split())
    if not cleaned:
        raise EncryptionError("CHAT_ENCRYPTION_KEY is empty.")
    try:
        raw = base64.b64decode(cleaned, validate=True)
    except (binascii.Error, ValueError) as exc:
        raise EncryptionError("CHAT_ENCRYPTION_KEY is not valid Base64.") from exc
    if len(raw) != KEY_SIZE:
        raise EncryptionError(
            f"CHAT_ENCRYPTION_KEY must decode to {KEY_SIZE} bytes (got {len(raw)})."
        )
    return raw


def is_valid_key(key_b64: str | None) -> bool:
    if not key_b64:
        return False
    try:
        decode_key(key_b64)
        return True
    except EncryptionError:
        return False


def encrypt_bytes(plaintext: bytes, key_b64: str) -> str:
    """Encrypt bytes using AES-256-GCM and return Base64(nonce || ciphertext || tag)."""
    aesgcm_cls = _load_aesgcm()
    key = decode_key(key_b64)
    nonce = os.urandom(NONCE_SIZE)
    ct_and_tag = aesgcm_cls(key).encrypt(nonce, plaintext, AAD)
    return base64.b64encode(nonce + ct_and_tag).decode("ascii")


def decrypt_bytes(payload_b64: str, key_b64: str) -> bytes:
    """Decrypt Base64(nonce || ciphertext || tag) using AES-256-GCM."""
    aesgcm_cls = _load_aesgcm()
    key = decode_key(key_b64)
    cleaned = "".join((payload_b64 or "").split())
    if not cleaned:
        raise EncryptionError("Encrypted payload is empty.")
    try:
        raw = base64.b64decode(cleaned, validate=True)
    except (binascii.Error, ValueError) as exc:
        raise EncryptionError("Encrypted payload is not valid Base64.") from exc
    if len(raw) < NONCE_SIZE + 16:
        raise EncryptionError("Encrypted payload is too short.")
    nonce = raw[:NONCE_SIZE]
    ct_and_tag = raw[NONCE_SIZE:]
    try:
        return aesgcm_cls(key).decrypt(nonce, ct_and_tag, AAD)
    except Exception as exc:
        raise EncryptionError("Failed to decrypt payload (wrong key or corrupted data).") from exc


def encrypt_json(obj: dict[str, Any], key_b64: str) -> str:
    raw = json.dumps(obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    return encrypt_bytes(raw, key_b64)


def decrypt_json(payload_b64: str, key_b64: str) -> dict[str, Any]:
    raw = decrypt_bytes(payload_b64, key_b64)
    try:
        parsed = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise EncryptionError("Decrypted payload is not valid JSON.") from exc
    if not isinstance(parsed, dict):
        raise EncryptionError("Decrypted payload JSON must be an object.")
    return parsed


def is_encrypted_body(body: str) -> bool:
    return ENC_MARKER in (body or "")


def extract_encrypted_payload(body: str) -> str | None:
    text = body or ""
    idx = text.find(ENC_MARKER)
    if idx == -1:
        return None
    payload = text[idx + len(ENC_MARKER) :].strip()
    return "".join(payload.split()) or None


def wrap_encrypted_user(
    text: str,
    key_b64: str,
    opts: dict[str, Any] | None = None,
    title: str | None = None,
) -> str:
    envelope: dict[str, Any] = {
        "v": 1,
        "type": "user",
        "text": text,
    }
    if opts:
        envelope["opts"] = opts
    if title:
        envelope["title"] = title
    payload_b64 = encrypt_json(envelope, key_b64)
    return f"/cyber\n{ENC_MARKER}\n{payload_b64}\n"


def wrap_encrypted_assistant(payload: dict[str, Any], key_b64: str) -> str:
    envelope = {"v": 1, "type": "assistant", **payload}
    payload_b64 = encrypt_json(envelope, key_b64)
    return f"{REPLY_MARKER}\n{ENC_MARKER}\n{payload_b64}\n"


def decrypt_message_envelope(body: str, key_b64: str) -> tuple[str, dict[str, Any]]:
    """Decrypt an encrypted GitHub issue/comment body into (role, envelope_dict)."""
    payload_b64 = extract_encrypted_payload(body)
    if not payload_b64:
        raise EncryptionError("Message is missing encrypted payload after marker.")
    data = decrypt_json(payload_b64, key_b64)
    is_reply = (body or "").lstrip().startswith(REPLY_MARKER)
    role = "assistant" if is_reply or data.get("type") == "assistant" else "user"
    return role, data
