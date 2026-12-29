package com.cyberllm.chat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.ReplyParser
import com.cyberllm.chat.data.RepoSettings
import com.cyberllm.chat.data.WorkflowStatus
import com.cyberllm.chat.ui.theme.AccentAmber
import com.cyberllm.chat.ui.theme.AccentCyan
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.SurfaceUserBubble
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary

@Composable
fun StatusPill(
    label: String,
    isActive: Boolean,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val dotColor = when {
        isError -> DangerRed
        isActive -> AccentAmber
        else -> AccentEmerald
    }
    Surface(
        shape = CircleShape,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, if (isActive) AccentAmber.copy(alpha = 0.45f) else BorderSubtle),
        modifier = if (onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    settings: RepoSettings
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    var showSources by remember(settings.autoExpandSources, message.id) {
        mutableStateOf(settings.autoExpandSources)
    }
    var showReasoning by remember(settings.autoExpandReasoning, message.id) {
        mutableStateOf(settings.autoExpandReasoning)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 340.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) SurfaceUserBubble else SurfaceElevated,
            border = BorderStroke(
                1.dp,
                if (isUser) AccentEmerald.copy(alpha = 0.28f) else BorderSubtle
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isUser) "you" else (message.modelName ?: "cyber-llm"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) TextSecondary else AccentEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (message.isEncrypted && !message.decryptionError) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "End-to-end encrypted",
                                tint = AccentEmerald.copy(alpha = 0.75f),
                                modifier = Modifier.size(11.dp)
                            )
                        } else if (message.decryptionError) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "Decryption error",
                                tint = DangerRed,
                                modifier = Modifier.size(11.dp)
                            )
                        } else if (settings.encryptGitHubChats) {
                            Text(
                                text = "unencrypted",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentAmber,
                                fontSize = 9.sp
                            )
                        }
                        if (!isUser && settings.showTimerBadge && message.durationSeconds != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = ReplyParser.formatDuration(message.durationSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { copyPlainText(context, message.text, "Message copied") },
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy message",
                            tint = TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))

                if (message.decryptionError) {
                    Text(
                        text = message.text,
                        fontSize = if (settings.compactText) 12.5.sp else 13.5.sp,
                        lineHeight = 19.sp,
                        color = DangerRed
                    )
                } else if (!isUser && settings.renderMarkdown) {
                    MarkdownText(markdown = message.text, compact = settings.compactText)
                } else {
                    Text(
                        text = message.text,
                        fontSize = if (settings.compactText) 13.sp else 14.5.sp,
                        lineHeight = if (settings.compactText) 19.sp else 21.sp,
                        color = TextPrimary
                    )
                }

                if (!message.reasoningTrace.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showReasoning = !showReasoning }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reasoning Trace",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentAmber
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showReasoning) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    AnimatedVisibility(visible = showReasoning) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BgObsidian,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = message.reasoningTrace,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                if (message.ragSources.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showSources = !showSources }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RAG Sources (${message.ragSources.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showSources) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    AnimatedVisibility(visible = showSources) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            message.ragSources.forEach { src ->
                                Text(
                                    text = "• ${src.replace("`", "")}",
                                    style = MaterialTheme.typography.bodySmall,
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
fun WaitingReplyBubble(
    elapsedSeconds: Int,
    pollIntervalSeconds: Int,
    workflowStatus: WorkflowStatus?,
    modelLabel: String,
    onTapPhase: () -> Unit,
    onStop: () -> Unit
) {
    val phase = workflowStatus?.currentPhaseLabel ?: "Waiting for runner"

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.4f)),
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .clickable(onClick = onTapPhase)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = AccentAmber
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ReplyParser.formatStopwatch(elapsedSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = phase,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$modelLabel • tap for phases • ${pollIntervalSeconds}s poll",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
                IconButton(onClick = onStop, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Stop waiting",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceSlate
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
                Column {
                    Text("Live Runner Phases", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isAwaiting) {
                            "Elapsed ${ReplyParser.formatStopwatch(elapsedSeconds)} • ${workflowStatus?.currentPhaseLabel ?: "Queued"}"
                        } else {
                            "Last run: ${workflowStatus?.currentPhaseLabel ?: "None"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAwaiting) AccentAmber else AccentEmerald
                    )
                }
                if (workflowStatus?.htmlUrl?.isNotBlank() == true) {
                    IconButton(onClick = { onOpenGitHub(workflowStatus.htmlUrl) }) {
                        Icon(
                            Icons.Default.OpenInNew,
                            contentDescription = "Open on GitHub",
                            tint = AccentCyan
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderSubtle)

            val steps = workflowStatus?.steps.orEmpty()
            if (steps.isEmpty()) {
                Text(
                    text = if (isAwaiting) {
                        "Runner is starting up… steps appear in a few seconds."
                    } else {
                        "No workflow steps available yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.forEach { step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceElevated, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when {
                                step.status == "in_progress" -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentAmber
                                )
                                step.status == "completed" && step.conclusion == "success" -> Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                step.status == "completed" && step.conclusion == "failure" -> Icon(
                                    Icons.Default.Error,
                                    contentDescription = null,
                                    tint = DangerRed,
                                    modifier = Modifier.size(17.dp)
                                )
                                else -> Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Text(
                                text = step.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (step.status == "in_progress") AccentAmber else TextPrimary,
                                fontWeight = if (step.status == "in_progress") FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when {
                                    step.status == "in_progress" -> "active"
                                    step.status == "completed" -> step.conclusion ?: "done"
                                    else -> "pending"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = TextSecondary)
                }
                if (isAwaiting && (workflowStatus?.runId ?: 0L) > 0L) {
                    Button(
                        onClick = onCancelRun,
                        enabled = !isCancelling,
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Icon(
                            Icons.Default.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCancelling) "Cancelling…" else "Cancel Run")
                    }
                }
            }
        }
    }
}
