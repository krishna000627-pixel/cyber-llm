package com.cyberllm.chat.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cyberllm.chat.data.ChatThread
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.ui.settings.SettingsScreen
import com.cyberllm.chat.ui.theme.CyberTheme
import com.cyberllm.chat.ui.theme.JetBrainsMono
import com.cyberllm.chat.ui.theme.OutfitFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val p = CyberTheme.palette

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

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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

    val showScrollBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 3 && lastVisible < total - 2
        }
    }

    // Proper in-app Back stack: Phase sheet -> Drawer -> Previous thread / Home chat
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && state.showPhaseSheet) {
        viewModel.closePhaseSheet()
    }
    BackHandler(enabled = !drawerState.isOpen && !state.showPhaseSheet && (state.activeThread != null || state.threadHistory.isNotEmpty())) {
        viewModel.goBackFromChat()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = if (p.isDark) 0.62f else 0.36f),
        drawerContent = {
            ThreadsDrawer(
                threads = state.threads,
                activeKey = state.activeThread?.uniqueKey,
                secondaryRepoName = state.settings.secondaryRepo,
                isLoading = state.isLoadingThreads,
                repoLabel = if (state.settings.isConfigured) {
                    if (state.settings.hasSecondaryRepo) "${state.settings.owner} • 2 repos"
                    else "${state.settings.owner}/${state.settings.repo}"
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
                onRefresh = { viewModel.refreshThreads() },
                onToggleDark = { viewModel.toggleQuickDarkLight(p.isDark) },
                onOpenAppearance = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettings(SettingsPage.APPEARANCE)
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettings(SettingsPage.HOME)
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bg)
                .imePadding(),
            containerColor = p.bg,
            topBar = {
                ChatTopBar(
                    title = state.activeThread?.title ?: "Cyber LLM",
                    pillText = run {
                        val s = state.settings
                        when {
                            !s.isConfigured -> "Setup required"
                            s.encryptGitHubChats && !s.hasValidEncryptionKey -> "Key required"
                            state.isAwaitingReply -> "${ReplyParser.formatStopwatch(state.pollElapsedSeconds)} • ${state.workflowStatus?.currentPhaseLabel ?: "Starting"}"
                            else -> buildString {
                                state.activeThread?.let { append("#${it.number} • ") }
                                append(state.activeMode.shortLabel)
                                if (s.useRag) append(" • RAG")
                                if (s.encryptGitHubChats && s.hasValidEncryptionKey) append(" • E2EE")
                            }
                        }
                    },
                    isActive = state.isAwaitingReply,
                    isError = !state.settings.isConfigured || (state.settings.encryptGitHubChats && !state.settings.hasValidEncryptionKey),
                    hasMessages = state.messages.isNotEmpty(),
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onTapStatus = {
                        val s = state.settings
                        when {
                            !s.isConfigured -> viewModel.openSettings(SettingsPage.GITHUB)
                            s.encryptGitHubChats && !s.hasValidEncryptionKey -> viewModel.openSettings(SettingsPage.SECURITY)
                            state.isAwaitingReply -> viewModel.openPhaseSheet()
                            else -> viewModel.openSettings(SettingsPage.MODEL)
                        }
                    },
                    onExport = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, viewModel.exportActiveThreadMarkdown())
                        }
                        context.startActivity(Intent.createChooser(share, "Export chat"))
                    },
                    onRefresh = { viewModel.refreshCurrentThread() },
                    onOpenSettings = { viewModel.openSettings(SettingsPage.HOME) }
                )
            },
            bottomBar = {
                ComposerBar(
                    value = draft,
                    onValueChange = { draft = it },
                    activeMode = state.activeMode,
                    modeLocked = state.activeThread != null,
                    hasSecondaryRepo = state.settings.hasSecondaryRepo,
                    onSelectMode = { viewModel.setActiveMode(it) },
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
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            draft = ""
                            attachedName = null
                            attachedContent = null
                            viewModel.sendPrompt(fullPrompt)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Soft ambient radial glow behind canvas
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(p.glowPrimary, Color.Transparent),
                                radius = 780f
                            )
                        )
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = state.statusNotice != null) {
                        Surface(
                            color = p.accentSoft,
                            border = BorderStroke(1.dp, p.accent.copy(alpha = 0.28f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = state.statusNotice.orEmpty(),
                                fontFamily = OutfitFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = state.error != null) {
                        Surface(
                            color = p.dangerSoft,
                            border = BorderStroke(1.dp, p.danger.copy(alpha = 0.38f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.error.orEmpty(),
                                    fontFamily = OutfitFont,
                                    fontSize = 12.5.sp,
                                    color = p.danger,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearError() },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss error",
                                        tint = p.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    when {
                        state.isLoadingMessages -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = p.accent, trackColor = p.accentSoft)
                            }
                        }

                        state.messages.isEmpty() && !state.isAwaitingReply -> {
                            EmptyState(
                                isConfigured = state.settings.isConfigured,
                                isEncrypted = state.settings.encryptGitHubChats && state.settings.hasValidEncryptionKey,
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
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = 20.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.messages, key = { it.id }) { msg ->
                                    val isLatestAssistant = !state.isAwaitingReply &&
                                        msg.id == state.messages.lastOrNull { it.role == com.cyberllm.chat.data.MessageRole.ASSISTANT }?.id
                                    MessageBubble(
                                        message = msg,
                                        settings = state.settings,
                                        onDeepen = if (isLatestAssistant) { { viewModel.sendDeepenFollowUp() } } else null
                                    )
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

                // Floating scroll-to-bottom button
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollBottom,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = p.surface,
                        border = BorderStroke(1.dp, p.border),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                scope.launch {
                                    val last = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    listState.animateScrollToItem(last)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = "Scroll to latest",
                                tint = p.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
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
private fun ChatTopBar(
    title: String,
    pillText: String,
    isActive: Boolean,
    isError: Boolean,
    hasMessages: Boolean,
    onOpenDrawer: () -> Unit,
    onTapStatus: () -> Unit,
    onExport: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = CyberTheme.palette
    Surface(
        color = p.surfaceGlass,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Chats", tint = p.textPrimary)
                }
                Spacer(Modifier.width(2.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        fontFamily = OutfitFont,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(
                        label = pillText,
                        isActive = isActive,
                        isError = isError,
                        onClick = onTapStatus
                    )
                }
                if (hasMessages) {
                    IconButton(onClick = onExport, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Export chat",
                            tint = p.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = p.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = p.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = p.borderSubtle)
        }
    }
}

@Composable
private fun ThreadsDrawer(
    threads: List<ChatThread>,
    activeKey: String?,
    secondaryRepoName: String,
    isLoading: Boolean,
    repoLabel: String,
    onNewChat: () -> Unit,
    onSelect: (ChatThread) -> Unit,
    onCloseThread: (ChatThread) -> Unit,
    onRefresh: () -> Unit,
    onToggleDark: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = CyberTheme.palette
    var search by remember { mutableStateOf("") }
    val filtered = remember(threads, search) {
        if (search.isBlank()) threads
        else threads.filter {
            it.title.contains(search, ignoreCase = true) || "#${it.number}".contains(search)
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = p.surface,
        drawerContentColor = p.textPrimary,
        modifier = Modifier
            .width(304.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Drawer brand header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                BrandEmblem(size = 38.dp, cornerRadius = 11.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Cyber LLM",
                        fontFamily = OutfitFont,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    Text(
                        text = repoLabel,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh chats",
                        tint = p.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onNewChat,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.accent,
                    contentColor = p.onAccent
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New conversation", fontFamily = OutfitFont, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(12.dp))
            // Clean pill search bar
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = p.surfaceElevated,
                border = BorderStroke(1.dp, p.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text(
                                "Search threads…",
                                fontFamily = OutfitFont,
                                fontSize = 13.5.sp,
                                color = p.textMuted
                            )
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = OutfitFont,
                                fontSize = 13.5.sp,
                                color = p.textPrimary
                            ),
                            cursorBrush = SolidColor(p.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (search.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = p.textMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { search = "" }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RECENT THREADS",
                    fontFamily = OutfitFont,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = p.textMuted
                )
                Text(
                    "${filtered.size}",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = p.textMuted
                )
            }
            Spacer(Modifier.height(8.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (isLoading && threads.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = p.accent)
                    }
                } else if (filtered.isEmpty()) {
                    Text(
                        text = if (threads.isEmpty()) "No open threads yet.\nStart a conversation above." else "No threads match \"$search\".",
                        fontFamily = OutfitFont,
                        fontSize = 13.sp,
                        color = p.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(filtered, key = { it.uniqueKey }) { thread ->
                            val selected = thread.uniqueKey == activeKey
                            val isSec = thread.repoName.equals(secondaryRepoName, ignoreCase = true) && secondaryRepoName.isNotBlank()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) p.accentSoft else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, p.accent.copy(alpha = 0.28f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(thread) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(26.dp)
                                                .clip(CircleShape)
                                                .background(p.accent)
                                        )
                                        Spacer(Modifier.width(9.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = thread.title,
                                            fontFamily = OutfitFont,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) p.textPrimary else p.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "#${thread.number} • ${thread.commentsCount}r",
                                                fontFamily = JetBrainsMono,
                                                fontSize = 10.sp,
                                                color = p.textMuted
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = if (isSec) p.accentSecondarySoft else p.surfaceElevated,
                                                border = BorderStroke(
                                                    0.5.dp,
                                                    if (isSec) p.accentSecondary.copy(alpha = 0.4f) else p.border
                                                )
                                            ) {
                                                Text(
                                                    text = if (isSec) "8B" else "14B",
                                                    fontFamily = JetBrainsMono,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSec) p.accentSecondary else p.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = if (thread.isEncrypted) p.accentSoft else p.warningSoft,
                                                border = BorderStroke(
                                                    0.5.dp,
                                                    if (thread.isEncrypted) p.accent.copy(alpha = 0.35f)
                                                    else p.warning.copy(alpha = 0.35f)
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (thread.isEncrypted) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                                        contentDescription = null,
                                                        tint = if (thread.isEncrypted) p.accent else p.warning,
                                                        modifier = Modifier.size(9.dp)
                                                    )
                                                    Text(
                                                        text = if (thread.isEncrypted) "E2EE" else "plain",
                                                        fontFamily = JetBrainsMono,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (thread.isEncrypted) p.accent else p.warning
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { onCloseThread(thread) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Close chat",
                                            tint = p.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Drawer footer: quick theme & settings bar
            HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenAppearance)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = p.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Themes",
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textPrimary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleDark)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (p.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle light/dark",
                            tint = p.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSettings)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = p.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    isConfigured: Boolean,
    isEncrypted: Boolean,
    mode: ModelMode,
    quickPrompts: List<String>,
    onConfigure: () -> Unit,
    onPickPrompt: (String) -> Unit
) {
    val p = CyberTheme.palette
    val promptIcons = listOf(Icons.Rounded.Security, Icons.Rounded.Shield, Icons.Rounded.Code)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero emblem with soft aura
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .background(
                        Brush.radialGradient(listOf(p.glowPrimary, Color.Transparent))
                    )
            )
            BrandEmblem(size = 72.dp, cornerRadius = 20.dp)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (isConfigured) "What should we audit?" else "Connect your bridge",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = p.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isConfigured) {
                "Encrypted GitHub runner powered by ${mode.displayName}."
            } else {
                "Link your GitHub repo and fine-grained PAT to start encrypted security chats."
            },
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = p.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        if (isConfigured) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = p.surface,
                    border = BorderStroke(1.dp, p.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            if (mode == ModelMode.SEC) Icons.Rounded.Security else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = p.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "${mode.shortLabel} active",
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = p.textSecondary
                        )
                    }
                }
                if (isEncrypted) {
                    Surface(
                        shape = CircleShape,
                        color = p.accentSoft,
                        border = BorderStroke(1.dp, p.accent.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = p.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "AES-256 E2EE",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                color = p.accent
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        if (!isConfigured) {
            Button(
                onClick = onConfigure,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = p.accent,
                    contentColor = p.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 13.dp)
            ) {
                Text("Connect GitHub Repo", fontFamily = OutfitFont, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                quickPrompts.forEachIndexed { idx, prompt ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = p.surface,
                        border = BorderStroke(1.dp, p.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickPrompt(prompt) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = p.accentSoft,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = promptIcons[idx % promptIcons.size],
                                        contentDescription = null,
                                        tint = p.accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Text(
                                text = prompt,
                                fontFamily = OutfitFont,
                                fontSize = 13.5.sp,
                                lineHeight = 18.5.sp,
                                color = p.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = p.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
    modeLocked: Boolean,
    hasSecondaryRepo: Boolean,
    onSelectMode: (ModelMode) -> Unit,
    attachedName: String?,
    onClearAttachment: () -> Unit,
    onAttachFile: () -> Unit,
    enabled: Boolean,
    isSending: Boolean,
    onSend: () -> Unit
) {
    val p = CyberTheme.palette
    val canSend = enabled && (value.isNotBlank() || attachedName != null)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, p.bg.copy(alpha = 0.92f), p.bg))
            )
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = p.surface,
            border = BorderStroke(1.dp, if (value.isNotBlank()) p.accent.copy(alpha = 0.35f) else p.border),
            shadowElevation = if (p.isDark) 0.dp else 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Attachment chip
                AnimatedVisibility(visible = attachedName != null) {
                    if (attachedName != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = p.accentSecondarySoft,
                            border = BorderStroke(1.dp, p.accentSecondary.copy(alpha = 0.3f)),
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AttachFile,
                                    contentDescription = null,
                                    tint = p.accentSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = attachedName,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 10.5.sp,
                                    color = p.accentSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove attachment",
                                    tint = p.accentSecondary,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable(onClick = onClearAttachment)
                                )
                            }
                        }
                    }
                }

                // Text input area
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    maxLines = 5,
                    textStyle = TextStyle(
                        fontFamily = OutfitFont,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = p.textPrimary
                    ),
                    cursorBrush = SolidColor(p.accent),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = "Message cyber-llm…",
                                    fontFamily = OutfitFont,
                                    fontSize = 15.sp,
                                    color = p.textMuted
                                )
                            }
                            inner()
                        }
                    }
                )

                // Compact action row: Attach • Fast/Deep toggle • Send
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = p.surfaceElevated,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onAttachFile)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.AttachFile,
                                    contentDescription = "Attach file",
                                    tint = p.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        // Dual-repo switcher (locked to thread repo once a conversation is open)
                        if (modeLocked || !hasSecondaryRepo) {
                            Surface(
                                shape = CircleShape,
                                color = if (activeMode == ModelMode.DEEP) p.accentSoft else p.accentSecondarySoft,
                                border = BorderStroke(
                                    1.dp,
                                    (if (activeMode == ModelMode.DEEP) p.accent else p.accentSecondary).copy(alpha = 0.35f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (activeMode == ModelMode.DEEP) Icons.Rounded.Code else Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (activeMode == ModelMode.DEEP) p.accent else p.accentSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (activeMode == ModelMode.DEEP) "14B Coder" else "8B Sec",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (activeMode == ModelMode.DEEP) p.accent else p.accentSecondary
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = p.surfaceElevated,
                                border = BorderStroke(1.dp, p.borderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ModePillSegment(
                                        label = "14B Coder",
                                        selected = activeMode == ModelMode.DEEP,
                                        accent = p.accent,
                                        onClick = { onSelectMode(ModelMode.DEEP) }
                                    )
                                    ModePillSegment(
                                        label = "8B Sec",
                                        selected = activeMode == ModelMode.SEC,
                                        accent = p.accentSecondary,
                                        onClick = { onSelectMode(ModelMode.SEC) }
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (canSend) p.accent else p.surfaceElevated,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend, onClick = onSend)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(17.dp),
                                    strokeWidth = 2.dp,
                                    color = p.onAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Send",
                                    tint = if (canSend) p.onAccent else p.textMuted,
                                    modifier = Modifier.size(19.dp)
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
private fun ModePillSegment(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val p = CyberTheme.palette
    Surface(
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = if (p.isDark) 0.18f else 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.35f)) else null,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else p.textMuted,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
