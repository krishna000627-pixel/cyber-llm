package com.cyberllm.chat.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("cyber_llm_prefs", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "chat_cache").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true }

    fun loadSettings(): RepoSettings {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<RepoSettings>(raw) }
        }
        // Migrate legacy v0.1/v0.2 keys seamlessly
        return RepoSettings(
            owner = prefs.getString(KEY_OWNER, "").orEmpty(),
            repo = prefs.getString(KEY_REPO, "").orEmpty(),
            token = prefs.getString(KEY_TOKEN, "").orEmpty(),
            modelLabel = prefs.getString(KEY_MODEL, ModelMode.DEEP.displayName)
                .orEmpty()
                .ifBlank { ModelMode.DEEP.displayName }
        )
    }

    fun saveSettings(settings: RepoSettings) {
        val clean = settings.copy(
            owner = settings.owner.trim(),
            repo = settings.repo.trim(),
            token = settings.token.trim(),
            modelLabel = settings.modelLabel.trim().ifBlank { settings.modeEnum.displayName }
        )
        prefs.edit()
            .putString(KEY_SETTINGS_JSON, json.encodeToString(clean))
            .putString(KEY_OWNER, clean.owner)
            .putString(KEY_REPO, clean.repo)
            .putString(KEY_TOKEN, clean.token)
            .putString(KEY_MODEL, clean.modelLabel)
            .apply()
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
        val raw = prefs.getString(KEY_ACTIVE_WAIT, null) ?: return null
        return runCatching { json.decodeFromString<ActiveWaitState>(raw) }.getOrNull()
    }

    fun saveActiveWait(state: ActiveWaitState?) {
        prefs.edit().apply {
            if (state == null) remove(KEY_ACTIVE_WAIT)
            else putString(KEY_ACTIVE_WAIT, json.encodeToString(state))
        }.apply()
    }

    // Instant-load local chat cache (threads + messages)
    fun loadCachedThreads(): List<ChatThread> {
        val file = File(cacheDir, "threads.json")
        if (!file.isFile) return emptyList()
        return runCatching { json.decodeFromString<List<ChatThread>>(file.readText()) }
            .getOrDefault(emptyList())
    }

    fun saveCachedThreads(threads: List<ChatThread>) {
        runCatching {
            File(cacheDir, "threads.json").writeText(json.encodeToString(threads))
        }
    }

    fun loadCachedMessages(issueNumber: Int): List<ChatMessage> {
        val file = File(cacheDir, "messages_$issueNumber.json")
        if (!file.isFile) return emptyList()
        return runCatching { json.decodeFromString<List<ChatMessage>>(file.readText()) }
            .getOrDefault(emptyList())
    }

    fun saveCachedMessages(issueNumber: Int, messages: List<ChatMessage>) {
        runCatching {
            File(cacheDir, "messages_$issueNumber.json").writeText(json.encodeToString(messages))
        }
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
