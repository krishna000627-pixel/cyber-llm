package com.cyberllm.chat.ui.settings

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.data.AppThemeId
import com.cyberllm.chat.data.ChatCrypto
import com.cyberllm.chat.data.DarkModeOption
import com.cyberllm.chat.data.ModelMode
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.ui.BrandEmblem
import com.cyberllm.chat.ui.ChatUiState
import com.cyberllm.chat.ui.ChatViewModel
import com.cyberllm.chat.ui.SettingsPage
import com.cyberllm.chat.ui.theme.CyberTheme
import com.cyberllm.chat.ui.theme.JetBrainsMono
import com.cyberllm.chat.ui.theme.OutfitFont
import com.cyberllm.chat.ui.theme.resolvePalette
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: ChatUiState,
    viewModel: ChatViewModel
) {
    val p = CyberTheme.palette
    val page = state.settingsPage
    val goBack: () -> Unit = { viewModel.popSettingsBack() }

    BackHandler(onBack = goBack)

    val title = when (page) {
        SettingsPage.HOME -> "Settings"
        SettingsPage.APPEARANCE -> "Theme Studio"
        SettingsPage.GITHUB -> "GitHub Bridge"
        SettingsPage.SECURITY -> "Security & Encryption"
        SettingsPage.PROMPTS -> "Prompt & Context"
        SettingsPage.MODEL -> "Model & Timer"
        SettingsPage.DISPLAY -> "Display & Cache"
        SettingsPage.ABOUT -> "About"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = p.bg,
        topBar = {
            Surface(color = p.surfaceGlass, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = goBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = p.textPrimary
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = p.textPrimary
                        )
                    }
                    HorizontalDivider(color = p.borderSubtle)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (page) {
                SettingsPage.HOME -> SettingsHomeContent(state, viewModel)
                SettingsPage.APPEARANCE -> AppearanceSettingsContent(state, viewModel)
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
private fun SectionLabel(text: String) {
    val p = CyberTheme.palette
    Text(
        text = text.uppercase(),
        fontFamily = OutfitFont,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = p.textMuted,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
    )
}

@Composable
private fun SettingsHomeContent(state: ChatUiState, viewModel: ChatViewModel) {
    val s = state.settings
    val p = CyberTheme.palette

    SectionLabel("Look & Feel")
    SettingsGroup {
        SettingsRow(
            icon = Icons.Rounded.Palette,
            iconTint = p.accent,
            iconBg = p.accentSoft,
            title = "Theme Studio",
            subtitle = "${s.themeEnum.label} • ${s.darkModeEnum.label}",
            onClick = { viewModel.navigateSettings(SettingsPage.APPEARANCE) }
        )
        HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(start = 58.dp))
        SettingsRow(
            icon = Icons.Rounded.Tune,
            iconTint = p.accentSecondary,
            iconBg = p.accentSecondarySoft,
            title = "Display & Cache",
            subtitle = "Markdown ${if (s.renderMarkdown) "on" else "off"} • Timer ${if (s.showTimerBadge) "on" else "off"}",
            onClick = { viewModel.navigateSettings(SettingsPage.DISPLAY) }
        )
    }

    SectionLabel("Connection & Security")
    SettingsGroup {
        SettingsRow(
            icon = Icons.Rounded.Cloud,
            iconTint = p.accentSecondary,
            iconBg = p.accentSecondarySoft,
            title = "GitHub Bridge",
            subtitle = if (s.isConfigured) {
                if (s.hasSecondaryRepo) "${s.repo} + ${s.secondaryRepo}" else "${s.owner}/${s.repo}"
            } else "Not connected — tap to set up",
            onClick = { viewModel.navigateSettings(SettingsPage.GITHUB) }
        )
        HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(start = 58.dp))
        SettingsRow(
            icon = Icons.Rounded.Lock,
            iconTint = if (s.encryptGitHubChats && !s.hasValidEncryptionKey) p.warning else p.accent,
            iconBg = if (s.encryptGitHubChats && !s.hasValidEncryptionKey) p.warningSoft else p.accentSoft,
            title = "Security & Encryption",
            subtitle = when {
                !s.encryptGitHubChats -> "Local encrypted • GitHub E2EE off"
                s.hasValidEncryptionKey -> "AES-256-GCM active (local + E2EE)"
                else -> "Action needed — set Encryption Key"
            },
            onClick = { viewModel.navigateSettings(SettingsPage.SECURITY) }
        )
    }

    SectionLabel("Intelligence")
    SettingsGroup {
        SettingsRow(
            icon = Icons.Rounded.Psychology,
            iconTint = p.warning,
            iconBg = p.warningSoft,
            title = "Prompt & Context",
            subtitle = "${if (s.useHistory) "${s.maxHistoryTurns} turns" else "No memory"} • ${if (s.useRag) "RAG top-${s.ragTopK}" else "RAG off"}",
            onClick = { viewModel.navigateSettings(SettingsPage.PROMPTS) }
        )
        HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(start = 58.dp))
        SettingsRow(
            icon = Icons.Rounded.Speed,
            iconTint = p.accent,
            iconBg = p.accentSoft,
            title = "Model & Timer",
            subtitle = "${s.modeEnum.shortLabel} default • ${s.pollIntervalSeconds}s poll • ${s.waitTimeoutSeconds / 60}m timeout",
            onClick = { viewModel.navigateSettings(SettingsPage.MODEL) }
        )
    }

    SectionLabel("App")
    SettingsGroup {
        SettingsRow(
            icon = Icons.Rounded.Info,
            iconTint = p.textSecondary,
            iconBg = p.surfaceElevated,
            title = "About",
            subtitle = "Cyber LLM v0.7.0 • Last run: ${state.workflowStatus?.currentPhaseLabel ?: "Unknown"}",
            onClick = { viewModel.navigateSettings(SettingsPage.ABOUT) }
        )
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    val p = CyberTheme.palette
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = CyberTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = iconBg,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontFamily = OutfitFont,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = p.textPrimary
            )
            Text(
                subtitle,
                fontFamily = OutfitFont,
                fontSize = 12.sp,
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AppearanceSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    val s = state.settings
    val activeTheme = s.themeEnum
    val activeMode = s.darkModeEnum

    // Live interactive mini chat preview
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = p.bg,
        border = BorderStroke(1.dp, p.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp),
                    color = p.userBubble,
                    border = BorderStroke(1.dp, p.userBubbleBorder)
                ) {
                    Text(
                        "Audit this GitHub workflow",
                        fontFamily = OutfitFont,
                        fontSize = 12.5.sp,
                        color = p.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    BrandEmblem(size = 20.dp, cornerRadius = 6.dp)
                    Text(
                        "cyber-llm",
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    Surface(shape = CircleShape, color = p.accentSoft) {
                        Text(
                            "AES-256",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = p.accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    "Found an inline secret interpolation risk. Move it to env: first.",
                    fontFamily = OutfitFont,
                    fontSize = 12.5.sp,
                    color = p.textSecondary
                )
            }
        }
    }

    SectionLabel("Appearance Mode")
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple(DarkModeOption.SYSTEM, "System", Icons.Rounded.PhoneAndroid),
                Triple(DarkModeOption.DARK, "Dark", Icons.Rounded.DarkMode),
                Triple(DarkModeOption.LIGHT, "Light", Icons.Rounded.LightMode)
            ).forEach { (opt, label, icon) ->
                val selected = activeMode == opt
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (selected) p.accentSoft else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, p.accent.copy(alpha = 0.35f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { viewModel.setDarkMode(opt) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) p.accent else p.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) p.accent else p.textSecondary
                        )
                    }
                }
            }
        }
    }

    SectionLabel("Color Palette")
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        AppThemeId.entries.forEach { theme ->
            val preview = resolvePalette(theme, isDark = p.isDark)
            val selected = activeTheme == theme
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = p.surface,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) p.accent else p.borderSubtle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { viewModel.setTheme(theme) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    // Dual-tone palette swatch
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = preview.bg,
                        border = BorderStroke(1.dp, preview.border),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(preview.accent)
                            )
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .align(Alignment.BottomStart)
                                    .clip(CircleShape)
                                    .background(preview.accentSecondary)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            theme.label,
                            fontFamily = OutfitFont,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary
                        )
                        Text(
                            theme.tagline,
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            color = p.textMuted
                        )
                    }
                    if (selected) {
                        Surface(
                            shape = CircleShape,
                            color = p.accent,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = p.onAccent,
                                    modifier = Modifier.size(15.dp)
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
private fun themedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyberTheme.palette.accent,
    unfocusedBorderColor = CyberTheme.palette.border,
    focusedLabelColor = CyberTheme.palette.accent,
    unfocusedLabelColor = CyberTheme.palette.textMuted,
    focusedTextColor = CyberTheme.palette.textPrimary,
    unfocusedTextColor = CyberTheme.palette.textPrimary,
    cursorColor = CyberTheme.palette.accent,
    focusedContainerColor = CyberTheme.palette.surface,
    unfocusedContainerColor = CyberTheme.palette.surface,
)

@Composable
private fun GitHubSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    var owner by remember(state.settings.owner) { mutableStateOf(state.settings.owner) }
    var repo by remember(state.settings.repo) { mutableStateOf(state.settings.repo) }
    var secondaryRepo by remember(state.settings.secondaryRepo) { mutableStateOf(state.settings.secondaryRepo) }
    var token by remember(state.settings.token) { mutableStateOf(state.settings.token) }
    var showToken by remember { mutableStateOf(false) }

    Text(
        "Use one fine-grained PAT with access to both repos so each model gets its own 10 GB GitHub Actions cache.",
        style = MaterialTheme.typography.bodySmall,
        color = p.textSecondary
    )
    OutlinedTextField(
        value = owner,
        onValueChange = { owner = it },
        label = { Text("GitHub owner / username") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = repo,
        onValueChange = { repo = it },
        label = { Text("Primary repo (14B Coder)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = secondaryRepo,
        onValueChange = { secondaryRepo = it },
        label = { Text("Secondary repo (8B Sec)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = token,
        onValueChange = { token = it },
        label = { Text("Fine-grained Personal Access Token") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showToken = !showToken }) {
                Icon(
                    if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Toggle token visibility",
                    tint = p.textMuted
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "PAT Scopes (single repo):\n• Issues: Read and write\n• Actions: Read (write for Cancel/Warm Cache)\n• Contents: Read & write (optional, for prompt sync)",
            fontFamily = JetBrainsMono,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            color = p.textSecondary,
            modifier = Modifier.padding(14.dp)
        )
    }
    if (state.connectionMessage != null) {
        Text(
            text = state.connectionMessage,
            style = MaterialTheme.typography.bodySmall,
            color = if (state.connectionOk == true) p.accent else p.danger
        )
    }
    Button(
        onClick = {
            viewModel.saveAndTestSettings(
                state.settings.copy(owner = owner, repo = repo, secondaryRepo = secondaryRepo, token = token)
            )
        },
        enabled = !state.isTestingConnection && owner.isNotBlank() && repo.isNotBlank() && token.isNotBlank(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
    ) {
        if (state.isTestingConnection) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.onAccent)
        } else {
            Text(
                if (secondaryRepo.isNotBlank()) "Save & Test Both Repos" else "Save & Test Connection",
                fontFamily = OutfitFont,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SecuritySettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    val s = state.settings
    val context = LocalContext.current
    var encryptGitHub by remember(s.encryptGitHubChats) { mutableStateOf(s.encryptGitHubChats) }
    var keyText by remember(s.chatEncryptionKey) { mutableStateOf(s.chatEncryptionKey) }
    var showKey by remember { mutableStateOf(false) }

    val cleanKey = keyText.filterNot { it.isWhitespace() }
    val keyValid = ChatCrypto.isValidKey(cleanKey)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        border = BorderStroke(
            1.dp,
            if (keyValid || !encryptGitHub) p.accent.copy(alpha = 0.35f) else p.warning.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (keyValid || !encryptGitHub) p.accent else p.warning,
                    modifier = Modifier.size(18.dp)
                )
                Text("Encryption Status", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "• Local device cache & PAT: Android Keystore AES-256-GCM",
                style = MaterialTheme.typography.bodySmall,
                color = p.accent
            )
            Text(
                text = when {
                    !encryptGitHub -> "• GitHub E2EE: Disabled (plaintext)"
                    keyValid -> "• GitHub E2EE: Active (Issues, titles & replies encrypted)"
                    else -> "• GitHub E2EE: Key missing — set key before sending"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    !encryptGitHub -> p.danger
                    keyValid -> p.accent
                    else -> p.warning
                }
            )
        }
    }

    SettingsGroup {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            SwitchRow("Encrypt GitHub chats (E2EE)", encryptGitHub) { encryptGitHub = it }
        }
    }

    OutlinedTextField(
        value = keyText,
        onValueChange = { keyText = it },
        label = { Text("Chat Encryption Key (Base64, 256-bit)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
                Icon(
                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Toggle key visibility",
                    tint = p.textMuted
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )

    if (cleanKey.isNotEmpty()) {
        Text(
            text = if (keyValid) "Valid 256-bit AES-GCM key" else "Expected 32-byte Base64 string (44 chars)",
            style = MaterialTheme.typography.bodySmall,
            color = if (keyValid) p.accent else p.danger
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                keyText = viewModel.generateNewEncryptionKey()
                showKey = true
                viewModel.notify("Generated new key — copy to GitHub Secret & save")
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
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
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Key")
        }
    }

    Button(
        onClick = {
            viewModel.updateSettings(
                s.copy(encryptGitHubChats = encryptGitHub, chatEncryptionKey = cleanKey),
                notice = "Security settings saved"
            )
        },
        enabled = !encryptGitHub || keyValid,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
    ) {
        Text("Save Encryption Settings", fontFamily = OutfitFont, fontWeight = FontWeight.SemiBold)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "GitHub Secret Setup:\n1. Repo → Settings → Secrets → Actions\n2. Secret name: CHAT_ENCRYPTION_KEY\n3. Paste the exact same Base64 key here and Save.",
            fontFamily = JetBrainsMono,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            color = p.textSecondary,
            modifier = Modifier.padding(14.dp)
        )
    }

    OutlinedButton(
        onClick = { viewModel.clearLocalCache() },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Clear Encrypted Local Cache")
    }
}

@Composable
private fun PromptSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    val s = state.settings
    var prompt by remember(s.systemPrompt) { mutableStateOf(s.systemPrompt) }
    var useHistory by remember(s.useHistory) { mutableStateOf(s.useHistory) }
    var maxTurns by remember(s.maxHistoryTurns) { mutableFloatStateOf(s.maxHistoryTurns.toFloat()) }
    var useRag by remember(s.useRag) { mutableStateOf(s.useRag) }
    var topK by remember(s.ragTopK) { mutableFloatStateOf(s.ragTopK.toFloat()) }

    val estTokens = (prompt.length / 4.0).roundToInt()
    SectionLabel("System Prompt")
    OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        minLines = 5,
        maxLines = 10,
        shape = RoundedCornerShape(14.dp),
        colors = themedTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${prompt.length} chars (~$estTokens tok)", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
        TextButton(onClick = { prompt = RepoSettings.DEFAULT_SYSTEM_PROMPT }) {
            Text("Reset Default", color = p.accentSecondary)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { viewModel.pullSystemPromptFromRepo() },
            enabled = !state.isSyncingPrompt && s.isConfigured,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) { Text("Pull Repo") }
        OutlinedButton(
            onClick = { viewModel.pushSystemPromptToRepo(prompt) },
            enabled = !state.isSyncingPrompt && s.isConfigured,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) { Text("Push Repo") }
    }
    if (state.promptSyncMessage != null) {
        Text(state.promptSyncMessage, style = MaterialTheme.typography.bodySmall, color = p.accentSecondary)
    }

    SectionLabel("Memory & RAG")
    SettingsGroup {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            SwitchRow("Multi-turn conversation memory", useHistory) { useHistory = it }
            if (useHistory) {
                Text("Prior turns sent: ${maxTurns.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                SleekSlider(value = maxTurns, onValueChange = { maxTurns = it }, valueRange = 0f..10f)
            }
            HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))
            SwitchRow("Include local RAG snippets", useRag) { useRag = it }
            if (useRag) {
                Text("Top-K snippets: ${topK.roundToInt()}", style = MaterialTheme.typography.bodySmall, color = p.textSecondary)
                SleekSlider(value = topK, onValueChange = { topK = it }, valueRange = 1f..8f)
            }
        }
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
                notice = "Prompt & context saved"
            )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
    ) { Text("Save Prompt & Context", fontFamily = OutfitFont, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun ModelSettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    val s = state.settings
    var modeId by remember(s.defaultMode) { mutableStateOf(s.defaultMode) }
    var temp by remember(s.temperature) { mutableFloatStateOf(s.temperature) }
    var repeatPenalty by remember(s.repeatPenalty) { mutableFloatStateOf(s.repeatPenalty) }
    var numPredict by remember(s.numPredict) { mutableFloatStateOf(s.numPredict.toFloat()) }
    var numCtx by remember(s.numCtx) { mutableFloatStateOf(s.numCtx.toFloat()) }
    var pollSec by remember(s.pollIntervalSeconds) { mutableFloatStateOf(s.pollIntervalSeconds.toFloat()) }
    var timeoutMin by remember(s.waitTimeoutSeconds) { mutableFloatStateOf((s.waitTimeoutSeconds / 60f)) }

    SectionLabel("Default Model")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ModelMode.entries.forEach { mode ->
            FilterChip(
                selected = modeId == mode.id,
                onClick = { modeId = mode.id },
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = modeId == mode.id,
                    borderColor = p.border,
                    selectedBorderColor = p.accent.copy(alpha = 0.5f)
                ),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = p.surface,
                    labelColor = p.textSecondary,
                    selectedContainerColor = p.accentSoft,
                    selectedLabelColor = p.accent
                ),
                label = {
                    Text(
                        "${mode.name.lowercase().replaceFirstChar { it.uppercase() }} (${mode.shortLabel})",
                        fontFamily = OutfitFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    }
    Text(
        text = "14B Coder = qwen2.5-coder:14b (repo 1, ~8.4 GB cached)\n8B Sec = Foundation-Sec-8B-Reasoning (repo 2, ~4.6 GB cached)",
        style = MaterialTheme.typography.bodySmall,
        color = p.textSecondary
    )

    SettingsGroup {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SliderLabel("Temperature", "%.2f".format(temp))
            SleekSlider(value = temp, onValueChange = { temp = it }, valueRange = 0f..1f)

            SliderLabel("Repeat penalty", "%.2f".format(repeatPenalty))
            SleekSlider(value = repeatPenalty, onValueChange = { repeatPenalty = it }, valueRange = 1.0f..1.4f)

            SliderLabel("Max output tokens", "${(numPredict.roundToInt() / 128) * 128}")
            SleekSlider(value = numPredict, onValueChange = { numPredict = it }, valueRange = 512f..3072f)

            SliderLabel("Context window (num_ctx)", "${(numCtx.roundToInt() / 512) * 512}")
            SleekSlider(value = numCtx, onValueChange = { numCtx = it }, valueRange = 1024f..8192f)

            HorizontalDivider(color = p.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))

            SliderLabel("GitHub poll interval", "${pollSec.roundToInt()}s")
            SleekSlider(value = pollSec, onValueChange = { pollSec = it }, valueRange = 6f..20f)

            SliderLabel("Max wait timeout", "${timeoutMin.roundToInt()} min")
            SleekSlider(value = timeoutMin, onValueChange = { timeoutMin = it }, valueRange = 6f..25f)
        }
    }

    Button(
        onClick = {
            val mode = ModelMode.fromId(modeId)
            viewModel.updateSettings(
                s.copy(
                    defaultMode = mode.id,
                    modelLabel = mode.displayName,
                    temperature = temp,
                    repeatPenalty = repeatPenalty,
                    numPredict = ((numPredict.roundToInt() / 128) * 128).coerceIn(512, 3072),
                    numCtx = (numCtx.roundToInt() / 512) * 512,
                    pollIntervalSeconds = pollSec.roundToInt(),
                    waitTimeoutSeconds = timeoutMin.roundToInt() * 60
                ),
                notice = "Model & timer settings saved"
            )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)
    ) { Text("Save Model & Timer", fontFamily = OutfitFont, fontWeight = FontWeight.SemiBold) }

    SectionLabel("Runner Actions")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                viewModel.triggerWorkflow(
                    "cache-model.yml",
                    "Cache Qwen2.5-Coder 14B",
                    mapOf("model" to "qwen2.5-coder:14b"),
                    useSecondaryRepo = false
                )
            },
            enabled = !state.isDispatchingWorkflow && s.isConfigured,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) { Text("Cache 14B") }
        OutlinedButton(
            onClick = {
                viewModel.triggerWorkflow(
                    "cache-model.yml",
                    "Cache Foundation-Sec-8B",
                    mapOf("model" to "hf.co/fdtn-ai/Foundation-Sec-8B-Reasoning-Q4_K_M-GGUF:Q4_K_M"),
                    useSecondaryRepo = true
                )
            },
            enabled = !state.isDispatchingWorkflow && s.isConfigured && s.hasSecondaryRepo,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) { Text("Cache 8B") }
    }
    if (state.dispatchMessage != null) {
        Text(state.dispatchMessage, style = MaterialTheme.typography.bodySmall, color = p.accentSecondary)
    }
}

