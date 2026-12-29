package com.cyberllm.chat.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.ui.settings.SettingsScreen
import com.cyberllm.chat.ui.theme.AccentCyan
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.showSettings) {
        SettingsScreen(state = state, viewModel = viewModel)
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var draft by rememberSaveable { mutableStateOf("") }
    var attachedName by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedContent by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                ?: "attachment.txt"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
            val maxBytes = 16_000
            val text = String(bytes.take(maxBytes).toByteArray(), Charsets.UTF_8)
            attachedName = if (bytes.size > maxBytes) "$name (first 16 KB)" else name
            attachedContent = text
        }
    }

    LaunchedEffect(state.statusNotice) {
        if (state.statusNotice != null) {
            delay(2500)
            viewModel.clearNotice()
        }
    }

    LaunchedEffect(state.messages.size, state.isAwaitingReply) {
        val total = state.messages.size + if (state.isAwaitingReply) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ThreadsDrawer(
                threads = state.threads,
                activeNumber = state.activeThread?.number,
                isLoading = state.isLoadingThreads,
                repoLabel = if (state.settings.isConfigured) {
                    "${state.settings.owner}/${state.settings.repo}"
                } else {
                    "Not connected"
                },
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelect = { thread ->
                    viewModel.selectThread(thread)
                    scope.launch { drawerState.close() }
                },
                onCloseThread = { thread -> viewModel.closeThread(thread) },
                onRefresh = { viewModel.refreshThreads() }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(BgObsidian)
                .imePadding(),
            containerColor = BgObsidian,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SurfaceSlate,
                        titleContentColor = TextPrimary
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Chats")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = state.activeThread?.title ?: "Cyber LLM",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            val s = state.settings
                            val pillText = when {
                                !s.isConfigured -> "Setup required"
                                s.encryptGitHubChats && !s.hasValidEncryptionKey -> "Encryption key needed"
                                state.isAwaitingReply -> {
                                    "${ReplyParser.formatStopwatch(state.pollElapsedSeconds)} • ${state.workflowStatus?.currentPhaseLabel ?: "Starting"}"
                                }
                                else -> buildString {
                                    state.activeThread?.let { append("#${it.number} • ") }
                                    append(state.activeMode.shortLabel)
                                    append(if (s.useHistory) " • ${s.maxHistoryTurns}ctx" else " • 0ctx")
                                    if (s.useRag) append(" • RAG")
                                    if (s.encryptGitHubChats && s.hasValidEncryptionKey) append(" • E2EE")
                                }
                            }
                            StatusPill(
                                label = pillText,
                                isActive = state.isAwaitingReply,
                                isError = !s.isConfigured || (s.encryptGitHubChats && !s.hasValidEncryptionKey),
                                onClick = {
                                    when {
                                        !s.isConfigured -> viewModel.openSettings(SettingsPage.GITHUB)
                                        s.encryptGitHubChats && !s.hasValidEncryptionKey -> viewModel.openSettings(SettingsPage.SECURITY)
                                        state.isAwaitingReply -> viewModel.openPhaseSheet()
                                        else -> viewModel.openSettings(SettingsPage.PROMPTS)
                                    }
                                }
                            )
                        }
                    },
                    actions = {
                        if (state.messages.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, viewModel.exportActiveThreadMarkdown())
                                    }
                                    context.startActivity(Intent.createChooser(share, "Export chat"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Export chat")
                            }
                        }
                        IconButton(onClick = { viewModel.refreshCurrentThread() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                        IconButton(onClick = { viewModel.openSettings(SettingsPage.HOME) }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            bottomBar = {
                ComposerBar(
                    value = draft,
                    onValueChange = { draft = it },
                    activeMode = state.activeMode,
                    onToggleMode = {
                        val next = if (state.activeMode == ModelMode.DEEP) ModelMode.FAST else ModelMode.DEEP
                        viewModel.setActiveMode(next)
                    },
                    attachedName = attachedName,
                    onClearAttachment = {
                        attachedName = null
                        attachedContent = null
                    },
                    onAttachFile = {
                        filePicker.launch(arrayOf("text/*", "application/json", "application/x-yaml", "*/*"))
                    },
                    enabled = !state.isSending,
                    isSending = state.isSending,
                    onSend = {
                        val base = draft.trim()
                        val attachment = attachedContent
                        val fileName = attachedName
                        val fullPrompt = if (!attachment.isNullOrBlank() && !fileName.isNullOrBlank()) {
                            "$base\n\nAttached file (`$fileName`):\n```\n$attachment\n```".trim()
                        } else {
                            base
                        }
                        if (fullPrompt.isNotBlank()) {
                            draft = ""
                            attachedName = null
                            attachedContent = null
                            viewModel.sendPrompt(fullPrompt)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (state.statusNotice != null) {
                    Surface(
                        color = AccentEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentEmerald,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (state.error != null) {
                    Surface(
                        color = DangerRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearError() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Dismiss error",
                                    tint = DangerRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                when {
                    state.isLoadingMessages -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AccentEmerald)
                        }
                    }

                    state.messages.isEmpty() && !state.isAwaitingReply -> {
                        EmptyState(
                            isConfigured = state.settings.isConfigured,
                            mode = state.activeMode,
                            quickPrompts = state.settings.quickPrompts,
                            onConfigure = { viewModel.openSettings(SettingsPage.GITHUB) },
                            onPickPrompt = { viewModel.sendPrompt(it) }
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.messages, key = { it.id }) { msg ->
                                MessageBubble(message = msg, settings = state.settings)
                            }
                            if (state.isAwaitingReply) {
                                item(key = "waiting-indicator") {
                                    WaitingReplyBubble(
                                        elapsedSeconds = state.pollElapsedSeconds,
                                        pollIntervalSeconds = state.settings.pollIntervalSeconds,
                                        workflowStatus = state.workflowStatus,
                                        modelLabel = state.activeMode.shortLabel,
                                        onTapPhase = { viewModel.openPhaseSheet() },
                                        onStop = { viewModel.stopPolling() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showPhaseSheet) {
        LivePhaseSheet(
            elapsedSeconds = state.pollElapsedSeconds,
            isAwaiting = state.isAwaitingReply,
            workflowStatus = state.workflowStatus,
            isCancelling = state.isCancellingRun,
            onCancelRun = { viewModel.cancelActiveRun() },
            onOpenGitHub = { url ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            },
            onDismiss = { viewModel.closePhaseSheet() }
        )
    }
}

@Composable
private fun ThreadsDrawer(
    threads: List<ChatThread>,
    activeNumber: Int?,
    isLoading: Boolean,
    repoLabel: String,
    onNewChat: () -> Unit,
    onSelect: (ChatThread) -> Unit,
    onCloseThread: (ChatThread) -> Unit,
    onRefresh: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(threads, search) {
        if (search.isBlank()) threads
        else threads.filter {
            it.title.contains(search, ignoreCase = true) || "#${it.number}".contains(search)
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = SurfaceSlate,
        modifier = Modifier.fillMaxHeight()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Chats", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = repoLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh chats")
                }
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onNewChat,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Chat")
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search chats…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BorderSubtle)
            Spacer(Modifier.height(8.dp))

            if (isLoading && threads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = AccentEmerald)
                }
            } else if (filtered.isEmpty()) {
                Text(
                    text = if (threads.isEmpty()) "No open threads yet." else "No matching chats.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.number }) { thread ->
                        val selected = thread.number == activeNumber
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) SurfaceElevated else SurfaceSlate,
                            border = if (selected) BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.4f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(thread) }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "#${thread.number} • ${thread.commentsCount} replies",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onCloseThread(thread) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Close chat",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    isConfigured: Boolean,
    mode: ModelMode,
    quickPrompts: List<String>,
    onConfigure: () -> Unit,
    onPickPrompt: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = SurfaceElevated,
            border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.4f)),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Cyber LLM Bridge", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isConfigured) {
                "Mode: ${mode.displayName} • Multi-turn context & RAG enabled. Tap the top status pill anytime to check live phases or edit prompts."
            } else {
                "Connect your GitHub repository and fine-grained PAT to start chatting."
            },
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(20.dp))

        if (!isConfigured) {
            Button(
                onClick = onConfigure,
                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
            ) {
                Text("Connect GitHub Repo")
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickPrompts.forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPickPrompt(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    activeMode: ModelMode,
    onToggleMode: () -> Unit,
    attachedName: String?,
    onClearAttachment: () -> Unit,
    onAttachFile: () -> Unit,
    enabled: Boolean,
    isSending: Boolean,
    onSend: () -> Unit
) {
    Surface(
        color = SurfaceSlate,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (activeMode == ModelMode.FAST) AccentCyan.copy(alpha = 0.5f)
                        else AccentEmerald.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleMode)
                ) {
                    Text(
                        text = if (activeMode == ModelMode.FAST) "⚡ Fast 3B" else "🛡 Deep 8B",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = if (activeMode == ModelMode.FAST) AccentCyan else AccentEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (attachedName != null) {
                    Surface(
                        shape = CircleShape,
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = attachedName,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove attachment",
                                tint = TextSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(onClick = onClearAttachment)
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onAttachFile,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = "Attach file",
                        tint = TextSecondary
                    )
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = { Text("Ask cyber-llm…", color = TextSecondary) },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgObsidian,
                        unfocusedContainerColor = BgObsidian,
                        focusedBorderColor = AccentEmerald,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                val canSend = enabled && (value.isNotBlank() || attachedName != null)
                Surface(
                    shape = CircleShape,
                    color = if (canSend) AccentEmerald else SurfaceElevated,
                    modifier = Modifier
                        .size(46.dp)
                        .clickable(enabled = canSend, onClick = onSend)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (canSend) BgObsidian else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
