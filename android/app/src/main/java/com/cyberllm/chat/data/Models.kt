package com.cyberllm.chat.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Locale

enum class MessageRole {
    USER,
    ASSISTANT
}

enum class ModelMode(val id: String, val shortLabel: String, val displayName: String) {
    DEEP("deep", "14B", "qwen2.5-coder:14b"),
    SEC("sec", "8B", "foundation-sec-8b-reasoning");

    companion object {
        fun fromId(id: String?): ModelMode = when {
            id.equals("sec", ignoreCase = true) || id.equals("fast", ignoreCase = true) -> SEC
            else -> DEEP
        }
    }
}

enum class AppThemeId(val id: String, val label: String, val tagline: String) {
    OBSIDIAN("obsidian", "Obsidian Signal", "Graphite & mint"),
    MIDNIGHT_INK("midnight_ink", "Midnight Ink", "Indigo & warm gold"),
    GRAPHITE("graphite", "Graphite Slate", "Monochrome studio"),
    WARM_VELLUM("warm_vellum", "Warm Vellum", "Editorial espresso"),
    NORDIC_TEAL("nordic_teal", "Nordic Teal", "Fjord & seafoam");

    companion object {
        fun fromId(id: String?): AppThemeId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OBSIDIAN
    }
}

enum class DarkModeOption(val id: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromId(id: String?): DarkModeOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

@Serializable
data class RepoSettings(
    // GitHub Bridge
    val owner: String = "",
    val repo: String = "",
    val secondaryRepo: String = DEFAULT_SECONDARY_REPO,
    val token: String = "",
    // Encryption (E2EE on GitHub + Android Keystore locally)
    val encryptGitHubChats: Boolean = true,
    val chatEncryptionKey: String = "",
    // Prompts & Context
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val useHistory: Boolean = true,
    val maxHistoryTurns: Int = 6,
    val useRag: Boolean = true,
    val ragTopK: Int = 4,
    // Model & Timer
    val defaultMode: String = "deep",
    val modelLabel: String = "qwen2.5-coder:14b",
    val temperature: Float = 0.2f,
    val repeatPenalty: Float = 1.15f,
    val numPredict: Int = 1200,
    val numCtx: Int = 4096,
    val pollIntervalSeconds: Int = 10,
    val waitTimeoutSeconds: Int = 900,
    // Display & Appearance
    val themeId: String = "obsidian",
    val darkModeOption: String = "system",
    val renderMarkdown: Boolean = true,
    val autoExpandReasoning: Boolean = false,
    val autoExpandSources: Boolean = false,
    val showTimerBadge: Boolean = true,
    val compactText: Boolean = false,
    val quickPrompts: List<String> = DEFAULT_QUICK_PROMPTS
) {
    val isConfigured: Boolean
        get() = owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank()

    val hasValidEncryptionKey: Boolean
        get() = ChatCrypto.isValidKey(chatEncryptionKey)

    val modeEnum: ModelMode
        get() = ModelMode.fromId(defaultMode)

    val hasSecondaryRepo: Boolean
        get() = secondaryRepo.isNotBlank() && !secondaryRepo.equals(repo, ignoreCase = true)

    fun repoNameForMode(mode: ModelMode): String =
        if (mode == ModelMode.SEC && hasSecondaryRepo) secondaryRepo.trim() else repo.trim()

    fun forRepo(repoName: String): RepoSettings {
        val target = repoName.trim().ifBlank { repo.trim() }
        return if (target == repo) this else copy(repo = target)
    }

    fun forMode(mode: ModelMode): RepoSettings = forRepo(repoNameForMode(mode))

    val themeEnum: AppThemeId
        get() = AppThemeId.fromId(themeId)

    val darkModeEnum: DarkModeOption
        get() = DarkModeOption.fromId(darkModeOption)

    companion object {
        const val DEFAULT_SECONDARY_REPO = "cyber-llm-sec"
        const val DEFAULT_SYSTEM_PROMPT =
            "You are cyber-llm, a cybersecurity assistant focused strictly on defensive security, auditing, incident response, and secure engineering.\n\n" +
                "Guidelines:\n" +
                "- Give one clear, structured, actionable response. Do not repeat, rewrite, or restate sections.\n" +
                "- Be concise and direct; lead with concrete commands, checks, or fixes.\n" +
                "- When reference context (RAG) is provided, cite source filenames and section headings."

        val DEFAULT_QUICK_PROMPTS = listOf(
            "Explain OWASP A03 command injection and how to fix it in Python",
            "Give me a quick incident response checklist for a leaked GitHub PAT",
            "Compare safe env var vs inline interpolation in GitHub Actions"
        )
    }
}

@Serializable
data class ChatThread(
    val number: Int,
    val title: String,
    val updatedAt: String,
    val commentsCount: Int,
    val htmlUrl: String,
    val isEncrypted: Boolean = false,
    val repoName: String = ""
) {
    val uniqueKey: String get() = "${repoName.ifBlank { "primary" }}#$number"
}

@Serializable
data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val createdAt: String,
    val modelName: String? = null,
    val reasoningTrace: String? = null,
    val ragSources: List<String> = emptyList(),
    val durationSeconds: Int? = null,
    val historyMsgsUsed: Int? = null,
    val isEncrypted: Boolean = false,
    val decryptionError: Boolean = false
)

