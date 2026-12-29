package com.cyberllm.chat.ui.settings

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cyberllm.chat.data.ChatCrypto
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.ui.ChatUiState
import com.cyberllm.chat.ui.ChatViewModel
import com.cyberllm.chat.ui.SettingsPage
import com.cyberllm.chat.ui.theme.AccentAmber
import com.cyberllm.chat.ui.theme.AccentCyan
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: ChatUiState,
    viewModel: ChatViewModel
) {
    val page = state.settingsPage
    val title = when (page) {
        SettingsPage.HOME -> "Settings"
        SettingsPage.GITHUB -> "GitHub Bridge"
        SettingsPage.SECURITY -> "Security & Encryption"
        SettingsPage.PROMPTS -> "System Prompt & Context"
        SettingsPage.MODEL -> "Model & Timer"
        SettingsPage.DISPLAY -> "Display & Cache"
        SettingsPage.ABOUT -> "About & Diagnostics"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceSlate,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (page == SettingsPage.HOME) viewModel.closeSettings()
                            else viewModel.navigateSettings(SettingsPage.HOME)
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(title, style = MaterialTheme.typography.titleMedium) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                SettingsPage.HOME -> SettingsHomeContent(state, viewModel)
                SettingsPage.GITHUB -> GitHubSettingsContent(state, viewModel)
                SettingsPage.SECURITY -> SecuritySettingsContent(state, viewModel)
                SettingsPage.PROMPTS -> PromptSettingsContent(state, viewModel)
                SettingsPage.MODEL -> ModelSettingsContent(state, viewModel)
                SettingsPage.DISPLAY -> DisplaySettingsContent(state, viewModel)
                SettingsPage.ABOUT -> AboutSettingsContent(state)
            }
        }
    }
}

@Composable
private fun SettingsHomeContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    SettingsNavCard(
        icon = Icons.Default.Cloud,
        title = "GitHub Bridge",
        subtitle = if (s.isConfigured) "${s.owner}/${s.repo}" else "Not connected — tap to configure",
        onClick = { viewModel.navigateSettings(SettingsPage.GITHUB) }
    )
    SettingsNavCard(
        icon = Icons.Default.Lock,
        title = "Security & Encryption",
        subtitle = when {
            !s.encryptGitHubChats -> "Local encrypted • GitHub E2EE disabled"
            s.hasValidEncryptionKey -> "AES-256-GCM active (local + GitHub E2EE)"
            else -> "Action needed — set Chat Encryption Key"
        },
        onClick = { viewModel.navigateSettings(SettingsPage.SECURITY) }
    )
    SettingsNavCard(
        icon = Icons.Default.Psychology,
        title = "System Prompt & Context",
        subtitle = "${if (s.useHistory) "${s.maxHistoryTurns} turns" else "No history"} • ${if (s.useRag) "RAG top-${s.ragTopK}" else "RAG off"}",
        onClick = { viewModel.navigateSettings(SettingsPage.PROMPTS) }
    )
    SettingsNavCard(
        icon = Icons.Default.Speed,
        title = "Model & Timer",
        subtitle = "${s.modeEnum.shortLabel} default • ${s.pollIntervalSeconds}s poll • ${s.waitTimeoutSeconds / 60}m timeout",
        onClick = { viewModel.navigateSettings(SettingsPage.MODEL) }
    )
    SettingsNavCard(
        icon = Icons.Default.Palette,
        title = "Display & Cache",
        subtitle = "Markdown ${if (s.renderMarkdown) "on" else "off"} • Timer badge ${if (s.showTimerBadge) "on" else "off"}",
        onClick = { viewModel.navigateSettings(SettingsPage.DISPLAY) }
    )
    SettingsNavCard(
        icon = Icons.Default.Info,
        title = "About & Diagnostics",
        subtitle = "Cyber LLM v0.4.0 • Last run: ${state.workflowStatus?.currentPhaseLabel ?: "Unknown"}",
        onClick = { viewModel.navigateSettings(SettingsPage.ABOUT) }
    )
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
        }
    }
}

