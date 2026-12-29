package com.cyberllm.chat.data

import android.content.Context

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("cyber_llm_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): RepoSettings = RepoSettings(
        owner = prefs.getString(KEY_OWNER, "").orEmpty(),
        repo = prefs.getString(KEY_REPO, "").orEmpty(),
        token = prefs.getString(KEY_TOKEN, "").orEmpty(),
        modelLabel = prefs.getString(KEY_MODEL, "foundation-sec-8b-reasoning").orEmpty()
            .ifBlank { "foundation-sec-8b-reasoning" }
    )

    fun saveSettings(settings: RepoSettings) {
        prefs.edit()
            .putString(KEY_OWNER, settings.owner.trim())
            .putString(KEY_REPO, settings.repo.trim())
            .putString(KEY_TOKEN, settings.token.trim())
            .putString(KEY_MODEL, settings.modelLabel.trim().ifBlank { "foundation-sec-8b-reasoning" })
            .apply()
    }

    fun loadLastIssueNumber(): Int? {
        val num = prefs.getInt(KEY_LAST_ISSUE, -1)
        return if (num > 0) num else null
    }

    fun saveLastIssueNumber(issueNumber: Int?) {
        prefs.edit().apply {
            if (issueNumber != null && issueNumber > 0) {
                putInt(KEY_LAST_ISSUE, issueNumber)
            } else {
                remove(KEY_LAST_ISSUE)
            }
        }.apply()
    }

    private companion object {
        const val KEY_OWNER = "github_owner"
        const val KEY_REPO = "github_repo"
        const val KEY_TOKEN = "github_pat"
        const val KEY_MODEL = "model_label"
        const val KEY_LAST_ISSUE = "last_issue_number"
    }
}
