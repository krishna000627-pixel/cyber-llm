package com.cyberllm.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.data.ChatMessage
import com.cyberllm.chat.data.MessageRole
import com.cyberllm.chat.data.WorkflowStatus
import com.cyberllm.chat.ui.theme.AccentAmber
import com.cyberllm.chat.ui.theme.AccentCyan
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.DangerRed
import com.cyberllm.chat.ui.theme.SurfaceElevated
import com.cyberllm.chat.ui.theme.SurfaceUserBubble
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary

@Composable
fun StatusPill(
    label: String,
    isActive: Boolean,
    isError: Boolean = false
) {
    val dotColor = when {
        isError -> DangerRed
        isActive -> AccentAmber
        else -> AccentEmerald
    }
    Surface(
        shape = CircleShape,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderSubtle)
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
                maxLines = 1
            )
        }
    }
}

private sealed class TextBlock {
    data class Prose(val text: String) : TextBlock()
    data class Code(val lang: String, val code: String) : TextBlock()
}

private fun parseCodeBlocks(raw: String): List<TextBlock> {
    val fenceRegex = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    val blocks = mutableListOf<TextBlock>()
    var cursor = 0
    for (match in fenceRegex.findAll(raw)) {
        if (match.range.first > cursor) {
            val prose = raw.substring(cursor, match.range.first).trim()
            if (prose.isNotEmpty()) blocks.add(TextBlock.Prose(prose))
        }
        blocks.add(
            TextBlock.Code(
                lang = match.groupValues[1].trim(),
                code = match.groupValues[2].trimEnd()
            )
        )
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) blocks.add(TextBlock.Prose(tail))
    }
    return if (blocks.isEmpty()) listOf(TextBlock.Prose(raw)) else blocks
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    var showSources by remember { mutableStateOf(false) }
    var showReasoning by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 330.dp),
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
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = message.modelName ?: "cyber-llm",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(
                            onClick = { copyToClipboard(context, message.text) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy response",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                parseCodeBlocks(message.text).forEachIndexed { idx, block ->
                    if (idx > 0) Spacer(Modifier.height(8.dp))
                    when (block) {
                        is TextBlock.Prose -> Text(
                            text = block.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        is TextBlock.Code -> Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BgObsidian,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (block.lang.isNotEmpty()) {
                                    Text(
                                        text = block.lang,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentCyan,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Text(
                                    text = block.code,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = TextPrimary,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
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
                    Spacer(Modifier.height(8.dp))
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
    workflowStatus: WorkflowStatus?,
    modelLabel: String,
    onStop: () -> Unit,
    onOpenRun: ((String) -> Unit)?
) {
    val label = when {
        workflowStatus?.status == "in_progress" -> "Running $modelLabel on GitHub Actions…"
        workflowStatus?.status == "queued" -> "Queued on GitHub Actions…"
        else -> "Waiting for GitHub Actions runner…"
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = AccentAmber
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${elapsedSeconds}s elapsed • polling every 6s",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                if (workflowStatus?.htmlUrl?.isNotBlank() == true && onOpenRun != null) {
                    IconButton(
                        onClick = { onOpenRun(workflowStatus.htmlUrl) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.OpenInNew,
                            contentDescription = "Open workflow run",
                            tint = AccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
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

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("cyber-llm", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}
