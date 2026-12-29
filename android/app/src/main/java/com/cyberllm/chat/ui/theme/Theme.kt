package com.cyberllm.chat.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cyberllm.chat.R
import com.cyberllm.chat.data.AppThemeId
import com.cyberllm.chat.data.DarkModeOption

val OutfitFont = FontFamily(
    Font(R.font.outfit_variable, FontWeight.Light),
    Font(R.font.outfit_variable, FontWeight.Normal),
    Font(R.font.outfit_variable, FontWeight.Medium),
    Font(R.font.outfit_variable, FontWeight.SemiBold),
    Font(R.font.outfit_variable, FontWeight.Bold),
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrainsmono_regular, FontWeight.Normal),
    Font(R.font.jetbrainsmono_regular, FontWeight.Medium),
    Font(R.font.jetbrainsmono_bold, FontWeight.SemiBold),
    Font(R.font.jetbrainsmono_bold, FontWeight.Bold),
)

@Immutable
data class CyberPalette(
    val id: AppThemeId,
    val isDark: Boolean,
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceGlass: Color,
    val userBubble: Color,
    val userBubbleBorder: Color,
    val codeBg: Color,
    val codeHeader: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val accentSecondary: Color,
    val accentSecondarySoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
)

// 1. Obsidian Signal — refined graphite + crisp emerald mint & cool sky
private val ObsidianDark = CyberPalette(
    id = AppThemeId.OBSIDIAN,
    isDark = true,
    bg = Color(0xFF0A0D12),
    bgDeep = Color(0xFF07090D),
    surface = Color(0xFF10151C),
    surfaceElevated = Color(0xFF151C25),
    surfaceGlass = Color(0xE810151C),
    userBubble = Color(0xFF122923),
    userBubbleBorder = Color(0xFF1E4A3E),
    codeBg = Color(0xFF0B0F14),
    codeHeader = Color(0xFF141B23),
    border = Color(0xFF232F3D),
    borderSubtle = Color(0x14FFFFFF),
    textPrimary = Color(0xFFECF2F7),
    textSecondary = Color(0xFF9EB0C2),
    textMuted = Color(0xFF6B7D90),
    accent = Color(0xFF10E5A3),
    accentSoft = Color(0xFF0F2C24),
    onAccent = Color(0xFF041711),
    accentSecondary = Color(0xFF4CC3F7),
    accentSecondarySoft = Color(0xFF112937),
    warning = Color(0xFFF5B14C),
    warningSoft = Color(0xFF2E2211),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0xFF2E1416),
    glowPrimary = Color(0x2210E5A3),
    glowSecondary = Color(0x1A4CC3F7),
)

private val ObsidianLight = CyberPalette(
    id = AppThemeId.OBSIDIAN,
    isDark = false,
    bg = Color(0xFFF6F8FA),
    bgDeep = Color(0xFFEDF1F5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F5F9),
    surfaceGlass = Color(0xF0FFFFFF),
    userBubble = Color(0xFFDDF5EC),
    userBubbleBorder = Color(0xFFA7DFCA),
    codeBg = Color(0xFF10161E),
    codeHeader = Color(0xFF1A2330),
    border = Color(0xFFD5DEE8),
    borderSubtle = Color(0x120F172A),
    textPrimary = Color(0xFF0F1720),
    textSecondary = Color(0xFF435366),
    textMuted = Color(0xFF6B7B8E),
    accent = Color(0xFF05875F),
    accentSoft = Color(0xFFDDF5EC),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF0277BD),
    accentSecondarySoft = Color(0xFFE0F2FE),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3C7),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEE2E2),
    glowPrimary = Color(0x14059669),
    glowSecondary = Color(0x100284C7),
)

