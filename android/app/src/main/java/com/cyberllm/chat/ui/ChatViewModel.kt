package com.cyberllm.chat.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyberllm.chat.data.AppPreferences
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.data.GitHubApiClient
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.RepoInfo
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.data.WorkflowStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val settings: RepoSettings = RepoSettings(),
    val threads: List<ChatThread> = emptyList(),
    val activeThread: ChatThread? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isLoadingThreads: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isSending: Boolean = false,
    val isAwaitingReply: Boolean = false,
    val pollElapsedSeconds: Int = 0,
    val workflowStatus: WorkflowStatus? = null,
    val isTestingConnection: Boolean = false,
    val connectionMessage: String? = null,
    val connectionOk: Boolean? = null,
    val error: String? = null,
    val showSettings: Boolean = false
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val api = GitHubApiClient()

    private val _uiState = MutableStateFlow(ChatUiState(settings = prefs.loadSettings()))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null

    init {
        val saved = _uiState.value.settings
        if (saved.isConfigured) {
            refreshThreads(openLastIssue = true)
        }
    }

    fun openSettings() {
        _uiState.update {
            it.copy(showSettings = true, connectionMessage = null, connectionOk = null)
        }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun saveAndTestSettings(newSettings: RepoSettings) {
        val clean = RepoSettings(
            owner = newSettings.owner.trim(),
            repo = newSettings.repo.trim(),
            token = newSettings.token.trim(),
            modelLabel = newSettings.modelLabel.trim().ifBlank { "qwen2.5:3b" }
        )
        prefs.saveSettings(clean)
        _uiState.update {
            it.copy(
                settings = clean,
                isTestingConnection = true,
                connectionMessage = null,
                connectionOk = null,
                error = null
            )
        }

        viewModelScope.launch {
            runCatching<RepoInfo> { api.testConnection(clean) }
                .onSuccess { info ->
                    val visibility = if (info.isPrivate) "private" else "public"
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionOk = true,
                            connectionMessage = "Connected to ${info.fullName} ($visibility, ${info.defaultBranch})"
                        )
                    }
                    refreshThreads(openLastIssue = true)
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionOk = false,
                            connectionMessage = exc.message ?: "Connection failed."
                        )
                    }
                }
        }
    }

    fun startNewChat() {
        stopPolling()
        prefs.saveLastIssueNumber(null)
        _uiState.update {
            it.copy(
                activeThread = null,
                messages = emptyList(),
                workflowStatus = null,
                error = null
            )
        }
    }

    fun refreshThreads(openLastIssue: Boolean = false) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) {
            _uiState.update { it.copy(showSettings = true) }
            return
        }
        _uiState.update { it.copy(isLoadingThreads = true, error = null) }
        viewModelScope.launch {
            runCatching { api.listThreads(settings) }
                .onSuccess { threads ->
                    _uiState.update { it.copy(threads = threads, isLoadingThreads = false) }
                    if (openLastIssue && _uiState.value.activeThread == null) {
                        val lastNum = prefs.loadLastIssueNumber()
                        val match = threads.firstOrNull { it.number == lastNum }
                        if (match != null) {
                            selectThread(match)
                        }
                    }
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isLoadingThreads = false,
                            error = exc.message ?: "Could not load chat threads."
                        )
                    }
                }
        }
    }

    fun selectThread(thread: ChatThread) {
        stopPolling()
        prefs.saveLastIssueNumber(thread.number)
        _uiState.update {
            it.copy(
                activeThread = thread,
                isLoadingMessages = true,
                error = null
            )
        }
        loadMessages(thread.number, showLoader = true)
    }

    fun refreshCurrentThread() {
        val active = _uiState.value.activeThread
        if (active == null) {
            refreshThreads()
            return
        }
        loadMessages(active.number, showLoader = true)
    }

    private fun loadMessages(issueNumber: Int, showLoader: Boolean) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) return
        if (showLoader) {
            _uiState.update { it.copy(isLoadingMessages = true, error = null) }
        }
        viewModelScope.launch {
            runCatching { api.getThreadMessages(settings, issueNumber) }
                .onSuccess { msgs ->
                    val status = api.getLatestWorkflowRun(settings)
                    val stillWaiting = msgs.lastOrNull()?.role == MessageRole.USER &&
                        status != null &&
                        (status.status == "queued" || status.status == "in_progress")
                    _uiState.update {
                        it.copy(
                            messages = msgs,
                            workflowStatus = status,
                            isLoadingMessages = false
                        )
                    }
                    if (stillWaiting && pollJob?.isActive != true) {
                        startPolling(issueNumber, msgs.count { it.role == MessageRole.ASSISTANT })
                    }
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isLoadingMessages = false,
                            error = exc.message ?: "Could not load messages."
                        )
                    }
                }
        }
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        val settings = _uiState.value.settings
        if (!settings.isConfigured) {
            _uiState.update { it.copy(showSettings = true) }
            return
        }

        val currentThread = _uiState.value.activeThread
        val knownReplies = _uiState.value.messages.count { it.role == MessageRole.ASSISTANT }
        _uiState.update { it.copy(isSending = true, error = null) }

        viewModelScope.launch {
            runCatching {
                if (currentThread == null) {
                    val created = api.createThread(settings, prompt)
                    val msgs = api.getThreadMessages(settings, created.number)
                    Pair(created, msgs)
                } else {
                    val sent = api.sendMessage(settings, currentThread.number, prompt)
                    Pair(currentThread, _uiState.value.messages + sent)
                }
            }.onSuccess { (thread, msgs) ->
                prefs.saveLastIssueNumber(thread.number)
                _uiState.update {
                    val updatedThreads = if (it.threads.any { t -> t.number == thread.number }) {
                        it.threads
                    } else {
                        listOf(thread) + it.threads
                    }
                    it.copy(
                        activeThread = thread,
                        threads = updatedThreads,
                        messages = msgs,
                        isSending = false
                    )
                }
                startPolling(thread.number, expectedPreviousReplies = if (currentThread == null) 0 else knownReplies)
            }.onFailure { exc ->
                _uiState.update {
                    it.copy(
                        isSending = false,
                        error = exc.message ?: "Failed to send message."
                    )
                }
            }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
        _uiState.update { it.copy(isAwaitingReply = false, pollElapsedSeconds = 0) }
    }

    private fun startPolling(issueNumber: Int, expectedPreviousReplies: Int) {
        pollJob?.cancel()
        _uiState.update { it.copy(isAwaitingReply = true, pollElapsedSeconds = 0) }
        val settings = _uiState.value.settings
        val startMs = System.currentTimeMillis()
        val maxWaitMs = 8 * 60 * 1000L

        pollJob = viewModelScope.launch {
            while (System.currentTimeMillis() - startMs < maxWaitMs) {
                delay(6_000L)
                val elapsed = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                _uiState.update { it.copy(pollElapsedSeconds = elapsed) }

                val status = api.getLatestWorkflowRun(settings)
                val msgs = runCatching { api.getThreadMessages(settings, issueNumber) }.getOrNull()
                if (msgs != null) {
                    val replyCount = msgs.count { it.role == MessageRole.ASSISTANT }
                    _uiState.update {
                        it.copy(
                            messages = msgs,
                            workflowStatus = status ?: it.workflowStatus
                        )
                    }
                    if (replyCount > expectedPreviousReplies) {
                        _uiState.update {
                            it.copy(isAwaitingReply = false, pollElapsedSeconds = 0)
                        }
                        return@launch
                    }
                } else if (status != null) {
                    _uiState.update { it.copy(workflowStatus = status) }
                }

                if (status != null && status.status == "completed" &&
                    status.conclusion != null && status.conclusion != "success" && elapsed > 20
                ) {
                    _uiState.update {
                        it.copy(
                            isAwaitingReply = false,
                            pollElapsedSeconds = 0,
                            error = "Workflow finished with status: ${status.conclusion}. Check GitHub Actions logs."
                        )
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    isAwaitingReply = false,
                    error = "Timed out waiting for GitHub Actions reply. Tap Refresh to check again."
                )
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }
}
