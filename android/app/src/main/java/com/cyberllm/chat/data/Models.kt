package com.cyberllm.chat.data

enum class MessageRole {
    USER,
    ASSISTANT
}

data class RepoSettings(
    val owner: String = "",
    val repo: String = "",
    val token: String = "",
    val modelLabel: String = "foundation-sec-8b-reasoning"
) {
    val isConfigured: Boolean
        get() = owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank()
}

data class ChatThread(
    val number: Int,
    val title: String,
    val updatedAt: String,
    val commentsCount: Int,
    val htmlUrl: String
)

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val createdAt: String,
    val modelName: String? = null,
    val reasoningTrace: String? = null,
    val ragSources: List<String> = emptyList()
)

data class WorkflowStatus(
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val updatedAt: String
) {
    val displayLabel: String
        get() = when {
            status == "queued" || status == "waiting" -> "Queued"
            status == "in_progress" -> "Running"
            status == "completed" && conclusion == "success" -> "Ready"
            status == "completed" && conclusion != null -> conclusion.replaceFirstChar { it.uppercase() }
            else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
}

data class RepoInfo(
    val fullName: String,
    val isPrivate: Boolean,
    val defaultBranch: String
)

object ReplyParser {
    private const val REPLY_MARKER = "<!-- cyber-llm-reply -->"
    private val headerRegex = Regex("^###\\s+cyber-llm Response\\s*(?:\\(`([^`]+)`\\))?\\s*\\n*")
    private val reasoningRegex = Regex(
        "<details>\\s*<summary>\\s*Reasoning Trace\\s*</summary>([\\s\\S]*?)</details>",
        RegexOption.IGNORE_CASE
    )
    private val detailsRegex = Regex(
        "<details>\\s*<summary>\\s*RAG Sources Used\\s*</summary>([\\s\\S]*?)</details>",
        RegexOption.IGNORE_CASE
    )
    private val slashPrefixRegex = Regex("^/cyber(?:-review)?\\s*", RegexOption.IGNORE_CASE)

    fun isAssistantReply(body: String): Boolean = body.trimStart().startsWith(REPLY_MARKER)

    fun parseMessage(id: Long, body: String, createdAt: String): ChatMessage {
        val trimmed = body.trim()
        if (!isAssistantReply(trimmed)) {
            return ChatMessage(
                id = id,
                role = MessageRole.USER,
                text = trimmed.replaceFirst(slashPrefixRegex, "").trim().ifEmpty { trimmed },
                createdAt = createdAt
            )
        }

        var content = trimmed.removePrefix(REPLY_MARKER).trimStart()
        var modelName: String? = null
        val headerMatch = headerRegex.find(content)
        if (headerMatch != null) {
            modelName = headerMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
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
            val rawSources = detailsMatch.groupValues[1]
            rawSources.lineSequence()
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
            ragSources = sources
        )
    }

    fun formatTitle(prompt: String): String {
        val cleaned = prompt.trim().replace(Regex("\\s+"), " ")
        return if (cleaned.length <= 60) cleaned else cleaned.take(57).trimEnd() + "..."
    }

    fun formatUserCommand(prompt: String): String {
        val trimmed = prompt.trim()
        return if (slashPrefixRegex.containsMatchIn(trimmed)) trimmed else "/cyber $trimmed"
    }
}