@Serializable
data class WorkflowStep(
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val number: Int = 0
)

@Serializable
data class WorkflowStatus(
    val runId: Long = 0L,
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val updatedAt: String,
    val createdAt: String = "",
    val steps: List<WorkflowStep> = emptyList()
) {
    val currentPhaseLabel: String
        get() {
            val activeStep = steps.firstOrNull { it.status == "in_progress" }
            if (activeStep != null) return activeStep.name
            return when {
                status == "queued" || status == "waiting" -> "Queued"
                status == "in_progress" -> "Running"
                status == "completed" && conclusion == "success" -> "Ready"
                status == "completed" && conclusion != null ->
                    conclusion.replaceFirstChar { it.uppercase() }
                else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
        }
}

@Serializable
data class ActiveWaitState(
    val issueNumber: Int,
    val startedAtMs: Long,
    val expectedReplies: Int,
    val modeId: String = "deep",
    val lastRunId: Long = 0L,
    val previousRunId: Long = 0L,
    val repoName: String = ""
)

data class RepoInfo(
    val fullName: String,
    val isPrivate: Boolean,
    val defaultBranch: String
)

data class RepoFileContent(
    val path: String,
    val content: String,
    val sha: String
)

object ReplyParser {
    private const val REPLY_MARKER = "<!-- cyber-llm-reply -->"
    private val json = Json { ignoreUnknownKeys = true }
    private val metaRegex = Regex("<!--\\s*cyber-llm-meta:\\s*(\\{.*?\\})\\s*-->", RegexOption.DOT_MATCHES_ALL)
    private val optsRegex = Regex("<!--\\s*cyber-opts:\\s*(\\{.*?\\})\\s*-->\\s*", RegexOption.DOT_MATCHES_ALL)
    private val headerRegex = Regex("^###\\s+cyber-llm Response\\s*(?:\\(`([^`]+)`\\))?\\s*\\n*")
    private val reasoningRegex = Regex(
        "<details>\\s*<summary>\\s*Reasoning Trace\\s*</summary>([\\s\\S]*?)</details>",
        RegexOption.IGNORE_CASE
    )
    private val detailsRegex = Regex(
        "<details>\\s*<summary>\\s*RAG Sources Used\\s*</summary>([\\s\\S]*?)</details>",
        RegexOption.IGNORE_CASE
    )
    private val slashPrefixRegex = Regex("^/cyber(?:-fast|-review)?\\s*", RegexOption.IGNORE_CASE)

    fun isAssistantReply(body: String): Boolean = body.trimStart().startsWith(REPLY_MARKER)

    fun extractEncryptedTitle(body: String, encryptionKey: String): String? {
        if (!ChatCrypto.isEncryptedBody(body) || !ChatCrypto.isValidKey(encryptionKey)) return null
        val payload = ChatCrypto.extractPayload(body) ?: return null
        return runCatching {
            val raw = ChatCrypto.decryptString(payload, encryptionKey)
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun parseMessage(
        id: Long,
        body: String,
        createdAt: String,
        encryptionKey: String = ""
    ): ChatMessage {
        val trimmed = body.trim()
        val isReply = isAssistantReply(trimmed)

        if (ChatCrypto.isEncryptedBody(trimmed)) {
            val payload = ChatCrypto.extractPayload(trimmed)
            if (payload == null || !ChatCrypto.isValidKey(encryptionKey)) {
                return ChatMessage(
                    id = id,
                    role = if (isReply) MessageRole.ASSISTANT else MessageRole.USER,
                    text = "Encrypted message — add your matching Chat Encryption Key in Settings → Security & Encryption.",
                    createdAt = createdAt,
                    isEncrypted = true,
                    decryptionError = true
                )
            }
            return runCatching {
                val raw = ChatCrypto.decryptString(payload, encryptionKey)
                val obj = json.parseToJsonElement(raw).jsonObject
                val type = obj["type"]?.jsonPrimitive?.contentOrNull
                val resolvedRole = if (isReply || type == "assistant") MessageRole.ASSISTANT else MessageRole.USER
                val text = obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (resolvedRole == MessageRole.USER) {
                    ChatMessage(
                        id = id,
                        role = MessageRole.USER,
                        text = text.ifEmpty { "(Empty message)" },
                        createdAt = createdAt,
                        isEncrypted = true
                    )
                } else {
                    val sources = obj["sources"]?.jsonArray?.mapNotNull {
                        it.jsonPrimitive.contentOrNull?.takeIf { s -> s.isNotBlank() }
                    }.orEmpty()
                    ChatMessage(
                        id = id,
                        role = MessageRole.ASSISTANT,
                        text = text.ifEmpty { "(Empty response)" },
                        createdAt = createdAt,
                        modelName = obj["model"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                        reasoningTrace = obj["reasoning"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
                        ragSources = sources,
                        durationSeconds = obj["duration_s"]?.jsonPrimitive?.intOrNull,
                        historyMsgsUsed = obj["history_msgs"]?.jsonPrimitive?.intOrNull,
                        isEncrypted = true
                    )
                }
            }.getOrElse {
                ChatMessage(
                    id = id,
                    role = if (isReply) MessageRole.ASSISTANT else MessageRole.USER,
                    text = "Unable to decrypt — key mismatch or corrupted payload.",
                    createdAt = createdAt,
                    isEncrypted = true,
                    decryptionError = true
                )
            }
        }

        if (!isReply) {
            val cleaned = trimmed
                .replaceFirst(slashPrefixRegex, "")
                .replace(optsRegex, "")
                .replaceFirst(slashPrefixRegex, "")
                .trim()
            return ChatMessage(
                id = id,
                role = MessageRole.USER,
                text = cleaned.ifEmpty { trimmed },
                createdAt = createdAt,
                isEncrypted = false
            )
        }

        var content = trimmed.removePrefix(REPLY_MARKER).trimStart()
        var modelName: String? = null
        var durationSeconds: Int? = null
        var historyMsgsUsed: Int? = null

        val metaMatch = metaRegex.find(content)
        if (metaMatch != null) {
            runCatching {
                val obj: JsonObject = json.parseToJsonElement(metaMatch.groupValues[1]).jsonObject
                durationSeconds = obj["duration_s"]?.jsonPrimitive?.intOrNull
                historyMsgsUsed = obj["history_msgs"]?.jsonPrimitive?.intOrNull
                val m = obj["model"]?.jsonPrimitive?.content
                if (!m.isNullOrBlank()) modelName = m
            }
            content = content.removeRange(metaMatch.range).trimStart()
        }

        val headerMatch = headerRegex.find(content)
        if (headerMatch != null) {
            if (modelName.isNullOrBlank()) {
                modelName = headerMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
            }
            content = content.removeRange(headerMatch.range).trimStart()
        }

        var reasoningTrace: String? = null
        val reasoningMatch = reasoningRegex.find(content)
        if (reasoningMatch != null) {
            reasoningTrace = reasoningMatch.groupValues[1].trim().takeIf { it.isNotEmpty() }
            content = content.removeRange(reasoningMatch.range).trim()
        }

        val sources = mutableListOf<String>()
        val detailsMatch = detailsRegex.find(content)
        if (detailsMatch != null) {
            detailsMatch.groupValues[1].lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("-") || it.startsWith("*") }
                .map { it.removePrefix("-").removePrefix("*").trim() }
                .filter { it.isNotEmpty() }
                .forEach { sources.add(it) }
            content = content.removeRange(detailsMatch.range).trim()
        }

        return ChatMessage(
            id = id,
            role = MessageRole.ASSISTANT,
            text = content.ifEmpty { "(Empty response)" },
            createdAt = createdAt,
            modelName = modelName,
            reasoningTrace = reasoningTrace,
            ragSources = sources,
            durationSeconds = durationSeconds,
            historyMsgsUsed = historyMsgsUsed,
            isEncrypted = false
        )
    }

    fun formatTitle(prompt: String): String {
        val cleaned = prompt.trim().replace(Regex("\\s+"), " ")
        return if (cleaned.length <= 60) cleaned else cleaned.take(57).trimEnd() + "..."
    }

    fun formatUserCommand(
        prompt: String,
        settings: RepoSettings,
        mode: ModelMode,
        title: String? = null
    ): String {
        val clean = prompt.trim().replaceFirst(slashPrefixRegex, "").trim()
        val customSys = settings.systemPrompt.trim()
        val sendCustomSys = customSys.isNotEmpty() && customSys != RepoSettings.DEFAULT_SYSTEM_PROMPT.trim()
        val roundedTemp = "%.2f".format(Locale.US, settings.temperature).toDouble()
        val roundedPenalty = "%.2f".format(Locale.US, settings.repeatPenalty.coerceIn(1.0f, 1.5f)).toDouble()
        val optsObj = buildJsonObject {
            put("mode", "deep")
            put("use_rag", settings.useRag)
            put("top_k", settings.ragTopK.coerceIn(1, 10))
            put("history_turns", if (settings.useHistory) settings.maxHistoryTurns.coerceIn(0, 12) else 0)
            put("temperature", roundedTemp)
            put("repeat_penalty", roundedPenalty)
            put("num_predict", settings.numPredict.coerceIn(256, 4096))
            put("num_ctx", settings.numCtx)
            if (sendCustomSys && customSys.length <= 1500) {
                put("system_prompt", customSys)
            }
        }

        if (settings.encryptGitHubChats) {
            if (!settings.hasValidEncryptionKey) {
                throw IllegalStateException(
                    "Encryption key required — open Settings → Security & Encryption first."
                )
            }
            val envelope = buildJsonObject {
                put("v", 1)
                put("type", "user")
                put("text", clean)
                put("opts", optsObj)
                if (!title.isNullOrBlank()) {
                    put("title", title)
                }
            }.toString()
            val payload = ChatCrypto.encryptString(envelope, settings.chatEncryptionKey)
            return "/cyber\n${ChatCrypto.ENC_MARKER}\n$payload"
        }

        return "/cyber <!-- cyber-opts: $optsObj -->\n$clean"
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return if (m > 0) "${m}m ${s.toString().padStart(2, '0')}s" else "${s}s"
    }

    fun formatStopwatch(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
}
