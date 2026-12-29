package com.cyberllm.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyberllm.chat.ui.theme.CyberPalette
import com.cyberllm.chat.ui.theme.CyberTheme
import com.cyberllm.chat.ui.theme.JetBrainsMono
import com.cyberllm.chat.ui.theme.OutfitFont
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

private fun parseInlineMarkdown(text: String, p: CyberPalette): AnnotatedString = buildAnnotatedString {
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
                        fontFamily = JetBrainsMono,
                        fontSize = 12.5.sp,
                        color = p.accentSecondary,
                        background = p.accentSecondarySoft.copy(alpha = if (p.isDark) 0.75f else 0.9f)
                    )
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            (token.startsWith("**") && token.endsWith("**")) ||
                (token.startsWith("__") && token.endsWith("__")) -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = p.textPrimary)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("~~") && token.endsWith("~~") -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = p.textMuted)) {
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
    val p = CyberTheme.palette
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val bodySize = if (compact) 13.5.sp else 15.sp
    val bodyLineHeight = if (compact) 20.sp else 23.sp

    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> if (compact) 17.sp else 19.sp
                        2 -> if (compact) 15.5.sp else 17.sp
                        else -> if (compact) 14.5.sp else 15.5.sp
                    }
                    Text(
                        text = parseInlineMarkdown(block.text, p),
                        fontFamily = OutfitFont,
                        fontSize = size,
                        lineHeight = size * 1.32f,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = p.textPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is MdBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, p),
                        fontFamily = OutfitFont,
                        fontSize = bodySize,
                        lineHeight = bodyLineHeight,
                        color = p.textPrimary
                    )
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.padding(start = (block.indentLevel * 12).dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            fontFamily = if (block.marker == "•") OutfitFont else JetBrainsMono,
                            fontSize = if (block.marker == "•") bodySize else 12.5.sp,
                            lineHeight = bodyLineHeight,
                            color = p.accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(if (block.marker == "•") 15.dp else 24.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, p),
                            fontFamily = OutfitFont,
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                            .background(p.surfaceElevated.copy(alpha = if (p.isDark) 0.7f else 0.9f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(p.accent.copy(alpha = 0.75f))
                        )
                        Text(
                            text = parseInlineMarkdown(block.text, p),
                            fontFamily = OutfitFont,
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight,
                            fontStyle = FontStyle.Italic,
                            color = p.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                is MdBlock.Divider -> {
                    HorizontalDivider(
                        color = p.borderSubtle,
                        modifier = Modifier.padding(vertical = 4.dp)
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
    val p = CyberTheme.palette
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val copyColor by animateColorAsState(
        targetValue = if (copied) Color(0xFF34D399) else Color(0xFF9EB0C2),
        label = "copyColor"
    )

    // Always render code blocks in a crisp, high-contrast dark terminal surface
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = p.codeBg,
        border = BorderStroke(1.dp, if (p.isDark) p.border else Color(0xFF23303E)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.codeHeader)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF10E5A3).copy(alpha = 0.75f))
                    )
                    Text(
                        text = lang.ifBlank { "shell" }.lowercase(),
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF9EC5FE)
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            copyPlainText(context, code, "Command copied")
                            copied = true
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy command",
                        tint = copyColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        fontFamily = OutfitFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = copyColor
                    )
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Text(
                text = code.trimEnd(),
                fontFamily = JetBrainsMono,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = Color(0xFFE6EDF3),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 13.dp, vertical = 11.dp)
            )
        }
    }
}

fun copyPlainText(context: Context, text: String, toast: String = "Copied to clipboard") {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("cyber-llm", text))
    Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
}
