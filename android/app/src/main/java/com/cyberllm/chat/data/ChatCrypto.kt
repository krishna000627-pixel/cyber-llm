package com.cyberllm.chat.data

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * End-to-end AES-256-GCM encryption matching scripts/crypto_utils.py.
 *
 * Wire format:
 *   User prompt:
 *     /cyber
 *     <!-- cyber-llm-enc:v1 -->
 *     <base64(nonce[12] || ciphertext || tag[16])>
 *   Assistant reply:
 *     <!-- cyber-llm-reply -->
 *     <!-- cyber-llm-enc:v1 -->
 *     <base64(nonce[12] || ciphertext || tag[16])>
 *
 * AAD is always UTF-8 bytes of "cyber-llm-enc:v1".
 */
object ChatCrypto {
    const val ENC_MARKER = "<!-- cyber-llm-enc:v1 -->"
    const val ENCRYPTED_ISSUE_TITLE = "Encrypted Chat"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_SIZE_BYTES = 32
    private const val NONCE_SIZE_BYTES = 12
    private const val TAG_BITS = 128
    private val AAD = "cyber-llm-enc:v1".toByteArray(StandardCharsets.UTF_8)
    private val secureRandom = SecureRandom()

    fun generateKeyBase64(): String {
        val key = ByteArray(KEY_SIZE_BYTES)
        secureRandom.nextBytes(key)
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    fun decodeKey(keyBase64: String?): ByteArray? {
        val cleaned = keyBase64?.filterNot { it.isWhitespace() }.orEmpty()
        if (cleaned.isEmpty()) return null
        return runCatching {
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            if (bytes.size == KEY_SIZE_BYTES) bytes else null
        }.getOrNull()
    }

    fun isValidKey(keyBase64: String?): Boolean = decodeKey(keyBase64) != null

    fun isEncryptedBody(body: String?): Boolean = body?.contains(ENC_MARKER) == true

    fun extractPayload(body: String?): String? {
        if (body == null) return null
        val idx = body.indexOf(ENC_MARKER)
        if (idx == -1) return null
        val payload = body.substring(idx + ENC_MARKER.length).filterNot { it.isWhitespace() }
        return payload.ifEmpty { null }
    }

    fun encryptString(plaintext: String, keyBase64: String): String {
        val keyBytes = decodeKey(keyBase64)
            ?: throw IllegalArgumentException("Invalid AES-256 encryption key (expected 32-byte Base64).")
        val nonce = ByteArray(NONCE_SIZE_BYTES)
        secureRandom.nextBytes(nonce)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(TAG_BITS, nonce)
        )
        cipher.updateAAD(AAD)
        val ctAndTag = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

        val combined = ByteArray(nonce.size + ctAndTag.size)
        System.arraycopy(nonce, 0, combined, 0, nonce.size)
        System.arraycopy(ctAndTag, 0, combined, nonce.size, ctAndTag.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptString(payloadBase64: String, keyBase64: String): String {
        val keyBytes = decodeKey(keyBase64)
            ?: throw IllegalArgumentException("Invalid AES-256 encryption key.")
        val cleaned = payloadBase64.filterNot { it.isWhitespace() }
        val combined = Base64.decode(cleaned, Base64.DEFAULT)
        if (combined.size < NONCE_SIZE_BYTES + 16) {
            throw IllegalArgumentException("Encrypted payload is too short.")
        }
        val nonce = combined.copyOfRange(0, NONCE_SIZE_BYTES)
        val ctAndTag = combined.copyOfRange(NONCE_SIZE_BYTES, combined.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(TAG_BITS, nonce)
        )
        cipher.updateAAD(AAD)
        val plain = cipher.doFinal(ctAndTag)
        return String(plain, StandardCharsets.UTF_8)
    }
}
