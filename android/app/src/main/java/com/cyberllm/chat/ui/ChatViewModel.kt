package com.cyberllm.chat.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cyberllm.chat.data.ActiveWaitState
import com.cyberllm.chat.data.AppPreferences
import com.cyberllm.chat.data.AppThemeId
import com.cyberllm.chat.data.ChatCrypto
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.data.DarkModeOption
import com.cyberllm.chat.data.GitHubApiClient
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.data.WorkflowStatus
import com.cyberllm.chat.util.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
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
    val activeRunId: Long = 0L,
    val pollElapsedSeconds: Int = 0,
    val workflowStatus: WorkflowStatus? = null,
    val isCancellingRun: Boolean = false,
    val showPhaseSheet: Boolean = false,
    val showSettings: Boolean = false,
    val settingsPage: SettingsPage = SettingsPage.HOME,
    val settingsBackStack: List<SettingsPage> = emptyList(),
    val threadHistory: List<String> = emptyList(),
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
    private var resumeJob: Job? = null
    private var hasHandledInitialInit = false
    private var cachedPromptSha: String? = null

    init {
        val saved = prefs.loadSettings()
        val cachedThreads = prefs.loadCachedThreads()
        val lastKey = prefs.loadLastThreadKey()
        val lastIssue = prefs.loadLastIssueNumber()
        val lastThread = when {
            !lastKey.isNullOrBlank() -> cachedThreads.firstOrNull { it.uniqueKey == lastKey }
            lastIssue != null -> cachedThreads.firstOrNull { it.number == lastIssue }
            else -> null
        }
        val cachedMsgs = if (lastThread != null) {
            prefs.loadCachedMessages(lastThread.number, lastThread.repoName)
        } else emptyList()
        val savedWait = prefs.loadActiveWait()

        _uiState.value = ChatUiState(
            settings = saved,
            activeMode = if (lastThread != null && lastThread.repoName.equals(saved.secondaryRepo, true)) {
                ModelMode.SEC
            } else saved.modeEnum,
            threads = cachedThreads,
            activeThread = lastThread,
            messages = cachedMsgs,
            activeRunId = savedWait?.lastRunId ?: 0L
        )

        if (saved.isConfigured) {
            if (savedWait != null) {
                val matching = cachedThreads.firstOrNull {
                    it.number == savedWait.issueNumber &&
                        (savedWait.repoName.isBlank() || it.repoName.equals(savedWait.repoName, true) || it.repoName.isBlank())
                }
                if (matching != null && _uiState.value.activeThread == null) {
                    _uiState.update {
                        it.copy(
                            activeThread = matching,
                            activeMode = ModelMode.fromId(savedWait.modeId),
                            messages = prefs.loadCachedMessages(matching.number, matching.repoName)
                        )
                    }
                }
                resumeWaiting(savedWait)
            }
        }
        hasHandledInitialInit = true
    }

    /** Called on EVERY app open / resume — waits 100ms, reloads PAT/settings, recovers cached Action runId, refreshes chats. */
    fun onAppResumed() {
        if (!hasHandledInitialInit) return
        resumeJob?.cancel()
        resumeJob = viewModelScope.launch {
            delay(100L)
            val fresh = prefs.loadSettings()
            val savedWait = prefs.loadActiveWait()
            _uiState.update {
                it.copy(
                    settings = fresh,
                    activeRunId = if (savedWait != null && savedWait.lastRunId > 0L) savedWait.lastRunId else it.activeRunId
                )
            }
            if (!fresh.isConfigured) return@launch

            if (savedWait != null) {
                val targetSettings = fresh.forRepo(savedWait.repoName.ifBlank { fresh.repoNameForMode(ModelMode.fromId(savedWait.modeId)) })
                val runStatus = if (savedWait.lastRunId > 0L) {
                    api.getWorkflowRunById(targetSettings, savedWait.lastRunId, includeSteps = true)
                } else {
                    api.findNewWorkflowRun(
                        targetSettings,
                        startedAtMs = savedWait.startedAtMs,
                        excludeRunId = savedWait.previousRunId,
                        includeSteps = true
                    )
                }
                if (runStatus != null) {
                    _uiState.update { it.copy(workflowStatus = runStatus, activeRunId = runStatus.runId) }
                    if (runStatus.runId > 0L && runStatus.runId != savedWait.lastRunId) {
                        prefs.saveActiveWait(savedWait.copy(lastRunId = runStatus.runId))
                    }
                }
                if (!_uiState.value.isAwaitingReply) {
                    resumeWaiting(savedWait.copy(lastRunId = runStatus?.runId ?: savedWait.lastRunId))
                }
                // Check immediately if the reply arrived while the app was closed
                val msgs = runCatching { api.getThreadMessages(targetSettings, savedWait.issueNumber) }.getOrNull()
                if (msgs != null) {
                    prefs.saveCachedMessages(savedWait.issueNumber, msgs, targetSettings.repo)
                    if (_uiState.value.activeThread?.number == savedWait.issueNumber) {
                        _uiState.update { it.copy(messages = msgs) }
                    }
                    if (msgs.count { it.role == MessageRole.ASSISTANT } > savedWait.expectedReplies) {
                        _uiState.update { it.copy(error = null) }
                        stopPolling()
                    }
                }
            } else {
                val active = _uiState.value.activeThread
                if (active != null) {
                    loadMessages(active.number, active.repoName, showLoader = false)
                }
            }
            refreshThreads(openLastIssue = _uiState.value.activeThread == null && savedWait == null, silent = true)
        }
    }

    private fun targetSettingsForThread(thread: ChatThread): RepoSettings =
        _uiState.value.settings.forRepo(thread.repoName.ifBlank { _uiState.value.settings.repo })

    private fun activeRepoSettings(): RepoSettings {
        val active = _uiState.value.activeThread
        return if (active != null) targetSettingsForThread(active)
        else _uiState.value.settings.forMode(_uiState.value.activeMode)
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
        val currentKey = state.activeThread?.uniqueKey
        val prevHistory = state.threadHistory.toMutableList()
        while (prevHistory.isNotEmpty()) {
            val candidateKey = prevHistory.removeAt(prevHistory.lastIndex)
            if (candidateKey == currentKey) continue
            val thread = state.threads.firstOrNull { it.uniqueKey == candidateKey }
            if (thread != null) {
                prefs.saveLastThreadKey(thread.uniqueKey)
                prefs.saveLastIssueNumber(thread.number)
                val cached = prefs.loadCachedMessages(thread.number, thread.repoName)
                _uiState.update {
                    it.copy(
                        activeThread = thread,
                        activeMode = if (thread.repoName.equals(state.settings.secondaryRepo, true)) ModelMode.SEC else ModelMode.DEEP,
                        threadHistory = prevHistory,
                        messages = cached,
                        isLoadingMessages = cached.isEmpty(),
                        error = null
                    )
                }
                loadMessages(thread.number, thread.repoName, showLoader = cached.isEmpty())
                return true
            }
        }
        if (state.activeThread != null) {
            prefs.saveLastThreadKey(null)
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
                val savedWait = prefs.loadActiveWait()
                val targetSettings = if (savedWait != null && savedWait.repoName.isNotBlank()) {
                    settings.forRepo(savedWait.repoName)
                } else activeRepoSettings()
                val runId = savedWait?.lastRunId?.takeIf { it > 0L } ?: _uiState.value.activeRunId
                val status = when {
                    savedWait != null && savedWait.lastRunId > 0L ->
                        api.getWorkflowRunById(targetSettings, savedWait.lastRunId, includeSteps = true)
                    savedWait != null ->
                        api.findNewWorkflowRun(targetSettings, savedWait.startedAtMs, savedWait.previousRunId, includeSteps = true)
                    runId > 0L ->
                        api.getWorkflowRunById(targetSettings, runId, includeSteps = true)
                            ?: api.getLatestWorkflowRun(targetSettings, includeSteps = true)
                    else -> api.getLatestWorkflowRun(targetSettings, includeSteps = true)
                }
                if (status != null) {
                    _uiState.update { it.copy(workflowStatus = status, activeRunId = status.runId) }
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

    fun setTheme(themeId: AppThemeId) {
        updateSettings(_uiState.value.settings.copy(themeId = themeId.id))
    }

    fun setDarkMode(option: DarkModeOption) {
        updateSettings(_uiState.value.settings.copy(darkModeOption = option.id))
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        setDarkMode(if (currentlyDark) DarkModeOption.LIGHT else DarkModeOption.DARK)
    }

    fun updateSettings(newSettings: RepoSettings, notice: String? = null) {
        prefs.saveSettings(newSettings)
        val clean = prefs.loadSettings()
        _uiState.update {
            it.copy(
                settings = clean,
                activeMode = clean.modeEnum,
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
            val primaryRes = runCatching { api.testConnection(clean) }
            val secRes = if (clean.hasSecondaryRepo) {
                runCatching { api.testConnection(clean.forRepo(clean.secondaryRepo)) }
            } else null

            val okPrimary = primaryRes.isSuccess
            val msg = buildString {
                primaryRes.onSuccess { info ->
                    append("14B Coder: ${info.fullName} ✓")
                }.onFailure { exc ->
                    append("14B Coder failed: ${exc.message}")
                }
                if (secRes != null) {
                    append('\n')
                    secRes.onSuccess { info ->
                        append("8B Sec: ${info.fullName} ✓")
                    }.onFailure { exc ->
                        append("8B Sec failed: ${exc.message}")
                    }
                }
            }
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    connectionOk = okPrimary && (secRes == null || secRes.isSuccess),
                    connectionMessage = msg
                )
            }
            if (okPrimary) refreshThreads(openLastIssue = true, silent = true)
        }
    }

    fun pullSystemPromptFromRepo() {
        val settings = activeRepoSettings()
        if (!settings.isConfigured) return
        _uiState.update { it.copy(isSyncingPrompt = true, promptSyncMessage = null) }
        viewModelScope.launch {
            runCatching { api.getRepoFile(settings, "prompts/system_cyber.txt") }
                .onSuccess { file ->
                    cachedPromptSha = file.sha
                    val updated = _uiState.value.settings.copy(systemPrompt = file.content.trim())
                    prefs.saveSettings(updated)
                    _uiState.update {
                        it.copy(
                            settings = updated,
                            isSyncingPrompt = false,
                            promptSyncMessage = "Pulled from ${settings.repo}/prompts/system_cyber.txt"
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
        val settings = activeRepoSettings()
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
                val updated = _uiState.value.settings.copy(systemPrompt = promptText.trim())
                prefs.saveSettings(updated)
                _uiState.update {
                    it.copy(
                        settings = updated,
                        isSyncingPrompt = false,
                        promptSyncMessage = "Saved to ${settings.repo}/prompts/system_cyber.txt"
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

    fun triggerWorkflow(
        workflowFile: String,
        label: String,
        inputs: Map<String, String> = emptyMap(),
        useSecondaryRepo: Boolean = false
    ) {
        val base = _uiState.value.settings
        if (!base.isConfigured) return
        val target = if (useSecondaryRepo && base.hasSecondaryRepo) base.forRepo(base.secondaryRepo) else base
        _uiState.update { it.copy(isDispatchingWorkflow = true, dispatchMessage = null) }
        viewModelScope.launch {
            runCatching { api.dispatchWorkflow(target, workflowFile, inputs = inputs) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isDispatchingWorkflow = false,
                            dispatchMessage = "Triggered $label on ${target.repo}"
                        )
                    }
                }
                .onFailure { exc ->
                    _uiState.update {
                        it.copy(
                            isDispatchingWorkflow = false,
                            dispatchMessage = "Failed on ${target.repo}: ${exc.message}"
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
        prefs.saveLastThreadKey(null)
        prefs.saveLastIssueNumber(null)
        _uiState.update { state ->
            val currentKey = state.activeThread?.uniqueKey
            val updatedHistory = if (currentKey != null) {
                (state.threadHistory.filterNot { it == currentKey } + currentKey).takeLast(12)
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
            val primaryDeferred = async { runCatching { api.listThreads(settings) } }
            val secondaryDeferred = if (settings.hasSecondaryRepo) {
                async { runCatching { api.listThreads(settings.forRepo(settings.secondaryRepo)) } }
            } else null

            val primaryRes = primaryDeferred.await()
            val secRes = secondaryDeferred?.await()

            val primaryList = primaryRes.getOrDefault(emptyList())
            val secList = secRes?.getOrDefault(emptyList()).orEmpty()

            if (primaryRes.isFailure && (secRes == null || secRes.isFailure)) {
                _uiState.update {
                    it.copy(
                        isLoadingThreads = false,
                        error = primaryRes.exceptionOrNull()?.message ?: "Could not load chat threads."
                    )
                }
                return@launch
            }

            val existingTitles = _uiState.value.threads.associate { it.uniqueKey to it.title }
            val merged = (primaryList + secList)
                .map { t ->
                    val fallback = "Encrypted Chat #${t.number}"
                    val cachedTitle = existingTitles[t.uniqueKey]
                    if (t.title == fallback && cachedTitle != null && cachedTitle != fallback) {
                        t.copy(title = cachedTitle)
                    } else t
                }
                .sortedByDescending { it.updatedAt }

            prefs.saveCachedThreads(merged)
            _uiState.update { it.copy(threads = merged, isLoadingThreads = false) }
            if (openLastIssue && _uiState.value.activeThread == null) {
                val lastKey = prefs.loadLastThreadKey()
                val lastNum = prefs.loadLastIssueNumber()
                val match = merged.firstOrNull { !lastKey.isNullOrBlank() && it.uniqueKey == lastKey }
                    ?: merged.firstOrNull { it.number == lastNum }
                if (match != null) selectThread(match)
            }
        }
    }

    fun selectThread(thread: ChatThread) {
        prefs.saveLastThreadKey(thread.uniqueKey)
        prefs.saveLastIssueNumber(thread.number)
        val cached = prefs.loadCachedMessages(thread.number, thread.repoName)
        _uiState.update { state ->
            val currentKey = state.activeThread?.uniqueKey
            val updatedHistory = if (currentKey != null && currentKey != thread.uniqueKey) {
                (state.threadHistory.filterNot { it == currentKey } + currentKey).takeLast(12)
            } else state.threadHistory
            val resolvedMode = if (thread.repoName.equals(state.settings.secondaryRepo, true)) {
                ModelMode.SEC
            } else ModelMode.DEEP
            state.copy(
                activeThread = thread,
                activeMode = resolvedMode,
                threadHistory = updatedHistory,
                messages = cached,
                isLoadingMessages = cached.isEmpty(),
                error = null
            )
        }
        loadMessages(thread.number, thread.repoName, showLoader = cached.isEmpty())
    }

    fun closeThread(thread: ChatThread) {
        val target = targetSettingsForThread(thread)
        if (!target.isConfigured) return
        viewModelScope.launch {
            runCatching { api.closeThread(target, thread.number) }
                .onSuccess {
                    val remaining = _uiState.value.threads.filterNot { it.uniqueKey == thread.uniqueKey }
                    prefs.saveCachedThreads(remaining)
                    prefs.deleteCachedMessages(thread.number, thread.repoName)
                    val wasActive = _uiState.value.activeThread?.uniqueKey == thread.uniqueKey
                    if (wasActive) {
                        stopPolling()
                        prefs.saveLastThreadKey(null)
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
        loadMessages(active.number, active.repoName, showLoader = false)
    }

    private fun loadMessages(issueNumber: Int, repoName: String, showLoader: Boolean) {
        val settings = _uiState.value.settings.forRepo(repoName)
        if (!settings.isConfigured) return
        if (showLoader) {
            _uiState.update { it.copy(isLoadingMessages = true, error = null) }
        }
        viewModelScope.launch {
            runCatching { api.getThreadMessages(settings, issueNumber) }
                .onSuccess { msgs ->
                    prefs.saveCachedMessages(issueNumber, msgs, settings.repo)
                    val anyEnc = msgs.any { it.isEncrypted }
                    val savedWait = prefs.loadActiveWait()
                    val status = if (savedWait != null && savedWait.lastRunId > 0L && savedWait.issueNumber == issueNumber) {
                        api.getWorkflowRunById(settings, savedWait.lastRunId, includeSteps = true)
                            ?: api.getLatestWorkflowRun(settings, includeSteps = true)
                    } else {
                        api.getLatestWorkflowRun(settings, includeSteps = true)
                    }
                    _uiState.update { state ->
                        val updatedThreads = if (anyEnc) {
                            state.threads.map { t ->
                                if (t.number == issueNumber && (t.repoName.equals(settings.repo, true) || t.repoName.isBlank()) && !t.isEncrypted) {
                                    t.copy(isEncrypted = true)
                                } else t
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
                            activeRunId = status?.runId ?: state.activeRunId,
                            isLoadingMessages = false,
                            error = if (msgs.any { it.role == MessageRole.ASSISTANT } &&
                                state.error?.contains("Timed out", ignoreCase = true) == true
                            ) null else state.error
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
        val baseSettings = _uiState.value.settings
        if (!baseSettings.isConfigured) {
            _uiState.update { it.copy(showSettings = true, settingsPage = SettingsPage.GITHUB) }
            return
        }
        if (baseSettings.encryptGitHubChats && !baseSettings.hasValidEncryptionKey) {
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
        val mode = if (currentThread != null && currentThread.repoName.equals(baseSettings.secondaryRepo, true)) {
            ModelMode.SEC
        } else _uiState.value.activeMode
        val targetSettings = if (currentThread != null) targetSettingsForThread(currentThread)
        else baseSettings.forMode(mode)

        val knownReplies = _uiState.value.messages.count { it.role == MessageRole.ASSISTANT }
        val prevRunId = _uiState.value.workflowStatus?.runId ?: _uiState.value.activeRunId
        _uiState.update { it.copy(isSending = true, error = null) }

        viewModelScope.launch {
            runCatching {
                if (currentThread == null) {
                    val created = api.createThread(targetSettings, prompt, mode)
                    val msgs = api.getThreadMessages(targetSettings, created.number)
                    Pair(created, msgs)
                } else {
                    val sent = api.sendMessage(targetSettings, currentThread.number, prompt, mode)
                    Pair(currentThread, _uiState.value.messages + sent)
                }
            }.onSuccess { (thread, msgs) ->
                prefs.saveLastThreadKey(thread.uniqueKey)
                prefs.saveLastIssueNumber(thread.number)
                prefs.saveCachedMessages(thread.number, msgs, targetSettings.repo)
                val updatedThreads = if (_uiState.value.threads.any { it.uniqueKey == thread.uniqueKey }) {
                    _uiState.value.threads
                } else {
                    listOf(thread) + _uiState.value.threads
                }
                prefs.saveCachedThreads(updatedThreads)
                _uiState.update {
                    it.copy(
                        activeThread = thread,
                        activeMode = mode,
                        threads = updatedThreads,
                        messages = msgs,
                        isSending = false,
                        activeRunId = 0L,
                        workflowStatus = null,
                        error = null
                    )
                }
                val waitState = ActiveWaitState(
                    issueNumber = thread.number,
                    startedAtMs = System.currentTimeMillis(),
                    expectedReplies = if (currentThread == null) 0 else knownReplies,
                    modeId = mode.id,
                    lastRunId = 0L,
                    previousRunId = prevRunId,
                    repoName = targetSettings.repo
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
        val savedWait = prefs.loadActiveWait()
        val settings = if (savedWait != null && savedWait.repoName.isNotBlank()) {
            _uiState.value.settings.forRepo(savedWait.repoName)
        } else activeRepoSettings()
        val runId = savedWait?.lastRunId?.takeIf { it > 0L }
            ?: _uiState.value.workflowStatus?.runId ?: 0L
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
                            statusNotice = "Cancelled GitHub Actions run #$runId"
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

        var trackedRunId = waitState.lastRunId
        val initialElapsed = ((System.currentTimeMillis() - waitState.startedAtMs) / 1000L).toInt()
            .coerceAtLeast(0)
        _uiState.update {
            it.copy(
                isAwaitingReply = true,
                waitStartedAtMs = waitState.startedAtMs,
                activeRunId = trackedRunId,
                pollElapsedSeconds = initialElapsed
            )
        }

        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = ((System.currentTimeMillis() - waitState.startedAtMs) / 1000L).toInt()
                    .coerceAtLeast(0)
                _uiState.update { it.copy(pollElapsedSeconds = elapsed) }
                delay(1_000L)
            }
        }

        pollJob = viewModelScope.launch {
            val base = _uiState.value.settings
            val targetRepo = waitState.repoName.ifBlank { base.repoNameForMode(ModelMode.fromId(waitState.modeId)) }
            val settings = base.forRepo(targetRepo)
            val maxWaitMs = base.waitTimeoutSeconds.coerceIn(120, 1800) * 1000L
            val pollDelayMs = base.pollIntervalSeconds.coerceIn(6, 30) * 1000L

            while (System.currentTimeMillis() - waitState.startedAtMs < maxWaitMs) {
                val status = if (trackedRunId > 0L) {
                    api.getWorkflowRunById(settings, trackedRunId, includeSteps = true)
                } else {
                    api.findNewWorkflowRun(
                        settings,
                        startedAtMs = waitState.startedAtMs,
                        excludeRunId = waitState.previousRunId,
                        includeSteps = true
                    )
                }
                if (status != null) {
                    if (status.runId > 0L && status.runId != trackedRunId) {
                        trackedRunId = status.runId
                        prefs.saveActiveWait(waitState.copy(lastRunId = trackedRunId, repoName = settings.repo))
                    }
                    _uiState.update { it.copy(workflowStatus = status, activeRunId = trackedRunId) }
                }

                val msgs = runCatching {
                    api.getThreadMessages(settings, waitState.issueNumber)
                }.getOrNull()

                if (msgs != null) {
                    prefs.saveCachedMessages(waitState.issueNumber, msgs, settings.repo)
                    val isViewing = _uiState.value.activeThread?.number == waitState.issueNumber
                    if (isViewing) {
                        _uiState.update { it.copy(messages = msgs) }
                    }
                    val replyCount = msgs.count { it.role == MessageRole.ASSISTANT }
                    if (replyCount > waitState.expectedReplies) {
                        val lastEnc = msgs.lastOrNull { it.role == MessageRole.ASSISTANT }?.isEncrypted ?: base.encryptGitHubChats
                        NotificationHelper.notifyReplyReady(
                            getApplication(),
                            waitState.issueNumber,
                            lastEnc
                        )
                        _uiState.update { it.copy(error = null) }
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
                            error = "Action #${status.runId} ended: ${status.conclusion}. Tap status to inspect logs."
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
        resumeJob?.cancel()
        super.onCleared()
    }
}