@Composable
private fun DisplaySettingsContent(state: ChatUiState, viewModel: ChatViewModel) {
    val p = CyberTheme.palette
    val s = state.settings
    SettingsGroup {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            SwitchRow("Render rich Markdown formatting", s.renderMarkdown) {
                viewModel.updateSettings(s.copy(renderMarkdown = it))
            }
            HorizontalDivider(color = p.borderSubtle)
            SwitchRow("Show response timer badge", s.showTimerBadge) {
                viewModel.updateSettings(s.copy(showTimerBadge = it))
            }
            HorizontalDivider(color = p.borderSubtle)
            SwitchRow("Auto-expand Reasoning Trace", s.autoExpandReasoning) {
                viewModel.updateSettings(s.copy(autoExpandReasoning = it))
            }
            HorizontalDivider(color = p.borderSubtle)
            SwitchRow("Auto-expand RAG Sources", s.autoExpandSources) {
                viewModel.updateSettings(s.copy(autoExpandSources = it))
            }
            HorizontalDivider(color = p.borderSubtle)
            SwitchRow("Compact message text", s.compactText) {
                viewModel.updateSettings(s.copy(compactText = it))
            }
        }
    }
    OutlinedButton(
        onClick = { viewModel.clearLocalCache() },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Clear Local Chat Cache")
    }
    Text(
        "Chats and credentials are encrypted locally with Android Keystore AES-256-GCM.",
        style = MaterialTheme.typography.bodySmall,
        color = p.textMuted
    )
}