// 2. Midnight Ink — calm focus-brick / vellum-journal inspired indigo & warm gold
private val MidnightInkDark = CyberPalette(
    id = AppThemeId.MIDNIGHT_INK,
    isDark = true,
    bg = Color(0xFF0B0D14),
    bgDeep = Color(0xFF070910),
    surface = Color(0xFF131722),
    surfaceElevated = Color(0xFF1B2030),
    surfaceGlass = Color(0xEA131722),
    userBubble = Color(0xFF1D2442),
    userBubbleBorder = Color(0xFF344173),
    codeBg = Color(0xFF0A0D16),
    codeHeader = Color(0xFF161C2B),
    border = Color(0xFF283048),
    borderSubtle = Color(0x15FFFFFF),
    textPrimary = Color(0xFFF3F4FA),
    textSecondary = Color(0xFFA7B0C9),
    textMuted = Color(0xFF6D7694),
    accent = Color(0xFF9DB4F5),
    accentSoft = Color(0xFF1D2545),
    onAccent = Color(0xFF090D1C),
    accentSecondary = Color(0xFFE8B86D),
    accentSecondarySoft = Color(0xFF2E2416),
    warning = Color(0xFFE8B86D),
    warningSoft = Color(0xFF2E2416),
    danger = Color(0xFFF497A0),
    dangerSoft = Color(0xFF31171D),
    glowPrimary = Color(0x266B6BE8),
    glowSecondary = Color(0x1CE8B86D),
)

private val MidnightInkLight = CyberPalette(
    id = AppThemeId.MIDNIGHT_INK,
    isDark = false,
    bg = Color(0xFFF4F6FB),
    bgDeep = Color(0xFFE9EDF7),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFECEFF8),
    surfaceGlass = Color(0xF0FFFFFF),
    userBubble = Color(0xFFE1E6FB),
    userBubbleBorder = Color(0xFFB8C2F0),
    codeBg = Color(0xFF111524),
    codeHeader = Color(0xFF1B2238),
    border = Color(0xFFCED5EA),
    borderSubtle = Color(0x12111524),
    textPrimary = Color(0xFF111524),
    textSecondary = Color(0xFF424B6B),
    textMuted = Color(0xFF6B7494),
    accent = Color(0xFF3A48C2),
    accentSoft = Color(0xFFE1E6FB),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF9A6B16),
    accentSecondarySoft = Color(0xFFF9EED8),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3C7),
    danger = Color(0xFFBE2D48),
    dangerSoft = Color(0xFFFCE7EB),
    glowPrimary = Color(0x143A48C2),
    glowSecondary = Color(0x12C69238),
)

// 3. Graphite Slate — crisp Linear / Raycast monochrome studio
private val GraphiteDark = CyberPalette(
    id = AppThemeId.GRAPHITE,
    isDark = true,
    bg = Color(0xFF0C0C0E),
    bgDeep = Color(0xFF08080A),
    surface = Color(0xFF141417),
    surfaceElevated = Color(0xFF1D1D22),
    surfaceGlass = Color(0xEC141417),
    userBubble = Color(0xFF23252C),
    userBubbleBorder = Color(0xFF3B3F4A),
    codeBg = Color(0xFF0A0A0C),
    codeHeader = Color(0xFF17171B),
    border = Color(0xFF2A2A32),
    borderSubtle = Color(0x14FFFFFF),
    textPrimary = Color(0xFFF4F4F6),
    textSecondary = Color(0xFFA6A6B2),
    textMuted = Color(0xFF70707C),
    accent = Color(0xFFE4E4EC),
    accentSoft = Color(0xFF26262E),
    onAccent = Color(0xFF0D0D10),
    accentSecondary = Color(0xFF60A5FA),
    accentSecondarySoft = Color(0xFF162436),
    warning = Color(0xFFF5B14C),
    warningSoft = Color(0xFF2B2214),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0xFF2C1517),
    glowPrimary = Color(0x18FFFFFF),
    glowSecondary = Color(0x1660A5FA),
)

