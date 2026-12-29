package com.cyberllm.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.ui.theme.AccentCyan
import com.cyberllm.chat.ui.theme.AccentEmerald
import com.cyberllm.chat.ui.theme.BgObsidian
import com.cyberllm.chat.ui.theme.BorderSubtle
import com.cyberllm.chat.ui.theme.SurfaceSlate
import com.cyberllm.chat.ui.theme.TextPrimary
import com.cyberllm.chat.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private sealed class MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
    data class BulletItem(val marker: String, val text: String, val indentLevel: Int) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class CodeBlock(val lang: String, val code: String) : MdBlock()
    data object Divider : MdBlock()
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    val paraBuf = mutableListOf<String>()

    fun flushPara() {
        if (paraBuf.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paraBuf.joinToString("\n").trim()))
            paraBuf.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            flushPara()
            val lang = trimmed.removePrefix("```").trim()
            val codeBuf = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeBuf.add(lines[i])
                i++
            }
            blocks.add(MdBlock.CodeBlock(lang, codeBuf.joinToString("\n")))
            i++
            continue
        }

        if (trimmed.isEmpty()) {
            flushPara()
            i++
            continue
        }

        if (trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            flushPara()
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        val headingMatch = Regex("^(#{1,4})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            flushPara()
            blocks.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }

        if (trimmed.startsWith(">")) {
            flushPara()
            blocks.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            i++
            continue
        }

        val bulletMatch = Regex("^(\\s*)([-*•])\\s+(.*)$").find(line)
        if (bulletMatch != null) {
            flushPara()
            val indent = (bulletMatch.groupValues[1].length / 2).coerceIn(0, 3)
            blocks.add(MdBlock.BulletItem("•", bulletMatch.groupValues[3], indent))
            i++
            continue
        }

        val numMatch = Regex("^(\\s*)(\\d+\\.)\\s+(.*)$").find(line)
        if (numMatch != null) {
            flushPara()
            val indent = (numMatch.groupValues[1].length / 2).coerceIn(0, 3)
            blocks.add(MdBlock.BulletItem(numMatch.groupValues[2], numMatch.groupValues[3], indent))
            i++
            continue
        }

        paraBuf.add(line)
        i++
    }
    flushPara()
    return blocks
}

private val inlineTokenRegex = Regex(
    "(`[^`]+`|\\*\\*[^*]+\\*\\*|__[^_]+__|~~[^~]+~~|\\*[^*\\n]+\\*)"
)

private fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in inlineTokenRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = AccentCyan,
                        background = BgObsidian
                    )
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            (token.startsWith("**") && token.endsWith("**")) ||
                (token.startsWith("__") && token.endsWith("__")) -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("~~") && token.endsWith("~~") -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = TextSecondary)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("*") && token.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

@Composable
fun MarkdownText(
    markdown: String,
    compact: Boolean = false
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val bodySize = if (compact) 13.sp else 14.5.sp
    val bodyLineHeight = if (compact) 19.sp else 21.sp

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> if (compact) 16.sp else 18.sp
                        2 -> if (compact) 15.sp else 16.5.sp
                        else -> if (compact) 14.sp else 15.sp
                    }
                    Text(
                        text = parseInlineMarkdown(block.text),
                        fontSize = size,
                        fontWeight = FontWeight.Bold,
                        color = AccentEmerald,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }

                is MdBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text),
                        fontSize = bodySize,
                        lineHeight = bodyLineHeight,
                        color = TextPrimary
                    )
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.padding(start = (block.indentLevel * 12).dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = AccentCyan,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(if (block.marker == "•") 14.dp else 22.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgObsidian.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = parseInlineMarkdown(block.text),
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            fontStyle = FontStyle.Italic,
                            color = TextSecondary
                        )
                    }
                }

                is MdBlock.Divider -> {
                    HorizontalDivider(
                        color = BorderSubtle,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }

                is MdBlock.CodeBlock -> {
                    CopyableCodeCard(lang = block.lang, code = block.code)
                }
            }
        }
    }
}

@Composable
fun CopyableCodeCard(lang: String, code: String) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BgObsidian,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceSlate)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lang.ifBlank { "command" },
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentCyan
                )
                Row(
                    modifier = Modifier
                        .clickable {
                            copyPlainText(context, code, "Command copied")
                            copied = true
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy command",
                        tint = if (copied) AccentEmerald else TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (copied) AccentEmerald else TextSecondary
                    )
                }
            }
            HorizontalDivider(color = BorderSubtle)
            Text(
                text = code.trimEnd(),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            )
        }
    }
}

fun copyPlainText(context: Context, text: String, toast: String = "Copied to clipboard") {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("cyber-llm", text))
    Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
}
