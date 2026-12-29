package com.cyberllm.chat.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var draft by rememberSaveable { mutableStateOf("") }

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
                            val statusText = when {
                                !state.settings.isConfigured -> "Setup required"
                                state.isAwaitingReply -> state.workflowStatus?.displayLabel ?: "Running"
                                state.activeThread != null -> "#${state.activeThread!!.number} • ${state.settings.modelLabel}"
                                else -> state.settings.modelLabel
                            }
                            StatusPill(
                                label = statusText,
                                isActive = state.isAwaitingReply,
                                isError = !state.settings.isConfigured
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.refreshCurrentThread() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                        IconButton(onClick = { viewModel.openSettings() }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            bottomBar = {
                ComposerBar(
                    value = draft,
                    onValueChange = { draft = it },
                    enabled = !state.isSending,
                    isSending = state.isSending,
                    onSend = {
                        val toSend = draft
                        draft = ""
                        viewModel.sendPrompt(toSend)
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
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
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AccentEmerald)
                        }
                    }

                    state.messages.isEmpty() && !state.isAwaitingReply -> {
                        EmptyState(
                            isConfigured = state.settings.isConfigured,
                            modelLabel = state.settings.modelLabel,
                            onConfigure = { viewModel.openSettings() },
                            onPickPrompt = { viewModel.sendPrompt(it) }
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.messages, key = { it.id }) { msg ->
                                MessageBubble(msg)
                            }
                            if (state.isAwaitingReply) {
                                item(key = "waiting-indicator") {
                                    WaitingReplyBubble(
                                        elapsedSeconds = state.pollElapsedSeconds,
                                        workflowStatus = state.workflowStatus,
                                        modelLabel = state.settings.modelLabel,
                                        onStop = { viewModel.stopPolling() },
                                        onOpenRun = { url ->
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showSettings) {
        SettingsSheet(
            settings = state.settings,
            isTesting = state.isTestingConnection,
            connectionMessage = state.connectionMessage,
            connectionOk = state.connectionOk,
            onSaveAndTest = { viewModel.saveAndTestSettings(it) },
            onDismiss = { viewModel.closeSettings() }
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
    onRefresh: () -> Unit
) {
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

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BorderSubtle)
            Spacer(Modifier.height(8.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = AccentEmerald)
                }
            } else if (threads.isEmpty()) {
                Text(
                    text = "No open issue threads yet. Send a message to create one.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(threads, key = { it.number }) { thread ->
                        val selected = thread.number == activeNumber
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) SurfaceElevated else SurfaceSlate,
                            border = if (selected) BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.4f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(thread) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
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
    modelLabel: String,
    onConfigure: () -> Unit,
    onPickPrompt: (String) -> Unit
) {
    val samples = listOf(
        "Explain OWASP A03 command injection and how to fix it in Python",
        "Give me a quick incident response checklist for a leaked GitHub PAT",
        "Review this GitHub Actions pattern: env vs inline script interpolation"
    )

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
                "Send a prompt below. It opens a GitHub Issue, triggers Ollama ($modelLabel) on GitHub Actions, and returns the reply here."
            } else {
                "Connect your GitHub repository and fine-grained PAT to start chatting with your Actions-hosted Ollama model."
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
                samples.forEach { prompt ->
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
    enabled: Boolean,
    isSending: Boolean,
    onSend: () -> Unit
) {
    Surface(
        color = SurfaceSlate,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("Ask cyber-llm...", color = TextSecondary) },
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
            Surface(
                shape = CircleShape,
                color = if (enabled && value.isNotBlank()) AccentEmerald else SurfaceElevated,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(enabled = enabled && value.isNotBlank(), onClick = onSend)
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
                            tint = if (enabled && value.isNotBlank()) BgObsidian else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