private val GraphiteLight = CyberPalette(
    id = AppThemeId.GRAPHITE,
    isDark = false,
    bg = Color(0xFFFAFAFB),
    bgDeep = Color(0xFFF0F1F4),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2F3F6),
    surfaceGlass = Color(0xF2FFFFFF),
    userBubble = Color(0xFFEBECEF),
    userBubbleBorder = Color(0xFFD2D5DC),
    codeBg = Color(0xFF111216),
    codeHeader = Color(0xFF1D1F26),
    border = Color(0xFFDCDDE3),
    borderSubtle = Color(0x12111216),
    textPrimary = Color(0xFF111216),
    textSecondary = Color(0xFF4F535E),
    textMuted = Color(0xFF787D8A),
    accent = Color(0xFF18191E),
    accentSoft = Color(0xFFECECEE),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF2563EB),
    accentSecondarySoft = Color(0xFFDBEAFE),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3C7),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEE2E2),
    glowPrimary = Color(0x0D000000),
    glowSecondary = Color(0x102563EB),
)

// 4. Warm Vellum — editorial espresso & terracotta from Vellum Journal
private val WarmVellumDark = CyberPalette(
    id = AppThemeId.WARM_VELLUM,
    isDark = true,
    bg = Color(0xFF14110E),
    bgDeep = Color(0xFF0E0C0A),
    surface = Color(0xFF1E1915),
    surfaceElevated = Color(0xFF28211C),
    surfaceGlass = Color(0xEC1E1915),
    userBubble = Color(0xFF33221A),
    userBubbleBorder = Color(0xFF5A392B),
    codeBg = Color(0xFF100D0B),
    codeHeader = Color(0xFF221C17),
    border = Color(0xFF3D322A),
    borderSubtle = Color(0x16FFFFFF),
    textPrimary = Color(0xFFFAF4EC),
    textSecondary = Color(0xFFCBBBA9),
    textMuted = Color(0xFF918070),
    accent = Color(0xFFE89274),
    accentSoft = Color(0xFF3B241C),
    onAccent = Color(0xFF1B100C),
    accentSecondary = Color(0xFFE8C98A),
    accentSecondarySoft = Color(0xFF312817),
    warning = Color(0xFFE8C98A),
    warningSoft = Color(0xFF312817),
    danger = Color(0xFFEE8787),
    dangerSoft = Color(0xFF331919),
    glowPrimary = Color(0x22C87050),
    glowSecondary = Color(0x18C49B55),
)

private val WarmVellumLight = CyberPalette(
    id = AppThemeId.WARM_VELLUM,
    isDark = false,
    bg = Color(0xFFFBF7F0),
    bgDeep = Color(0xFFF1E9DC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF4ECE0),
    surfaceGlass = Color(0xF2FFFFFF),
    userBubble = Color(0xFFF5DDD3),
    userBubbleBorder = Color(0xFFDFB8A8),
    codeBg = Color(0xFF1C1713),
    codeHeader = Color(0xFF2B231D),
    border = Color(0xFFD9CCBA),
    borderSubtle = Color(0x14141210),
    textPrimary = Color(0xFF181411),
    textSecondary = Color(0xFF534940),
    textMuted = Color(0xFF7A6E62),
    accent = Color(0xFF9C432B),
    accentSoft = Color(0xFFF5DDD3),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF8C6420),
    accentSecondarySoft = Color(0xFFF6E9CD),
    warning = Color(0xFF9A5A12),
    warningSoft = Color(0xFFFEF0D4),
    danger = Color(0xFFA83333),
    dangerSoft = Color(0xFFFCE4E4),
    glowPrimary = Color(0x12C46E4E),
    glowSecondary = Color(0x10B58E48),
)