@Composable
private fun GitHubSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    var owner by remember(state.settings.owner) { mutableStateOf(state.settings.owner) }
    var repo by remember(state.settings.repo) { mutableStateOf(state.settings.repo) }
    var token by remember(state.settings.token) { mutableStateOf(state.settings.token) }
    var showToken by remember { mutableStateOf(false) }

    Text(
        "Token stays strictly on this device (cloud backup and device transfer are disabled).",
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary
    )
    OutlinedTextField(
        value = owner,
        onValueChange = { owner = it },
        label = { Text("GitHub owner / username") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = repo,
        onValueChange = { repo = it },
        label = { Text("Repository name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = token,
        onValueChange = { token = it },
        label = { Text("Fine-grained Personal Access Token") },
        singleLine = true,
        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showToken = !showToken }) {
                Icon(
                    if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Toggle token visibility"
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "PAT Scopes (single repo):\n• Issues: Read and write\n• Actions: Read (write for Cancel/Warm Cache)\n• Contents: Read & write (optional, for System Prompt sync)",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = TextSecondary,
            modifier = Modifier.padding(12.dp)
        )
    }
    if (state.connectionMessage != null) {
        Text(
            text = state.connectionMessage,
            style = MaterialTheme.typography.bodySmall,
            color = if (state.connectionOk == true) AccentEmerald else DangerRed
        )
    }
    Button(
        onClick = {
            viewModel.saveAndTestSettings(
                state.settings.copy(owner = owner, repo = repo, token = token)
            )
        },
        enabled = !state.isTestingConnection && owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
    ) {
        if (state.isTestingConnection) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TextPrimary)
        } else {
            Text("Save & Test Connection")
        }
    }
}

@Composable
private fun SecuritySettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    val context = LocalContext.current
    var encryptGitHub by remember(s.encryptGitHubChats) { mutableStateOf(s.encryptGitHubChats) }
    var keyText by remember(s.chatEncryptionKey) { mutableStateOf(s.chatEncryptionKey) }
    var showKey by remember { mutableStateOf(false) }

    val cleanKey = keyText.filterNot { it.isWhitespace() }
    val keyValid = ChatCrypto.isValidKey(cleanKey)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, if (keyValid || !encryptGitHub) AccentEmerald.copy(alpha = 0.45f) else AccentAmber.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (keyValid || !encryptGitHub) AccentEmerald else AccentAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text("Encryption Status", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "• Local device cache & PAT: Encrypted (Android Keystore AES-256-GCM)",
                style = MaterialTheme.typography.bodySmall,
                color = AccentEmerald
            )
            Text(
                text = when {
                    !encryptGitHub -> "• GitHub E2EE: Disabled (chats sent in plaintext)"
                    keyValid -> "• GitHub E2EE: Active (Issues, titles & replies encrypted)"
                    else -> "• GitHub E2EE: Key missing — set key before sending"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    !encryptGitHub -> DangerRed
                    keyValid -> AccentEmerald
                    else -> AccentAmber
                }
            )
        }
    }

    SwitchRow("Encrypt GitHub chats (E2EE)", encryptGitHub) { encryptGitHub = it }

    OutlinedTextField(
        value = keyText,
        onValueChange = { keyText = it },
        label = { Text("Chat Encryption Key (Base64, 256-bit)") },
        singleLine = true,
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
                Icon(
                    if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Toggle key visibility"
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )

    if (cleanKey.isNotEmpty()) {
        Text(
            text = if (keyValid) "Valid 256-bit AES-GCM key" else "Invalid key — expected 32-byte Base64 string (44 chars)",
            style = MaterialTheme.typography.bodySmall,
            color = if (keyValid) AccentEmerald else DangerRed
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                keyText = viewModel.generateNewEncryptionKey()
                showKey = true
                viewModel.notify("Generated new key — copy to GitHub Secret & save")
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Generate")
        }
        OutlinedButton(
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Cyber LLM Key", cleanKey)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                }
                cm.setPrimaryClip(clip)
                viewModel.notify("Encryption key copied (sensitive)")
            },
            enabled = keyValid,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Key")
        }
    }

    Button(
        onClick = {
            viewModel.updateSettings(
                s.copy(
                    encryptGitHubChats = encryptGitHub,
                    chatEncryptionKey = cleanKey
                ),
                notice = "Security settings saved"
            )
        },
        enabled = !encryptGitHub || keyValid,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
    ) {
        Text("Save Encryption Settings")
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "GitHub Secret Setup:\n" +
                "1. Repo → Settings → Secrets and variables → Actions\n" +
                "2. Set secret name: CHAT_ENCRYPTION_KEY\n" +
                "3. Paste the exact same Base64 key here and tap Save.\n" +
                "4. To rotate later, update both the secret and this field.",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = TextSecondary,
            modifier = Modifier.padding(12.dp)
        )
    }

    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
    OutlinedButton(
        onClick = { viewModel.clearLocalCache() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Clear Encrypted Local Cache")
    }
}