@Composable
private fun AboutSettingsContent(state: ChatUiState) {
    val p = CyberTheme.palette
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrandEmblem(size = 64.dp, cornerRadius = 18.dp)
            Spacer(Modifier.height(2.dp))
            Text("Cyber LLM", style = MaterialTheme.typography.titleLarge)
            Surface(shape = CircleShape, color = p.accentSoft) {
                Text(
                    "v0.7.0 • build 10",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                "Repo: ${state.settings.owner.ifBlank { "—" }}/${state.settings.repo.ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall,
                color = p.textSecondary
            )
            Text(
                "Last run: ${state.workflowStatus?.currentPhaseLabel ?: "No recent run"}",
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted
            )
        }
    }
    if (state.settings.isConfigured) {
        OutlinedButton(
            onClick = {
                val url = "https://github.com/${state.settings.owner}/${state.settings.repo}/releases"
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open GitHub Releases") }
    }
}

@Composable
private fun SliderLabel(title: String, valueText: String) {
    val p = CyberTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontFamily = OutfitFont,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = p.textPrimary
        )
        Surface(shape = RoundedCornerShape(6.dp), color = p.surfaceElevated) {
            Text(
                text = valueText,
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = p.accent,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>
) {
    val p = CyberTheme.palette
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = Modifier.fillMaxWidth(),
        thumb = {
            Surface(
                shape = CircleShape,
                color = p.accent,
                border = BorderStroke(2.5.dp, p.surface),
                shadowElevation = 2.dp,
                modifier = Modifier.size(18.dp)
            ) {}
        },
        track = { sliderState ->
            val fraction = ((sliderState.value - sliderState.valueRange.start) /
                (sliderState.valueRange.endInclusive - sliderState.valueRange.start)
                    .coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(p.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(p.accent)
                )
            }
        }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = CyberTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            fontFamily = OutfitFont,
            fontSize = 14.sp,
            color = p.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.onAccent,
                checkedTrackColor = p.accent,
                uncheckedThumbColor = p.textMuted,
                uncheckedTrackColor = p.surfaceElevated,
                uncheckedBorderColor = p.border
            )
        )
    }
}