// 5. Nordic Teal — calm fjord slate + seafoam & glacier
private val NordicTealDark = CyberPalette(
    id = AppThemeId.NORDIC_TEAL,
    isDark = true,
    bg = Color(0xFF0A1114),
    bgDeep = Color(0xFF070C0F),
    surface = Color(0xFF101B20),
    surfaceElevated = Color(0xFF16252B),
    surfaceGlass = Color(0xEC101B20),
    userBubble = Color(0xFF122C2F),
    userBubbleBorder = Color(0xFF225056),
    codeBg = Color(0xFF080F12),
    codeHeader = Color(0xFF122026),
    border = Color(0xFF233840),
    borderSubtle = Color(0x14FFFFFF),
    textPrimary = Color(0xFFEEF7F7),
    textSecondary = Color(0xFF9CB8BC),
    textMuted = Color(0xFF668388),
    accent = Color(0xFF5EEAD4),
    accentSoft = Color(0xFF123030),
    onAccent = Color(0xFF041916),
    accentSecondary = Color(0xFF7DD3FC),
    accentSecondarySoft = Color(0xFF112937),
    warning = Color(0xFFFCD34D),
    warningSoft = Color(0xFF2E2710),
    danger = Color(0xFFFCA5A5),
    dangerSoft = Color(0xFF2F1718),
    glowPrimary = Color(0x205EEAD4),
    glowSecondary = Color(0x187DD3FC),
)

private val NordicTealLight = CyberPalette(
    id = AppThemeId.NORDIC_TEAL,
    isDark = false,
    bg = Color(0xFFF3F8F8),
    bgDeep = Color(0xFFE6EFEF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEBF3F3),
    surfaceGlass = Color(0xF2FFFFFF),
    userBubble = Color(0xFFD6F0EE),
    userBubbleBorder = Color(0xFFA1DBD7),
    codeBg = Color(0xFF0C181C),
    codeHeader = Color(0xFF16282E),
    border = Color(0xFFC8DCDC),
    borderSubtle = Color(0x120D1F22),
    textPrimary = Color(0xFF0E2023),
    textSecondary = Color(0xFF3E5A5E),
    textMuted = Color(0xFF678387),
    accent = Color(0xFF0F766E),
    accentSoft = Color(0xFFD6F0EE),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF0369A1),
    accentSecondarySoft = Color(0xFFE0F2FE),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3C7),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEE2E2),
    glowPrimary = Color(0x120F766E),
    glowSecondary = Color(0x100369A1),
)

fun resolvePalette(themeId: AppThemeId, isDark: Boolean): CyberPalette = when (themeId) {
    AppThemeId.OBSIDIAN -> if (isDark) ObsidianDark else ObsidianLight
    AppThemeId.MIDNIGHT_INK -> if (isDark) MidnightInkDark else MidnightInkLight
    AppThemeId.GRAPHITE -> if (isDark) GraphiteDark else GraphiteLight
    AppThemeId.WARM_VELLUM -> if (isDark) WarmVellumDark else WarmVellumLight
    AppThemeId.NORDIC_TEAL -> if (isDark) NordicTealDark else NordicTealLight
}

val LocalCyberPalette = staticCompositionLocalOf { ObsidianDark }

object CyberTheme {
    val palette: CyberPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCyberPalette.current
}

private fun buildTypography(p: CyberPalette): Typography = Typography(
    headlineSmall = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        color = p.textPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
        color = p.textPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
        color = p.textPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
        color = p.textPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.5.sp,
        color = p.textPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.5.sp,
        color = p.textSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
        color = p.textPrimary,
    ),
    labelMedium = TextStyle(
        fontFamily = OutfitFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
        color = p.textSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
        color = p.textSecondary,
    ),
)

@Composable
fun CyberLlmTheme(
    themeId: AppThemeId = AppThemeId.OBSIDIAN,
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkModeOption) {
        DarkModeOption.SYSTEM -> systemDark
        DarkModeOption.DARK -> true
        DarkModeOption.LIGHT -> false
    }
    val palette = resolvePalette(themeId, useDark)
    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.accent,
            secondary = palette.accentSecondary,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.accentSecondarySoft,
            onSecondaryContainer = palette.accentSecondary,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = Color(0xFF1F0606),
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.accent,
            secondary = palette.accentSecondary,
            onSecondary = Color.White,
            secondaryContainer = palette.accentSecondarySoft,
            onSecondaryContainer = palette.accentSecondary,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = Color.White,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !useDark
            insets.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalCyberPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(palette),
            content = content,
        )
    }
}
