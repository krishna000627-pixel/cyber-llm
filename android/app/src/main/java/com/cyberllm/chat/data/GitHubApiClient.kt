package com.cyberllm.chat.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class GitHubApiException(val code: Int, message: String) : IOException(message)

class GitHubApiClient {
    private val json = Json { ignoreUnknownKeys = true }

    private fun enc(segment: String): String =
        URLEncoder.encode(segment.trim(), StandardCharsets.UTF_8.name())

    private fun repoPath(settings: RepoSettings): String {
        val owner = settings.owner.trim()
        val repo = settings.repo.trim()
        if (owner.isEmpty() || repo.isEmpty() || owner.contains('/') || repo.contains('/')) {
            throw GitHubApiException(400, "Enter a valid GitHub owner and repository name.")
        }
        return "/repos/${enc(owner)}/${enc(repo)}"
    }

    private suspend fun request(
        settings: RepoSettings,
        method: String,
        path: String,
        body: String? = null
    ): String = withContext(Dispatchers.IO) {
        if (settings.token.isBlank()) {
            throw GitHubApiException(401, "Missing GitHub Personal Access Token.")
        }
        val url = URL("https://api.github.com$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Authorization", "Bearer ${settings.token.trim()}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "cyber-llm-android")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { out ->
                    out.write(body.toByteArray(StandardCharsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val hint = when (code) {
                    401 -> "Invalid or expired GitHub token (401)."
                    403 -> "Token lacks required permission — grant Issues: Read & write and Actions: Read (403)."
                    404 -> "Repository or issue not found — check owner/repo and token access (404)."
                    else -> {
                        val apiMsg = runCatching {
                            json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.contentOrNull
                        }.getOrNull()
                        apiMsg?.let { "GitHub API ($code): $it" } ?: "GitHub API error ($code)."
                    }
                }
                throw GitHubApiException(code, hint)
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun testConnection(settings: RepoSettings): RepoInfo {
        val raw = request(settings, "GET", repoPath(settings))
        val obj = json.parseToJsonElement(raw).jsonObject
        return RepoInfo(
            fullName = obj["full_name"]?.jsonPrimitive?.contentOrNull
                ?: "${settings.owner}/${settings.repo}",
            isPrivate = obj["private"]?.jsonPrimitive?.booleanOrNull ?: true,
            defaultBranch = obj["default_branch"]?.jsonPrimitive?.contentOrNull ?: "main"
        )
    }

    suspend fun listThreads(settings: RepoSettings): List<ChatThread> {
        val raw = request(
            settings,
            "GET",
            "${repoPath(settings)}/issues?state=open&sort=updated&direction=desc&per_page=30"
        )
        val array = json.parseToJsonElement(raw).jsonArray
        return array.mapNotNull { item ->
            val obj = item.jsonObject
            if (obj.containsKey("pull_request")) return@mapNotNull null
            val number = obj["number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            ChatThread(
                number = number,
                title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Chat #$number",
                updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                commentsCount = obj["comments"]?.jsonPrimitive?.intOrNull ?: 0,
                htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        }
    }

    suspend fun createThread(settings: RepoSettings, firstPrompt: String): ChatThread {
        val payload = buildJsonObject {
            put("title", ReplyParser.formatTitle(firstPrompt))
            put("body", ReplyParser.formatUserCommand(firstPrompt))
        }.toString()
        val raw = request(settings, "POST", "${repoPath(settings)}/issues", payload)
        val obj = json.parseToJsonElement(raw).jsonObject
        return ChatThread(
            number = obj["number"]?.jsonPrimitive?.intOrNull
                ?: throw GitHubApiException(500, "Created issue missing number."),
            title = obj["title"]?.jsonPrimitive?.contentOrNull ?: ReplyParser.formatTitle(firstPrompt),
            updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            commentsCount = 0,
            htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        )
    }

    suspend fun getThreadMessages(settings: RepoSettings, issueNumber: Int): List<ChatMessage> {
        val base = repoPath(settings)
        val issueRaw = request(settings, "GET", "$base/issues/$issueNumber")
        val issueObj = json.parseToJsonElement(issueRaw).jsonObject
        val commentsRaw = request(settings, "GET", "$base/issues/$issueNumber/comments?per_page=100")
        val commentsArr: JsonArray = json.parseToJsonElement(commentsRaw).jsonArray

        val messages = mutableListOf<ChatMessage>()
        val issueBody = issueObj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (issueBody.isNotBlank()) {
            val issueId = issueObj["id"]?.jsonPrimitive?.longOrNull ?: -issueNumber.toLong()
            val createdAt = issueObj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
            messages.add(ReplyParser.parseMessage(issueId, issueBody, createdAt))
        }

        commentsArr.forEach { element ->
            val obj: JsonObject = element.jsonObject
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@forEach
            val body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (body.isNotBlank()) {
                messages.add(ReplyParser.parseMessage(id, body, createdAt))
            }
        }
        return messages
    }

    suspend fun sendMessage(settings: RepoSettings, issueNumber: Int, prompt: String): ChatMessage {
        val payload = buildJsonObject {
            put("body", ReplyParser.formatUserCommand(prompt))
        }.toString()
        val raw = request(
            settings,
            "POST",
            "${repoPath(settings)}/issues/$issueNumber/comments",
            payload
        )
        val obj = json.parseToJsonElement(raw).jsonObject
        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val body = obj["body"]?.jsonPrimitive?.contentOrNull ?: ReplyParser.formatUserCommand(prompt)
        val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return ReplyParser.parseMessage(id, body, createdAt)
    }

    suspend fun getLatestWorkflowRun(settings: RepoSettings): WorkflowStatus? {
        return runCatching {
            val raw = request(
                settings,
                "GET",
                "${repoPath(settings)}/actions/workflows/cyber-query.yml/runs?per_page=1"
            )
            val runs = json.parseToJsonElement(raw).jsonObject["workflow_runs"]?.jsonArray
                ?: return@runCatching null
            val first = runs.firstOrNull()?.jsonObject ?: return@runCatching null
            WorkflowStatus(
                status = first["status"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                conclusion = first["conclusion"]?.jsonPrimitive?.contentOrNull,
                htmlUrl = first["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                updatedAt = first["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
            )
        }.getOrNull()
    }
}
