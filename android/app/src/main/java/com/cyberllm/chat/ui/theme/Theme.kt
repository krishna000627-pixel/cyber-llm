package com.cyberllm.chat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BgObsidian = Color(0xFF0B0F14)
val SurfaceSlate = Color(0xFF111820)
val SurfaceElevated = Color(0xFF17212C)
val SurfaceUserBubble = Color(0xFF16322D)
val BorderSubtle = Color(0xFF23303E)
val AccentEmerald = Color(0xFF00E5A3)
val AccentCyan = Color(0xFF38BDF8)
val AccentAmber = Color(0xFFF59E0B)
val DangerRed = Color(0xFFF87171)
val TextPrimary = Color(0xFFE6EDF3)
val TextSecondary = Color(0xFF8FA1B3)

private val CyberDarkColorScheme = darkColorScheme(
    primary = AccentEmerald,
    onPrimary = Color(0xFF04140F),
    secondary = AccentCyan,
    onSecondary = Color(0xFF04131D),
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceSlate,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = DangerRed,
    onError = Color(0xFF1F0606)
)

private val CyberTypography = Typography(
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondary
    )
)

@Composable
fun CyberLlmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CyberDarkColorScheme,
        typography = CyberTypography,
        content = content
    )
}
