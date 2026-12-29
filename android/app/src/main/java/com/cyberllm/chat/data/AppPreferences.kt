package com.cyberllm.chat.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("cyber_llm_prefs", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "chat_cache").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true }

    private fun readEncryptedString(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        if (!LocalCrypto.isEncrypted(raw)) {
            // Migrate legacy plaintext entry into Android Keystore ciphertext
            runCatching {
                prefs.edit().putString(key, LocalCrypto.encrypt(raw)).apply()
            }
            return raw
        }
        return LocalCrypto.decryptOrNull(raw)
    }

    private fun writeEncryptedString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key)
            else {
                val enc = runCatching { LocalCrypto.encrypt(value) }.getOrNull()
                if (enc != null) putString(key, enc)
            }
        }.apply()
    }

    private fun readEncryptedFile(file: File): String? {
        if (!file.isFile) return null
        val raw = runCatching { file.readText() }.getOrNull() ?: return null
        if (!LocalCrypto.isEncrypted(raw)) {
            // Migrate legacy plaintext cache file in place
            runCatching { file.writeText(LocalCrypto.encrypt(raw)) }
            return raw
        }
        return LocalCrypto.decryptOrNull(raw)
    }

    private fun writeEncryptedFile(file: File, value: String) {
        runCatching {
            file.writeText(LocalCrypto.encrypt(value))
        }
    }

    fun loadSettings(): RepoSettings {
        val raw = readEncryptedString(KEY_SETTINGS_JSON)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val decoded = json.decodeFromString<RepoSettings>(raw)
                // Remove legacy plaintext mirror keys if still present
                clearLegacyPlaintextKeys()
                return decoded
            }
        }
        // Migrate legacy v0.1/v0.2 plaintext keys seamlessly into encrypted settings JSON
        val legacy = RepoSettings(
            owner = prefs.getString(KEY_OWNER, "").orEmpty(),
            repo = prefs.getString(KEY_REPO, "").orEmpty(),
            token = prefs.getString(KEY_TOKEN, "").orEmpty(),
            modelLabel = prefs.getString(KEY_MODEL, ModelMode.DEEP.displayName)
                .orEmpty()
                .ifBlank { ModelMode.DEEP.displayName }
        )
        if (legacy.owner.isNotBlank() || legacy.repo.isNotBlank() || legacy.token.isNotBlank()) {
            saveSettings(legacy)
        }
        return legacy
    }

    fun saveSettings(settings: RepoSettings) {
        val clean = settings.copy(
            owner = settings.owner.trim(),
            repo = settings.repo.trim(),
            token = settings.token.trim(),
            chatEncryptionKey = settings.chatEncryptionKey.filterNot { it.isWhitespace() },
            modelLabel = settings.modelLabel.trim().ifBlank { settings.modeEnum.displayName }
        )
        writeEncryptedString(KEY_SETTINGS_JSON, json.encodeToString(clean))
        clearLegacyPlaintextKeys()
    }

    private fun clearLegacyPlaintextKeys() {
        if (prefs.contains(KEY_OWNER) || prefs.contains(KEY_REPO) ||
            prefs.contains(KEY_TOKEN) || prefs.contains(KEY_MODEL)
        ) {
            prefs.edit()
                .remove(KEY_OWNER)
                .remove(KEY_REPO)
                .remove(KEY_TOKEN)
                .remove(KEY_MODEL)
                .apply()
        }
    }

    fun loadLastIssueNumber(): Int? {
        val num = prefs.getInt(KEY_LAST_ISSUE, -1)
        return if (num > 0) num else null
    }

    fun saveLastIssueNumber(issueNumber: Int?) {
        prefs.edit().apply {
            if (issueNumber != null && issueNumber > 0) putInt(KEY_LAST_ISSUE, issueNumber)
            else remove(KEY_LAST_ISSUE)
        }.apply()
    }

    // Active run timer persistence so closing & reopening the app keeps exact elapsed time
    fun loadActiveWait(): ActiveWaitState? {
        val raw = readEncryptedString(KEY_ACTIVE_WAIT) ?: return null
        return runCatching { json.decodeFromString<ActiveWaitState>(raw) }.getOrNull()
    }

    fun saveActiveWait(state: ActiveWaitState?) {
        if (state == null) writeEncryptedString(KEY_ACTIVE_WAIT, null)
        else writeEncryptedString(KEY_ACTIVE_WAIT, json.encodeToString(state))
    }

    // Instant-load local chat cache (Android Keystore AES-256-GCM encrypted)
    fun loadCachedThreads(): List<ChatThread> {
        val raw = readEncryptedFile(File(cacheDir, "threads.json")) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ChatThread>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveCachedThreads(threads: List<ChatThread>) {
        writeEncryptedFile(File(cacheDir, "threads.json"), json.encodeToString(threads))
    }

    fun loadCachedMessages(issueNumber: Int): List<ChatMessage> {
        val raw = readEncryptedFile(File(cacheDir, "messages_$issueNumber.json")) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ChatMessage>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveCachedMessages(issueNumber: Int, messages: List<ChatMessage>) {
        writeEncryptedFile(File(cacheDir, "messages_$issueNumber.json"), json.encodeToString(messages))
    }

    fun deleteCachedMessages(issueNumber: Int) {
        runCatching { File(cacheDir, "messages_$issueNumber.json").delete() }
    }

    fun clearChatCache() {
        runCatching {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    private companion object {
        const val KEY_SETTINGS_JSON = "settings_json_v3"
        const val KEY_OWNER = "github_owner"
        const val KEY_REPO = "github_repo"
        const val KEY_TOKEN = "github_pat"
        const val KEY_MODEL = "model_label"
        const val KEY_LAST_ISSUE = "last_issue_number"
        const val KEY_ACTIVE_WAIT = "active_wait_state"
    }
}