@Composable
private fun PromptSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    var prompt by remember(s.systemPrompt) { mutableStateOf(s.systemPrompt) }
    var useHistory by remember(s.useHistory) { mutableStateOf(s.useHistory) }
    var maxTurns by remember(s.maxHistoryTurns) { mutableFloatStateOf(s.maxHistoryTurns.toFloat()) }
    var useRag by remember(s.useRag) { mutableStateOf(s.useRag) }
    var topK by remember(s.ragTopK) { mutableFloatStateOf(s.ragTopK.toFloat()) }

    val estTokens = (prompt.length / 4.0).roundToInt()
    Text("System Prompt", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        minLines = 5,
        maxLines = 10,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${prompt.length} chars (~$estTokens tokens)",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        TextButton(onClick = { prompt = RepoSettings.DEFAULT_SYSTEM_PROMPT }) {
            Text("Reset Default", color = AccentCyan)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { viewModel.pullSystemPromptFromRepo() },
            enabled = !state.isSyncingPrompt && s.isConfigured,
            modifier = Modifier.weight(1f)
        ) { Text("Pull Repo") }
        OutlinedButton(
            onClick = { viewModel.pushSystemPromptToRepo(prompt) },
            enabled = !state.isSyncingPrompt && s.isConfigured,
            modifier = Modifier.weight(1f)
        ) { Text("Push Repo") }
    }
    if (state.promptSyncMessage != null) {
        Text(state.promptSyncMessage, style = MaterialTheme.typography.bodySmall, color = AccentCyan)
    }

    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
    Text("Conversation Context & RAG", style = MaterialTheme.typography.titleMedium)

    SwitchRow("Multi-turn conversation memory", useHistory) { useHistory = it }
    if (useHistory) {
        Text("Max prior turns sent: ${maxTurns.roundToInt()}", style = MaterialTheme.typography.bodySmall)
        Slider(value = maxTurns, onValueChange = { maxTurns = it }, valueRange = 0f..10f, steps = 9)
    }

    SwitchRow("Include local RAG knowledge snippets", useRag) { useRag = it }
    if (useRag) {
        Text("RAG snippets (top_k): ${topK.roundToInt()}", style = MaterialTheme.typography.bodySmall)
        Slider(value = topK, onValueChange = { topK = it }, valueRange = 1f..8f, steps = 6)
    }

    Button(
        onClick = {
            viewModel.updateSettings(
                s.copy(
                    systemPrompt = prompt.trim(),
                    useHistory = useHistory,
                    maxHistoryTurns = maxTurns.roundToInt(),
                    useRag = useRag,
                    ragTopK = topK.roundToInt()
                ),
                notice = "Prompt & context settings saved"
            )
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
    ) { Text("Save Prompt & Context") }
}

