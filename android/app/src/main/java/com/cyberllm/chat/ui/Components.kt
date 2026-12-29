package com.cyberllm.chat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.R
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.data.WorkflowStatus
import com.cyberllm.chat.ui.theme.CyberTheme
import com.cyberllm.chat.ui.theme.JetBrainsMono
import com.cyberllm.chat.ui.theme.OutfitFont
import kotlinx.coroutines.delay

@Composable
fun BrandEmblem(
    size: Dp = 32.dp,
    cornerRadius: Dp = 10.dp,
    showBorder: Boolean = true
) {
    val p = CyberTheme.palette
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = p.bgDeep,
        border = if (showBorder) BorderStroke(1.dp, p.accent.copy(alpha = 0.28f)) else null,
        modifier = Modifier.size(size)
    ) {
        Image(
            painter = painterResource(R.drawable.cyber_llm_icon_art),
            contentDescription = "Cyber LLM",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    isActive: Boolean,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val p = CyberTheme.palette
    val dotColor = when {
        isError -> p.danger
        isActive -> p.warning
        else -> p.accent
    }
    val pulse = if (isActive) {
        val transition = rememberInfiniteTransition(label = "statusPulse")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        a
    } else 1f

    Surface(
        shape = CircleShape,
        color = when {
            isError -> p.dangerSoft
            isActive -> p.warningSoft
            else -> p.surfaceElevated
        },
        border = BorderStroke(
            1.dp,
            when {
                isError -> p.danger.copy(alpha = 0.35f)
                isActive -> p.warning.copy(alpha = 0.4f)
                else -> p.borderSubtle
            }
        ),
        modifier = if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    isError -> p.danger
                    isActive -> p.warning
                    else -> p.textSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    settings: RepoSettings,
    onDeepen: (() -> Unit)? = null
) {
    val p = CyberTheme.palette
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    var showSources by remember(settings.autoExpandSources, message.id) {
        mutableStateOf(settings.autoExpandSources)
    }
    var showReasoning by remember(settings.autoExpandReasoning, message.id) {
        mutableStateOf(settings.autoExpandReasoning)
    }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    if (message.decryptionError) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = p.dangerSoft,
            border = BorderStroke(1.dp, p.danger.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = "Decryption error",
                    tint = p.danger,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = message.text,
                    fontFamily = OutfitFont,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = p.danger,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        return
    }

    if (isUser) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 310.dp),
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 6.dp
                ),
                color = p.userBubble,
                border = BorderStroke(1.dp, p.userBubbleBorder)
            ) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                    Text(
                        text = message.text,
                        fontFamily = OutfitFont,
                        fontSize = if (settings.compactText) 13.5.sp else 15.sp,
                        lineHeight = if (settings.compactText) 19.5.sp else 22.sp,
                        color = p.textPrimary
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.isEncrypted) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "End-to-end encrypted",
                        tint = p.accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "E2EE",
                        fontFamily = JetBrainsMono,
                        fontSize = 9.5.sp,
                        color = p.accent.copy(alpha = 0.9f)
                    )
                } else if (settings.encryptGitHubChats) {
                    Text(
                        text = "unencrypted",
                        fontFamily = JetBrainsMono,
                        fontSize = 9.5.sp,
                        color = p.warning
                    )
                }
                Text(
                    text = if (copied) "copied" else "copy",
                    fontFamily = OutfitFont,
                    fontSize = 11.5.sp,
                    color = if (copied) p.accent else p.textMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            copyPlainText(context, message.text, "Message copied")
                            copied = true
                        }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        return
    }

    // Assistant reply — clean editorial open-canvas flow (no cramped outer box)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact identity row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrandEmblem(size = 24.dp, cornerRadius = 7.dp)
            Text(
                text = message.modelName ?: "cyber-llm",
                fontFamily = OutfitFont,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (message.isEncrypted && !message.decryptionError) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "End-to-end encrypted",
                    tint = p.accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp)
                )
            } else if (message.decryptionError) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = "Decryption error",
                    tint = p.danger,
                    modifier = Modifier.size(12.dp)
                )
            }
            if (settings.showTimerBadge && message.durationSeconds != null) {
                Surface(
                    shape = CircleShape,
                    color = p.surfaceElevated,
                    border = BorderStroke(1.dp, p.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = p.textMuted,
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = ReplyParser.formatDuration(message.durationSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            color = p.textSecondary
                        )
                    }
                }
            }
        }

        // Collapsible Reasoning Trace card (high contrast in both Light & Dark)
        if (!message.reasoningTrace.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = p.surface,
                border = BorderStroke(
                    1.dp,
                    if (showReasoning) p.warning.copy(alpha = 0.55f) else p.border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showReasoning = !showReasoning }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = p.warningSoft,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = p.warning,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Text(
                            text = "Reasoning trace",
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (showReasoning) "Hide" else "View",
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textSecondary
                        )
                        Icon(
                            imageVector = if (showReasoning) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = p.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(
                        visible = showReasoning,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.surfaceElevated)
                        ) {
                            HorizontalDivider(color = p.border)
                            Text(
                                text = message.reasoningTrace,
                                fontFamily = OutfitFont,
                                fontSize = 13.sp,
                                lineHeight = 19.5.sp,
                                color = p.textPrimary,
                                modifier = Modifier.padding(13.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main answer prose
        Box(modifier = Modifier.padding(start = 2.dp)) {
            if (message.decryptionError) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = p.dangerSoft,
                    border = BorderStroke(1.dp, p.danger.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message.text,
                        fontFamily = OutfitFont,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = p.danger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (settings.renderMarkdown) {
                MarkdownText(markdown = message.text, compact = settings.compactText)
            } else {
                Text(
                    text = message.text,
                    fontFamily = OutfitFont,
                    fontSize = if (settings.compactText) 13.5.sp else 15.sp,
                    lineHeight = if (settings.compactText) 20.sp else 23.sp,
                    color = p.textPrimary
                )
            }
        }

        // Collapsible RAG Sources card (high contrast in both Light & Dark)
        if (message.ragSources.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = p.surface,
                border = BorderStroke(
                    1.dp,
                    if (showSources) p.accentSecondary.copy(alpha = 0.55f) else p.border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSources = !showSources }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = p.accentSecondarySoft,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = p.accentSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = "${message.ragSources.size} RAG sources",
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (showSources) "Hide" else "View",
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textSecondary
                        )
                        Icon(
                            imageVector = if (showSources) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = p.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(
                        visible = showSources,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.surfaceElevated)
                        ) {
                            HorizontalDivider(color = p.border)
                            Column(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                message.ragSources.forEach { src ->
                                    Text(
                                        text = "• ${src.replace("`", "")}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.5.sp,
                                        color = p.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle footer action strip
        val copyTint by animateColorAsState(if (copied) p.accent else p.textMuted, label = "msgCopy")
        Row(
            modifier = Modifier.padding(top = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        copyPlainText(context, message.text, "Reply copied")
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy reply",
                    tint = copyTint,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (copied) "Copied" else "Copy",
                    fontFamily = OutfitFont,
                    fontSize = 11.5.sp,
                    color = copyTint
                )
            }
            if (onDeepen != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeepen)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Deepen answer",
                        tint = p.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Deepen",
                        fontFamily = OutfitFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.accent
                    )
                }
            }
            if (!message.isEncrypted && settings.encryptGitHubChats) {
                Text(
                    text = "legacy plaintext",
                    fontFamily = JetBrainsMono,
                    fontSize = 9.5.sp,
                    color = p.warning
                )
            }
        }
    }
}

@Composable
fun WaitingReplyBubble(
    elapsedSeconds: Int,
    pollIntervalSeconds: Int,
    workflowStatus: WorkflowStatus?,
    modelLabel: String,
    onTapPhase: () -> Unit,
    onStop: () -> Unit
) {
    val p = CyberTheme.palette
    val phase = workflowStatus?.currentPhaseLabel ?: "Waiting for runner"
    val steps = workflowStatus?.steps.orEmpty()
    val completed = steps.count { it.status == "completed" }
    val progress = if (steps.isNotEmpty()) (completed.toFloat() / steps.size.toFloat()).coerceIn(0.08f, 1f) else 0f

    val transition = rememberInfiniteTransition(label = "waitGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "waitAlpha"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTapPhase)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.2.dp,
                        color = p.accent,
                        trackColor = p.accentSoft
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = ReplyParser.formatStopwatch(elapsedSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.5.sp,
                            color = p.accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = phase,
                            fontFamily = OutfitFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textPrimary.copy(alpha = pulse.coerceAtLeast(0.75f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val runSuffix = workflowStatus?.runId?.takeIf { it > 0L }?.let { " • #$it" }.orEmpty()
                    Text(
                        text = "$modelLabel$runSuffix • tap for live phases • ${pollIntervalSeconds}s poll",
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        color = p.textMuted
                    )
                }
                IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Stop waiting",
                        tint = p.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (steps.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = p.accent,
                    trackColor = p.surfaceElevated,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = p.accent,
                    trackColor = p.surfaceElevated,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePhaseSheet(
    elapsedSeconds: Int,
    isAwaiting: Boolean,
    workflowStatus: WorkflowStatus?,
    isCancelling: Boolean,
    onCancelRun: () -> Unit,
    onOpenGitHub: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = CyberTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.surface,
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live runner phases", style = MaterialTheme.typography.titleLarge)
                    val runTag = workflowStatus?.runId?.takeIf { it > 0L }?.let { "Run #$it • " }.orEmpty()
                    Text(
                        text = if (isAwaiting) {
                            "${runTag}${ReplyParser.formatStopwatch(elapsedSeconds)} • ${workflowStatus?.currentPhaseLabel ?: "Queued"}"
                        } else {
                            "${runTag}Last run: ${workflowStatus?.currentPhaseLabel ?: "None"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAwaiting) p.warning else p.accent
                    )
                }
                if (workflowStatus?.htmlUrl?.isNotBlank() == true) {
                    IconButton(onClick = { onOpenGitHub(workflowStatus.htmlUrl) }) {
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "Open on GitHub",
                            tint = p.accentSecondary
                        )
                    }
                }
            }

            HorizontalDivider(color = p.borderSubtle)

            val steps = workflowStatus?.steps.orEmpty()
            if (steps.isEmpty()) {
                Text(
                    text = if (isAwaiting) {
                        "Runner is starting up… steps appear in a few seconds."
                    } else {
                        "No workflow steps available yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    steps.forEach { step ->
                        val active = step.status == "in_progress"
                        val ok = step.status == "completed" && step.conclusion == "success"
                        val fail = step.status == "completed" && step.conclusion == "failure"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                active -> p.warningSoft
                                fail -> p.dangerSoft
                                else -> p.surfaceElevated
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active -> p.warning.copy(alpha = 0.4f)
                                    fail -> p.danger.copy(alpha = 0.35f)
                                    else -> p.borderSubtle
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when {
                                    active -> CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = p.warning
                                    )
                                    ok -> Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = p.accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    fail -> Icon(
                                        Icons.Rounded.Error,
                                        contentDescription = null,
                                        tint = p.danger,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    else -> Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = p.textMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Text(
                                    text = step.name,
                                    fontFamily = OutfitFont,
                                    fontSize = 13.sp,
                                    color = if (active) p.warning else p.textPrimary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = when {
                                        active -> "active"
                                        step.status == "completed" -> step.conclusion ?: "done"
                                        else -> "pending"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.textMuted
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = p.textSecondary)
                }
                if (isAwaiting && (workflowStatus?.runId ?: 0L) > 0L) {
                    Button(
                        onClick = onCancelRun,
                        enabled = !isCancelling,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.danger,
                            contentColor = p.bg
                        )
                    ) {
                        Icon(
                            Icons.Rounded.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCancelling) "Cancelling…" else "Cancel run")
                    }
                }
            }
        }
    }
}
