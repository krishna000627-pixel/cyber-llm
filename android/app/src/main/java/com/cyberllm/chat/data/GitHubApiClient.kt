package com.cyberllm.chat.data

import android.util.Base64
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
                    403 -> "Token lacks permission — check Issues/Actions/Contents scopes (403)."
                    404 -> "Not found — check owner/repo and token access (404)."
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
            val rawTitle = obj["title"]?.jsonPrimitive?.contentOrNull ?: "Chat #$number"
            val rawBody = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isEnc = ChatCrypto.isEncryptedBody(rawBody) || rawTitle == ChatCrypto.ENCRYPTED_ISSUE_TITLE
            val resolvedTitle = when {
                ChatCrypto.isEncryptedBody(rawBody) -> {
                    ReplyParser.extractEncryptedTitle(rawBody, settings.chatEncryptionKey)
                        ?: "Encrypted Chat #$number"
                }
                rawTitle == ChatCrypto.ENCRYPTED_ISSUE_TITLE -> "Encrypted Chat #$number"
                else -> rawTitle
            }
            ChatThread(
                number = number,
                title = resolvedTitle,
                updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                commentsCount = obj["comments"]?.jsonPrimitive?.intOrNull ?: 0,
                htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                isEncrypted = isEnc,
                repoName = settings.repo.trim()
            )
        }
    }

    suspend fun createThread(
        settings: RepoSettings,
        firstPrompt: String,
        mode: ModelMode
    ): ChatThread {
        val realTitle = ReplyParser.formatTitle(firstPrompt)
        val publicTitle = if (settings.encryptGitHubChats) ChatCrypto.ENCRYPTED_ISSUE_TITLE else realTitle
        val payload = buildJsonObject {
            put("title", publicTitle)
            put("body", ReplyParser.formatUserCommand(firstPrompt, settings, mode, title = realTitle))
        }.toString()
        val raw = request(settings, "POST", "${repoPath(settings)}/issues", payload)
        val obj = json.parseToJsonElement(raw).jsonObject
        val number = obj["number"]?.jsonPrimitive?.intOrNull
            ?: throw GitHubApiException(500, "Created issue missing number.")
        return ChatThread(
            number = number,
            title = if (settings.encryptGitHubChats) realTitle else (obj["title"]?.jsonPrimitive?.contentOrNull ?: realTitle),
            updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            commentsCount = 0,
            htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            isEncrypted = settings.encryptGitHubChats,
            repoName = settings.repo.trim()
        )
    }

    suspend fun closeThread(settings: RepoSettings, issueNumber: Int) {
        val payload = buildJsonObject { put("state", "closed") }.toString()
        request(settings, "PATCH", "${repoPath(settings)}/issues/$issueNumber", payload)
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
            messages.add(ReplyParser.parseMessage(issueId, issueBody, createdAt, settings.chatEncryptionKey))
        }

        commentsArr.forEach { element ->
            val obj: JsonObject = element.jsonObject
            val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@forEach
            val body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (body.isNotBlank()) {
                messages.add(ReplyParser.parseMessage(id, body, createdAt, settings.chatEncryptionKey))
            }
        }
        return messages
    }

    suspend fun sendMessage(
        settings: RepoSettings,
        issueNumber: Int,
        prompt: String,
        mode: ModelMode
    ): ChatMessage {
        val payload = buildJsonObject {
            put("body", ReplyParser.formatUserCommand(prompt, settings, mode))
        }.toString()
        val raw = request(
            settings,
            "POST",
            "${repoPath(settings)}/issues/$issueNumber/comments",
            payload
        )
        val obj = json.parseToJsonElement(raw).jsonObject
        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
        val body = obj["body"]?.jsonPrimitive?.contentOrNull ?: prompt
        val createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return ReplyParser.parseMessage(id, body, createdAt, settings.chatEncryptionKey)
    }

    suspend fun getWorkflowRunById(
        settings: RepoSettings,
        runId: Long,
        includeSteps: Boolean = true
    ): WorkflowStatus? {
        if (runId <= 0L) return null
        return runCatching {
            val raw = request(settings, "GET", "${repoPath(settings)}/actions/runs/$runId")
            val obj = json.parseToJsonElement(raw).jsonObject
            val steps = if (includeSteps) getWorkflowRunSteps(settings, runId) else emptyList()
            WorkflowStatus(
                runId = runId,
                status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                conclusion = obj["conclusion"]?.jsonPrimitive?.contentOrNull,
                htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                createdAt = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                steps = steps
            )
        }.getOrNull()
    }

    /** Return the newest cyber-query run created for the current prompt (ignoring stale prior runs). */
    suspend fun findNewWorkflowRun(
        settings: RepoSettings,
        startedAtMs: Long,
        excludeRunId: Long = 0L,
        includeSteps: Boolean = true
    ): WorkflowStatus? {
        return runCatching {
            val raw = request(
                settings,
                "GET",
                "${repoPath(settings)}/actions/workflows/cyber-query.yml/runs?per_page=5"
            )
            val runs = json.parseToJsonElement(raw).jsonObject["workflow_runs"]?.jsonArray
                ?: return@runCatching null
            val minAllowedMs = startedAtMs - 15_000L
            for (el in runs) {
                val obj = el.jsonObject
                val runId = obj["id"]?.jsonPrimitive?.longOrNull ?: continue
                if (excludeRunId > 0L && runId == excludeRunId) continue
                val createdIso = obj["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val createdMs = runCatching { java.time.Instant.parse(createdIso).toEpochMilli() }.getOrNull()
                // Reject stale runs created well before this prompt was sent
                if (createdMs != null && createdMs < minAllowedMs) continue
                val steps = if (includeSteps) getWorkflowRunSteps(settings, runId) else emptyList()
                return@runCatching WorkflowStatus(
                    runId = runId,
                    status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "queued",
                    conclusion = obj["conclusion"]?.jsonPrimitive?.contentOrNull,
                    htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    updatedAt = obj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    createdAt = createdIso,
                    steps = steps
                )
            }
            null
        }.getOrNull()
    }

    suspend fun getLatestWorkflowRun(
        settings: RepoSettings,
        includeSteps: Boolean = true
    ): WorkflowStatus? {
        return runCatching {
            val raw = request(
                settings,
                "GET",
                "${repoPath(settings)}/actions/workflows/cyber-query.yml/runs?per_page=1"
            )
            val runs = json.parseToJsonElement(raw).jsonObject["workflow_runs"]?.jsonArray
                ?: return@runCatching null
            val first = runs.firstOrNull()?.jsonObject ?: return@runCatching null
            val runId = first["id"]?.jsonPrimitive?.longOrNull ?: 0L
            val steps = if (includeSteps && runId > 0L) {
                getWorkflowRunSteps(settings, runId)
            } else {
                emptyList()
            }
            WorkflowStatus(
                runId = runId,
                status = first["status"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                conclusion = first["conclusion"]?.jsonPrimitive?.contentOrNull,
                htmlUrl = first["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                updatedAt = first["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                createdAt = first["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                steps = steps
            )
        }.getOrNull()
    }

    suspend fun getWorkflowRunSteps(settings: RepoSettings, runId: Long): List<WorkflowStep> {
        return runCatching {
            val raw = request(settings, "GET", "${repoPath(settings)}/actions/runs/$runId/jobs")
            val jobs = json.parseToJsonElement(raw).jsonObject["jobs"]?.jsonArray
                ?: return@runCatching emptyList()
            val firstJob = jobs.firstOrNull()?.jsonObject ?: return@runCatching emptyList()
            val stepsArr = firstJob["steps"]?.jsonArray ?: return@runCatching emptyList()
            stepsArr.mapNotNull { el ->
                val obj = el.jsonObject
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                if (name.startsWith("Post ")) return@mapNotNull null
                WorkflowStep(
                    name = name,
                    status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "queued",
                    conclusion = obj["conclusion"]?.jsonPrimitive?.contentOrNull,
                    number = obj["number"]?.jsonPrimitive?.intOrNull ?: 0
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun cancelWorkflowRun(settings: RepoSettings, runId: Long) {
        request(settings, "POST", "${repoPath(settings)}/actions/runs/$runId/cancel", "{}")
    }

    suspend fun dispatchWorkflow(
        settings: RepoSettings,
        workflowFile: String,
        ref: String = "main",
        inputs: Map<String, String> = emptyMap()
    ) {
        val payload = buildJsonObject {
            put("ref", ref)
            if (inputs.isNotEmpty()) {
                put("inputs", buildJsonObject {
                    inputs.forEach { (k, v) -> put(k, v) }
                })
            }
        }.toString()
        request(
            settings,
            "POST",
            "${repoPath(settings)}/actions/workflows/$workflowFile/dispatches",
            payload
        )
    }

    suspend fun getRepoFile(settings: RepoSettings, path: String): RepoFileContent {
        val raw = request(settings, "GET", "${repoPath(settings)}/contents/$path")
        val obj = json.parseToJsonElement(raw).jsonObject
        val b64 = obj["content"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\n", "")
        val decoded = String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8)
        val sha = obj["sha"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return RepoFileContent(path = path, content = decoded, sha = sha)
    }

    suspend fun putRepoFile(
        settings: RepoSettings,
        path: String,
        content: String,
        sha: String?,
        commitMessage: String
    ) {
        val encoded = Base64.encodeToString(content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val payload = buildJsonObject {
            put("message", commitMessage)
            put("content", encoded)
            if (!sha.isNullOrBlank()) put("sha", sha)
        }.toString()
        request(settings, "PUT", "${repoPath(settings)}/contents/$path", payload)
    }
}