@Composable
private fun ModelSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    var modeId by remember(s.defaultMode) { mutableStateOf(s.defaultMode) }
    var temp by remember(s.temperature) { mutableFloatStateOf(s.temperature) }
    var numCtx by remember(s.numCtx) { mutableFloatStateOf(s.numCtx.toFloat()) }
    var pollSec by remember(s.pollIntervalSeconds) { mutableFloatStateOf(s.pollIntervalSeconds.toFloat()) }
    var timeoutMin by remember(s.waitTimeoutSeconds) { mutableFloatStateOf((s.waitTimeoutSeconds / 60f)) }

    Text("Default Chat Mode", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModelMode.entries.forEach { mode ->
            FilterChip(
                selected = modeId == mode.id,
                onClick = { modeId = mode.id },
                label = { Text("${mode.name.lowercase().replaceFirstChar { it.uppercase() }} (${mode.shortLabel})") }
            )
        }
    }
    Text(
        text = "Deep = Foundation-Sec-8B-Reasoning (strongest, ~2-5m)\nFast = qwen2.5:3b (lighter, faster replies)",
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary
    )

    Spacer(Modifier.height(4.dp))
    Text("Temperature: ${"%.2f".format(temp)}", style = MaterialTheme.typography.bodySmall)
    Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..1f)

    Text("Context window (num_ctx): ${numCtx.roundToInt()}", style = MaterialTheme.typography.bodySmall)
    Slider(value = numCtx, onValueChange = { numCtx = it }, valueRange = 1024f..8192f, steps = 6)

    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
    Text("Timer & Polling", style = MaterialTheme.typography.titleMedium)

    Text("GitHub poll interval: ${pollSec.roundToInt()}s (timer still ticks every 1s)", style = MaterialTheme.typography.bodySmall)
    Slider(value = pollSec, onValueChange = { pollSec = it }, valueRange = 6f..20f, steps = 13)

    Text("Max wait timeout: ${timeoutMin.roundToInt()} min", style = MaterialTheme.typography.bodySmall)
    Slider(value = timeoutMin, onValueChange = { timeoutMin = it }, valueRange = 2f..12f, steps = 9)

    Button(
        onClick = {
            val mode = ModelMode.fromId(modeId)
            viewModel.updateSettings(
                s.copy(
                    defaultMode = mode.id,
                    modelLabel = mode.displayName,
                    temperature = temp,
                    numCtx = (numCtx.roundToInt() / 512) * 512,
                    pollIntervalSeconds = pollSec.roundToInt(),
                    waitTimeoutSeconds = timeoutMin.roundToInt() * 60
                ),
                notice = "Model & timer settings saved"
            )
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
    ) { Text("Save Model & Timer") }

    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
    Text("Runner Actions", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                viewModel.triggerWorkflow(
                    "cache-model.yml",
                    "Cache qwen2.5:3b",
                    mapOf("model" to "qwen2.5:3b")
                )
            },
            enabled = !state.isDispatchingWorkflow && s.isConfigured,
            modifier = Modifier.weight(1f)
        ) { Text("Cache 3B") }
        OutlinedButton(
            onClick = {
                viewModel.triggerWorkflow("rag-index.yml", "RAG Index", mapOf("backend" to "tfidf"))
            },
            enabled = !state.isDispatchingWorkflow && s.isConfigured,
            modifier = Modifier.weight(1f)
        ) { Text("Rebuild RAG") }
    }
    if (state.dispatchMessage != null) {
        Text(state.dispatchMessage, style = MaterialTheme.typography.bodySmall, color = AccentCyan)
    }
}

@Composable
private fun DisplaySettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    SwitchRow("Render rich Markdown formatting", s.renderMarkdown) {
        viewModel.updateSettings(s.copy(renderMarkdown = it))
    }
    SwitchRow("Show response timer badge", s.showTimerBadge) {
        viewModel.updateSettings(s.copy(showTimerBadge = it))
    }
    SwitchRow("Auto-expand Reasoning Trace", s.autoExpandReasoning) {
        viewModel.updateSettings(s.copy(autoExpandReasoning = it))
    }
    SwitchRow("Auto-expand RAG Sources", s.autoExpandSources) {
        viewModel.updateSettings(s.copy(autoExpandSources = it))
    }
    SwitchRow("Compact message text", s.compactText) {
        viewModel.updateSettings(s.copy(compactText = it))
    }
    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
    OutlinedButton(
        onClick = { viewModel.clearLocalCache() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Clear Local Chat Cache")
    }
    Text(
        "Chats and credentials are encrypted locally with Android Keystore AES-256-GCM so threads open fast without storing plaintext on disk.",
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary
    )
}

@Composable
private fun AboutSettingsContent(state: ChatUiState) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Cyber LLM Android", style = MaterialTheme.typography.titleMedium)
            Text("Version 0.4.0 (build 4)", style = MaterialTheme.typography.labelSmall, color = AccentEmerald)
            Text(
                "Repository: ${state.settings.owner.ifBlank { "—" }}/${state.settings.repo.ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Last run phase: ${state.workflowStatus?.currentPhaseLabel ?: "No recent run"}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    if (state.settings.isConfigured) {
        OutlinedButton(
            onClick = {
                val url = "https://github.com/${state.settings.owner}/${state.settings.repo}/releases"
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open GitHub Releases") }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
