package com.cyberllm.chat.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyberllm.chat.data.ActiveWaitState
import com.cyberllm.chat.data.AppPreferences
import com.cyberllm.chat.data.ChatCrypto
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.data.GitHubApiClient
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.data.RepoInfo
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.data.WorkflowStatus
import com.cyberllm.chat.util.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SettingsPage {
    HOME,
    APPEARANCE,
    GITHUB,
    SECURITY,
    PROMPTS,
    MODEL,
    DISPLAY,
    ABOUT
}

data class ChatUiState(
    val settings: RepoSettings = RepoSettings(),
    val activeMode: ModelMode = ModelMode.DEEP,
    val threads: List<ChatThread> = emptyList(),
    val activeThread: ChatThread? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isLoadingThreads: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isSending: Boolean = false,
    val isAwaitingReply: Boolean = false,
    val waitStartedAtMs: Long = 0L,
    val pollElapsedSeconds: Int = 0,
    val workflowStatus: WorkflowStatus? = null,
    val isCancellingRun: Boolean = false,
    val showPhaseSheet: Boolean = false,
    val showSettings: Boolean = false,
    val settingsPage: SettingsPage = SettingsPage.HOME,
    val settingsBackStack: List<SettingsPage> = emptyList(),
    val threadHistory: List<Int> = emptyList(),
    val isTestingConnection: Boolean = false,
    val connectionMessage: String? = null,
    val connectionOk: Boolean? = null,
    val isSyncingPrompt: Boolean = false,
    val promptSyncMessage: String? = null,
    val isDispatchingWorkflow: Boolean = false,
    val dispatchMessage: String? = null,
    val statusNotice: String? = null,
    val error: String? = null
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val api = GitHubApiClient()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var timerJob: Job? = null
    private var cachedPromptSha: String? = null

    init {
        val saved = prefs.loadSettings()
        val cachedThreads = prefs.loadCachedThreads()
        val lastIssue = prefs.loadLastIssueNumber()
        val lastThread = cachedThreads.firstOrNull { it.number == lastIssue }
        val cachedMsgs = if (lastThread != null) prefs.loadCachedMessages(lastThread.number) else emptyList()
        val savedWait = prefs.loadActiveWait()

        _uiState.value = ChatUiState(
            settings = saved,
            activeMode = saved.modeEnum,
            threads = cachedThreads,
            activeThread = lastThread,
            messages = cachedMsgs
        )

        if (saved.isConfigured) {
            if (savedWait != null) {
                val matching = cachedThreads.firstOrNull { it.number == savedWait.issueNumber }
                if (matching != null && _uiState.value.activeThread == null) {
                    _uiState.update {
                        it.copy(
                            activeThread = matching,
                            messages = prefs.loadCachedMessages(matching.number)
                        )
                    }
                }
                resumeWaiting(savedWait)
            }
            refreshThreads(openLastIssue = lastThread == null && savedWait == null, silent = cachedThreads.isNotEmpty())
        }
    }

    fun openSettings(page: SettingsPage = SettingsPage.HOME) {
        _uiState.update {
            it.copy(
                showSettings = true,
                settingsPage = page,
                settingsBackStack = emptyList(),
                connectionMessage = null,
                connectionOk = null,
                promptSyncMessage = null,
                dispatchMessage = null
            )
        }
    }

    fun navigateSettings(page: SettingsPage) {
        _uiState.update { state ->
            if (state.settingsPage == page) state
            else state.copy(
                settingsBackStack = state.settingsBackStack + state.settingsPage,
                settingsPage = page
            )
        }
    }

    fun popSettingsBack() {
        _uiState.update { state ->
            val prev = state.settingsBackStack.lastOrNull()
            if (prev != null) {
                state.copy(
                    settingsPage = prev,
                    settingsBackStack = state.settingsBackStack.dropLast(1)
                )
            } else {
                state.copy(
                    showSettings = false,
                    settingsPage = SettingsPage.HOME,
                    settingsBackStack = emptyList()
                )
            }
        }
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                showSettings = false,
                settingsPage = SettingsPage.HOME,
                settingsBackStack = emptyList()
            )
        }
    }

    fun goBackFromChat(): Boolean {
        val state = _uiState.value
        val currentNum = state.activeThread?.number
        val prevHistory = state.threadHistory.toMutableList()
        while (prevHistory.isNotEmpty()) {
            val candidateNum = prevHistory.removeAt(prevHistory.lastIndex)
            if (candidateNum == currentNum) continue
            val thread = state.threads.firstOrNull { it.number == candidateNum }
            if (thread != null) {
                prefs.saveLastIssueNumber(thread.number)
                val cached = prefs.loadCachedMessages(thread.number)
                _uiState.update {
                    it.copy(
                        activeThread = thread,
                        threadHistory = prevHistory,
                        messages = cached,
                        isLoadingMessages = cached.isEmpty(),
                        error = null
                    )
                }
                loadMessages(thread.number, showLoader = cached.isEmpty())
                return true
            }
        }
        if (state.activeThread != null) {
            prefs.saveLastIssueNumber(null)
            _uiState.update {
                it.copy(
                    activeThread = null,
                    threadHistory = emptyList(),
                    messages = emptyList(),
                    error = null
                )
            }
            return true
        }
        return false
    }

    fun openPhaseSheet() {
        _uiState.update { it.copy(showPhaseSheet = true) }
        val settings = _uiState.value.settings
        if (settings.isConfigured) {
            viewModelScope.launch {
                val status = api.getLatestWorkflowRun(settings, includeSteps = true)
                if (status != null) {
                    _uiState.update { it.copy(workflowStatus = status) }
                }
            }
        }
    }

    fun closePhaseSheet() {
        _uiState.update { it.copy(showPhaseSheet = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun setActiveMode(mode: ModelMode) {
        _uiState.update { it.copy(activeMode = mode) }
    }

    fun setTheme(themeId: com.cyberllm.chat.data.AppThemeId) {
        val current = _uiState.value.settings
        updateSettings(current.copy(themeId = themeId.id))
    }

    fun setDarkMode(option: com.cyberllm.chat.data.DarkModeOption) {
        val current = _uiState.value.settings
        updateSettings(current.copy(darkModeOption = option.id))
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        val next = if (currentlyDark) com.cyberllm.chat.data.DarkModeOption.LIGHT
        else com.cyberllm.chat.data.DarkModeOption.DARK
        setDarkMode(next)
    }

    fun updateSettings(newSettings: RepoSettings, notice: String? = null) {
        prefs.saveSettings(newSettings)
        _uiState.update {
            it.copy(
                settings = prefs.loadSettings(),
                activeMode = newSettings.modeEnum,
                statusNotice = notice ?: it.statusNotice
            )
        }
    }

    fun saveAndTestSettings(newSettings: RepoSettings) {
        prefs.saveSettings(newSettings)
        val clean = prefs.loadSettings()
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
                    val vis = if (info.isPrivate) "private" else "public"
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionOk = true,
                            connectionMessage = "Connected to ${info.fullName} ($vis, ${info.defaultBranch})"
                        )
                    }
                    refreshThreads(openLastIssue = true, silent = true)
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

    fun pullSystemPromptFromRepo() {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) return
        _uiState.update { it.copy(isSyncingPrompt = true, promptSyncMessage = null) }
        viewModelScope.launch {
            runCatching { api.getRepoFile(settings, "prompts/system_cyber.txt") }
                .onSuccess { file ->
                    cachedPromptSha = file.sha
                    val updated = settings.copy(systemPrompt = file.content.trim())
                    prefs.saveSettings(updated)
                    _uiState.update {
                        it.copy(
                            settings = updated,
                            isSyncingPrompt = false,
                            promptSyncMessage = "Pulled from prompts/system_cyber.txt"
                        )
                    }
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isSyncingPrompt = false,
                            promptSyncMessage = "Pull failed: ${exc.message}"
                        )
                    }
                }
        }
    }

    fun pushSystemPromptToRepo(promptText: String) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) return
        _uiState.update { it.copy(isSyncingPrompt = true, promptSyncMessage = null) }
        viewModelScope.launch {
            runCatching {
                val sha = cachedPromptSha ?: api.getRepoFile(settings, "prompts/system_cyber.txt").sha
                api.putRepoFile(
                    settings = settings,
                    path = "prompts/system_cyber.txt",
                    content = promptText.trim() + "\n",
                    sha = sha,
                    commitMessage = "Update system prompt from Cyber LLM app"
                )
                val refreshed = api.getRepoFile(settings, "prompts/system_cyber.txt")
                cachedPromptSha = refreshed.sha
            }.onSuccess {
                val updated = settings.copy(systemPrompt = promptText.trim())
                prefs.saveSettings(updated)
                _uiState.update {
                    it.copy(
                        settings = updated,
                        isSyncingPrompt = false,
                        promptSyncMessage = "Saved to repo prompts/system_cyber.txt"
                    )
                }
            }.onFailure { exc ->
                _uiState.update {
                    it.copy(
                        isSyncingPrompt = false,
                        promptSyncMessage = "Push failed (needs Contents: Read & write): ${exc.message}"
                    )
                }
            }
        }
    }

    fun triggerWorkflow(workflowFile: String, label: String, inputs: Map<String, String> = emptyMap()) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) return
        _uiState.update { it.copy(isDispatchingWorkflow = true, dispatchMessage = null) }
        viewModelScope.launch {
            runCatching { api.dispatchWorkflow(settings, workflowFile, inputs = inputs) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isDispatchingWorkflow = false,
                            dispatchMessage = "Triggered $label on GitHub Actions"
                        )
                    }
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isDispatchingWorkflow = false,
                            dispatchMessage = "Failed (needs Actions: Read & write): ${exc.message}"
                        )
                    }
                }
        }
    }

    fun clearLocalCache() {
        prefs.clearChatCache()
        _uiState.update { it.copy(statusNotice = "Encrypted local chat cache cleared") }
    }

    fun generateNewEncryptionKey(): String = ChatCrypto.generateKeyBase64()

    fun notify(message: String) {
        _uiState.update { it.copy(statusNotice = message) }
    }

    fun startNewChat() {
        prefs.saveLastIssueNumber(null)
        _uiState.update { state ->
            val currentNum = state.activeThread?.number
            val updatedHistory = if (currentNum != null) {
                (state.threadHistory.filterNot { it == currentNum } + currentNum).takeLast(12)
            } else state.threadHistory
            state.copy(
                activeThread = null,
                threadHistory = updatedHistory,
                messages = emptyList(),
                error = null
            )
        }
    }

    fun refreshThreads(openLastIssue: Boolean = false, silent: Boolean = false) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) {
            _uiState.update { it.copy(showSettings = true, settingsPage = SettingsPage.GITHUB) }
            return
        }
        if (settings.encryptGitHubChats && !settings.hasValidEncryptionKey) {
            _uiState.update {
                it.copy(
                    error = "Encryption key required — open Settings → Security & Encryption to set your key.",
                    showSettings = true,
                    settingsPage = SettingsPage.SECURITY
                )
            }
            return
        }
        if (!silent) _uiState.update { it.copy(isLoadingThreads = true, error = null) }
        viewModelScope.launch {
            runCatching { api.listThreads(settings) }
                .onSuccess { fetched ->
                    val existingTitles = _uiState.value.threads.associate { it.number to it.title }
                    val threads = fetched.map { t ->
                        val fallback = "Encrypted Chat #${t.number}"
                        val cachedTitle = existingTitles[t.number]
                        if (t.title == fallback && cachedTitle != null && cachedTitle != fallback) {
                            t.copy(title = cachedTitle)
                        } else t
                    }
                    prefs.saveCachedThreads(threads)
                    _uiState.update { it.copy(threads = threads, isLoadingThreads = false) }
                    if (openLastIssue && _uiState.value.activeThread == null) {
                        val lastNum = prefs.loadLastIssueNumber()
                        val match = threads.firstOrNull { it.number == lastNum }
                        if (match != null) selectThread(match)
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
        prefs.saveLastIssueNumber(thread.number)
        val cached = prefs.loadCachedMessages(thread.number)
        _uiState.update { state ->
            val currentNum = state.activeThread?.number
            val updatedHistory = if (currentNum != null && currentNum != thread.number) {
                (state.threadHistory.filterNot { it == currentNum } + currentNum).takeLast(12)
            } else state.threadHistory
            state.copy(
                activeThread = thread,
                threadHistory = updatedHistory,
                messages = cached,
                isLoadingMessages = cached.isEmpty(),
                error = null
            )
        }
        loadMessages(thread.number, showLoader = cached.isEmpty())
    }

    fun closeThread(thread: ChatThread) {
        val settings = _uiState.value.settings
        if (!settings.isConfigured) return
        viewModelScope.launch {
            runCatching { api.closeThread(settings, thread.number) }
                .onSuccess {
                    val remaining = _uiState.value.threads.filterNot { it.number == thread.number }
                    prefs.saveCachedThreads(remaining)
                    prefs.deleteCachedMessages(thread.number)
                    val wasActive = _uiState.value.activeThread?.number == thread.number
                    if (wasActive) {
                        stopPolling()
                        prefs.saveLastIssueNumber(null)
                    }
                    _uiState.update {
                        it.copy(
                            threads = remaining,
                            activeThread = if (wasActive) null else it.activeThread,
                            messages = if (wasActive) emptyList() else it.messages,
                            statusNotice = "Closed chat #${thread.number}"
                        )
                    }
                }
                .onFailure { exc ->
                    _uiState.update { it.copy(error = exc.message ?: "Could not close chat.") }
                }
        }
    }

    fun refreshCurrentThread() {
        val active = _uiState.value.activeThread
        if (active == null) {
            refreshThreads()
            return
        }
        loadMessages(active.number, showLoader = false)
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
                    prefs.saveCachedMessages(issueNumber, msgs)
                    val anyEnc = msgs.any { it.isEncrypted }
                    val status = api.getLatestWorkflowRun(settings, includeSteps = true)
                    _uiState.update { state ->
                        val updatedThreads = if (anyEnc) {
                            state.threads.map { t ->
                                if (t.number == issueNumber && !t.isEncrypted) t.copy(isEncrypted = true) else t
                            }
                        } else state.threads
                        if (anyEnc && updatedThreads != state.threads) {
                            prefs.saveCachedThreads(updatedThreads)
                        }
                        val updatedActive = if (state.activeThread?.number == issueNumber && anyEnc) {
                            state.activeThread.copy(isEncrypted = true)
                        } else state.activeThread
                        state.copy(
                            threads = updatedThreads,
                            activeThread = updatedActive,
                            messages = msgs,
                            workflowStatus = status ?: state.workflowStatus,
                            isLoadingMessages = false
                        )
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

    fun sendDeepenFollowUp() {
        sendPrompt(
            "Deepen the previous answer with concrete commands, verification checks, and edge cases. Do not repeat sections you already covered."
        )
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        val settings = _uiState.value.settings
        if (!settings.isConfigured) {
            _uiState.update { it.copy(showSettings = true, settingsPage = SettingsPage.GITHUB) }
            return
        }
        if (settings.encryptGitHubChats && !settings.hasValidEncryptionKey) {
            _uiState.update {
                it.copy(
                    error = "Encryption key required — open Settings → Security & Encryption to set your key.",
                    showSettings = true,
                    settingsPage = SettingsPage.SECURITY
                )
            }
            return
        }

        val currentThread = _uiState.value.activeThread
        val mode = _uiState.value.activeMode
        val knownReplies = _uiState.value.messages.count { it.role == MessageRole.ASSISTANT }
        _uiState.update { it.copy(isSending = true, error = null) }

        viewModelScope.launch {
            runCatching {
                if (currentThread == null) {
                    val created = api.createThread(settings, prompt, mode)
                    val msgs = api.getThreadMessages(settings, created.number)
                    Pair(created, msgs)
                } else {
                    val sent = api.sendMessage(settings, currentThread.number, prompt, mode)
                    Pair(currentThread, _uiState.value.messages + sent)
                }
            }.onSuccess { (thread, msgs) ->
                prefs.saveLastIssueNumber(thread.number)
                prefs.saveCachedMessages(thread.number, msgs)
                val updatedThreads = if (_uiState.value.threads.any { it.number == thread.number }) {
                    _uiState.value.threads
                } else {
                    listOf(thread) + _uiState.value.threads
                }
                prefs.saveCachedThreads(updatedThreads)
                _uiState.update {
                    it.copy(
                        activeThread = thread,
                        threads = updatedThreads,
                        messages = msgs,
                        isSending = false
                    )
                }
                val waitState = ActiveWaitState(
                    issueNumber = thread.number,
                    startedAtMs = System.currentTimeMillis(),
                    expectedReplies = if (currentThread == null) 0 else knownReplies,
                    modeId = mode.id
                )
                prefs.saveActiveWait(waitState)
                resumeWaiting(waitState)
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

    fun cancelActiveRun() {
        val settings = _uiState.value.settings
        val runId = _uiState.value.workflowStatus?.runId ?: 0L
        if (runId <= 0L) {
            stopPolling()
            return
        }
        _uiState.update { it.copy(isCancellingRun = true) }
        viewModelScope.launch {
            runCatching { api.cancelWorkflowRun(settings, runId) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isCancellingRun = false,
                            showPhaseSheet = false,
                            statusNotice = "Cancelled GitHub Actions run"
                        )
                    }
                    stopPolling()
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isCancellingRun = false,
                            error = "Cancel failed (needs Actions: Read & write): ${exc.message}"
                        )
                    }
                }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
        timerJob?.cancel()
        timerJob = null
        prefs.saveActiveWait(null)
        _uiState.update {
            it.copy(
                isAwaitingReply = false,
                waitStartedAtMs = 0L,
                pollElapsedSeconds = 0
            )
        }
    }

    private fun resumeWaiting(waitState: ActiveWaitState) {
        pollJob?.cancel()
        timerJob?.cancel()

        val initialElapsed = ((System.currentTimeMillis() - waitState.startedAtMs) / 1000L).toInt()
            .coerceAtLeast(0)
        _uiState.update {
            it.copy(
                isAwaitingReply = true,
                waitStartedAtMs = waitState.startedAtMs,
                pollElapsedSeconds = initialElapsed
            )
        }

        // Smooth 1-second local stopwatch synced to persisted startedAtMs
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = ((System.currentTimeMillis() - waitState.startedAtMs) / 1000L).toInt()
                    .coerceAtLeast(0)
                _uiState.update { it.copy(pollElapsedSeconds = elapsed) }
                delay(1_000L)
            }
        }

        pollJob = viewModelScope.launch {
            val settings = _uiState.value.settings
            val maxWaitMs = settings.waitTimeoutSeconds.coerceIn(120, 1200) * 1000L
            val pollDelayMs = settings.pollIntervalSeconds.coerceIn(6, 30) * 1000L

            while (System.currentTimeMillis() - waitState.startedAtMs < maxWaitMs) {
                val status = api.getLatestWorkflowRun(settings, includeSteps = true)
                if (status != null) {
                    _uiState.update { it.copy(workflowStatus = status) }
                }
                val msgs = runCatching {
                    api.getThreadMessages(settings, waitState.issueNumber)
                }.getOrNull()

                if (msgs != null) {
                    prefs.saveCachedMessages(waitState.issueNumber, msgs)
                    val isViewing = _uiState.value.activeThread?.number == waitState.issueNumber
                    if (isViewing) {
                        _uiState.update { it.copy(messages = msgs) }
                    }
                    val replyCount = msgs.count { it.role == MessageRole.ASSISTANT }
                    if (replyCount > waitState.expectedReplies) {
                        val lastEnc = msgs.lastOrNull { it.role == MessageRole.ASSISTANT }?.isEncrypted ?: settings.encryptGitHubChats
                        NotificationHelper.notifyReplyReady(
                            getApplication(),
                            waitState.issueNumber,
                            lastEnc
                        )
                        stopPolling()
                        return@launch
                    }
                }

                val elapsed = ((System.currentTimeMillis() - waitState.startedAtMs) / 1000L).toInt()
                if (status != null && status.status == "completed" &&
                    status.conclusion != null && status.conclusion != "success" && elapsed > 25
                ) {
                    stopPolling()
                    _uiState.update {
                        it.copy(
                            error = "Workflow ended: ${status.conclusion}. Tap status to inspect logs."
                        )
                    }
                    return@launch
                }
                delay(pollDelayMs)
            }

            stopPolling()
            _uiState.update {
                it.copy(error = "Timed out waiting for reply. Tap Refresh to check again.")
            }
        }
    }

    fun exportActiveThreadMarkdown(): String {
        val thread = _uiState.value.activeThread
        val msgs = _uiState.value.messages
        val sb = StringBuilder()
        sb.append("# ${thread?.title ?: "Cyber LLM Chat"}\n\n")
        msgs.forEach { msg ->
            val header = if (msg.role == MessageRole.USER) "## User" else "## ${msg.modelName ?: "cyber-llm"}"
            sb.append(header).append('\n')
            if (msg.durationSeconds != null) {
                sb.append("*Took ${ReplyParser.formatDuration(msg.durationSeconds)}*\n")
            }
            sb.append('\n').append(msg.text).append("\n\n---\n\n")
        }
        return sb.toString()
    }

    override fun onCleared() {
        pollJob?.cancel()
        timerJob?.cancel()
        super.onCleared()
    }
}
