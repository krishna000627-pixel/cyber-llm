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
    Font(R.font.outfit_regular, FontWeight.Light),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_regular, FontWeight.Medium),
    Font(R.font.outfit_bold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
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

// 1. Obsidian Signal — refined graphite + calm emerald & crisp sky (eye-friendly contrast)
private val ObsidianDark = CyberPalette(
    id = AppThemeId.OBSIDIAN,
    isDark = true,
    bg = Color(0xFF0C1016),
    bgDeep = Color(0xFF080B10),
    surface = Color(0xFF131922),
    surfaceElevated = Color(0xFF1B2430),
    surfaceGlass = Color(0xF0111720),
    userBubble = Color(0xFF142D26),
    userBubbleBorder = Color(0xFF235244),
    codeBg = Color(0xFF0A0E14),
    codeHeader = Color(0xFF141C26),
    border = Color(0xFF2E3C4E),
    borderSubtle = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF2F6FA),
    textSecondary = Color(0xFFBCCAD8),
    textMuted = Color(0xFF8CA0B4),
    accent = Color(0xFF24C997),
    accentSoft = Color(0xFF112C24),
    onAccent = Color(0xFF041711),
    accentSecondary = Color(0xFF5EC2F5),
    accentSecondarySoft = Color(0xFF122C3C),
    warning = Color(0xFFF2B656),
    warningSoft = Color(0xFF2F2312),
    danger = Color(0xFFF88181),
    dangerSoft = Color(0xFF311618),
    glowPrimary = Color(0x1424C997),
    glowSecondary = Color(0x125EC2F5),
)

private val ObsidianLight = CyberPalette(
    id = AppThemeId.OBSIDIAN,
    isDark = false,
    bg = Color(0xFFF5F7FA),
    bgDeep = Color(0xFFEAF0F5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF3F7),
    surfaceGlass = Color(0xF5FFFFFF),
    userBubble = Color(0xFFD6F2E8),
    userBubbleBorder = Color(0xFF8FD0B9),
    codeBg = Color(0xFF10161E),
    codeHeader = Color(0xFF1B2533),
    border = Color(0xFFBCC9D6),
    borderSubtle = Color(0x1F0F172A),
    textPrimary = Color(0xFF0E1621),
    textSecondary = Color(0xFF2F3F52),
    textMuted = Color(0xFF4E6074),
    accent = Color(0xFF047857),
    accentSoft = Color(0xFFD6F2E8),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF0369A1),
    accentSecondarySoft = Color(0xFFDCF0FC),
    warning = Color(0xFF9A4D06),
    warningSoft = Color(0xFFFEF0CF),
    danger = Color(0xFFC81E1E),
    dangerSoft = Color(0xFFFDE2E2),
    glowPrimary = Color(0x0D047857),
    glowSecondary = Color(0x0A0369A1),
)

// 2. Midnight Ink — calm focus-brick / vellum-journal inspired indigo & warm gold
private val MidnightInkDark = CyberPalette(
    id = AppThemeId.MIDNIGHT_INK,
    isDark = true,
    bg = Color(0xFF0C0E16),
    bgDeep = Color(0xFF080A11),
    surface = Color(0xFF151926),
    surfaceElevated = Color(0xFF1E2436),
    surfaceGlass = Color(0xF0131722),
    userBubble = Color(0xFF1F2747),
    userBubbleBorder = Color(0xFF39487E),
    codeBg = Color(0xFF0A0D16),
    codeHeader = Color(0xFF171D2D),
    border = Color(0xFF323C58),
    borderSubtle = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF4F6FC),
    textSecondary = Color(0xFFC0C9E2),
    textMuted = Color(0xFF8E9AB9),
    accent = Color(0xFF98B0F8),
    accentSoft = Color(0xFF1F284A),
    onAccent = Color(0xFF090D1E),
    accentSecondary = Color(0xFFE9BC72),
    accentSecondarySoft = Color(0xFF2F2516),
    warning = Color(0xFFE9BC72),
    warningSoft = Color(0xFF2F2516),
    danger = Color(0xFFF59DA6),
    dangerSoft = Color(0xFF32181E),
    glowPrimary = Color(0x1A6B6BE8),
    glowSecondary = Color(0x14E8B86D),
)

private val MidnightInkLight = CyberPalette(
    id = AppThemeId.MIDNIGHT_INK,
    isDark = false,
    bg = Color(0xFFF4F6FB),
    bgDeep = Color(0xFFE6EAF5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEAEEF8),
    surfaceGlass = Color(0xF5FFFFFF),
    userBubble = Color(0xFFDDE3FA),
    userBubbleBorder = Color(0xFFA2AFE8),
    codeBg = Color(0xFF111524),
    codeHeader = Color(0xFF1D243B),
    border = Color(0xFFB8C2DF),
    borderSubtle = Color(0x1F111524),
    textPrimary = Color(0xFF111626),
    textSecondary = Color(0xFF313B5C),
    textMuted = Color(0xFF515C7F),
    accent = Color(0xFF3341B8),
    accentSoft = Color(0xFFDDE3FA),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF8C5F12),
    accentSecondarySoft = Color(0xFFF7EBD2),
    warning = Color(0xFF9A4D06),
    warningSoft = Color(0xFFFEF0CF),
    danger = Color(0xFFB52642),
    dangerSoft = Color(0xFFFCE3E8),
    glowPrimary = Color(0x0D3341B8),
    glowSecondary = Color(0x0BC69238),
)

// 3. Graphite Slate — crisp Linear / Raycast monochrome studio
private val GraphiteDark = CyberPalette(
    id = AppThemeId.GRAPHITE,
    isDark = true,
    bg = Color(0xFF0E0E11),
    bgDeep = Color(0xFF09090B),
    surface = Color(0xFF16161B),
    surfaceElevated = Color(0xFF202027),
    surfaceGlass = Color(0xF0141419),
    userBubble = Color(0xFF24262E),
    userBubbleBorder = Color(0xFF3F4350),
    codeBg = Color(0xFF0A0A0D),
    codeHeader = Color(0xFF18181E),
    border = Color(0xFF34343F),
    borderSubtle = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF6F6F8),
    textSecondary = Color(0xFFC4C4CF),
    textMuted = Color(0xFF90909E),
    accent = Color(0xFFECECF2),
    accentSoft = Color(0xFF272730),
    onAccent = Color(0xFF0E0E11),
    accentSecondary = Color(0xFF69AEFA),
    accentSecondarySoft = Color(0xFF16273B),
    warning = Color(0xFFF2B656),
    warningSoft = Color(0xFF2C2314),
    danger = Color(0xFFF88181),
    dangerSoft = Color(0xFF2E1618),
    glowPrimary = Color(0x0EFFFFFF),
    glowSecondary = Color(0x1060A5FA),
)

private val GraphiteLight = CyberPalette(
    id = AppThemeId.GRAPHITE,
    isDark = false,
    bg = Color(0xFFF8F8FA),
    bgDeep = Color(0xFFECEEF2),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEFEFF3),
    surfaceGlass = Color(0xF5FFFFFF),
    userBubble = Color(0xFFE6E8ED),
    userBubbleBorder = Color(0xFFBFC4CE),
    codeBg = Color(0xFF111216),
    codeHeader = Color(0xFF1E2028),
    border = Color(0xFFC6C8D1),
    borderSubtle = Color(0x1F111216),
    textPrimary = Color(0xFF111216),
    textSecondary = Color(0xFF363A45),
    textMuted = Color(0xFF565B69),
    accent = Color(0xFF18191E),
    accentSoft = Color(0xFFE6E7EC),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF1D4ED8),
    accentSecondarySoft = Color(0xFFDBEAFE),
    warning = Color(0xFF9A4D06),
    warningSoft = Color(0xFFFEF0CF),
    danger = Color(0xFFC81E1E),
    dangerSoft = Color(0xFFFDE2E2),
    glowPrimary = Color(0x08000000),
    glowSecondary = Color(0x0A1D4ED8),
)

// 4. Warm Vellum — editorial espresso & terracotta from Vellum Journal
private val WarmVellumDark = CyberPalette(
    id = AppThemeId.WARM_VELLUM,
    isDark = true,
    bg = Color(0xFF15120F),
    bgDeep = Color(0xFF0E0C0A),
    surface = Color(0xFF201A16),
    surfaceElevated = Color(0xFF2B231E),
    surfaceGlass = Color(0xF01C1714),
    userBubble = Color(0xFF35231B),
    userBubbleBorder = Color(0xFF633E2E),
    codeBg = Color(0xFF100D0B),
    codeHeader = Color(0xFF241D18),
    border = Color(0xFF473A30),
    borderSubtle = Color(0x22FFFFFF),
    textPrimary = Color(0xFFFCF6EE),
    textSecondary = Color(0xFFDECFC0),
    textMuted = Color(0xFFAC9A88),
    accent = Color(0xFFEB987B),
    accentSoft = Color(0xFF3D251C),
    onAccent = Color(0xFF1C110C),
    accentSecondary = Color(0xFFECCB8B),
    accentSecondarySoft = Color(0xFF332917),
    warning = Color(0xFFECCB8B),
    warningSoft = Color(0xFF332917),
    danger = Color(0xFFF29191),
    dangerSoft = Color(0xFF351A1A),
    glowPrimary = Color(0x16C87050),
    glowSecondary = Color(0x12C49B55),
)

private val WarmVellumLight = CyberPalette(
    id = AppThemeId.WARM_VELLUM,
    isDark = false,
    bg = Color(0xFFFAF6EE),
    bgDeep = Color(0xFFEEE5D6),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF2EADF),
    surfaceGlass = Color(0xF5FFFFFF),
    userBubble = Color(0xFFF3D8CD),
    userBubbleBorder = Color(0xFFD2A391),
    codeBg = Color(0xFF1C1713),
    codeHeader = Color(0xFF2C241E),
    border = Color(0xFFCBBBA5),
    borderSubtle = Color(0x1F141210),
    textPrimary = Color(0xFF161310),
    textSecondary = Color(0xFF3B332C),
    textMuted = Color(0xFF5D5247),
    accent = Color(0xFF933D26),
    accentSoft = Color(0xFFF3D8CD),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF7E581A),
    accentSecondarySoft = Color(0xFFF4E6C6),
    warning = Color(0xFF8C4F0F),
    warningSoft = Color(0xFFFCEBC9),
    danger = Color(0xFF9E2B2B),
    dangerSoft = Color(0xFFFCE0E0),
    glowPrimary = Color(0x0CC46E4E),
    glowSecondary = Color(0x0AB58E48),
)

// 5. Nordic Teal — calm fjord slate + seafoam & glacier
private val NordicTealDark = CyberPalette(
    id = AppThemeId.NORDIC_TEAL,
    isDark = true,
    bg = Color(0xFF0B1316),
    bgDeep = Color(0xFF070D10),
    surface = Color(0xFF121E24),
    surfaceElevated = Color(0xFF1A2B32),
    surfaceGlass = Color(0xF0101B20),
    userBubble = Color(0xFF143034),
    userBubbleBorder = Color(0xFF265960),
    codeBg = Color(0xFF080F12),
    codeHeader = Color(0xFF132229),
    border = Color(0xFF2B434C),
    borderSubtle = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF1F9F9),
    textSecondary = Color(0xFFB8D1D5),
    textMuted = Color(0xFF84A1A6),
    accent = Color(0xFF5CE1CE),
    accentSoft = Color(0xFF123232),
    onAccent = Color(0xFF041916),
    accentSecondary = Color(0xFF7CD3FC),
    accentSecondarySoft = Color(0xFF112C3C),
    warning = Color(0xFFFAD15A),
    warningSoft = Color(0xFF2F2811),
    danger = Color(0xFFFCA8A8),
    dangerSoft = Color(0xFF311819),
    glowPrimary = Color(0x165EEAD4),
    glowSecondary = Color(0x127DD3FC),
)

private val NordicTealLight = CyberPalette(
    id = AppThemeId.NORDIC_TEAL,
    isDark = false,
    bg = Color(0xFFF2F7F7),
    bgDeep = Color(0xFFE3EDED),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE7F1F1),
    surfaceGlass = Color(0xF5FFFFFF),
    userBubble = Color(0xFFD0ECEA),
    userBubbleBorder = Color(0xFF8BCBC7),
    codeBg = Color(0xFF0C181C),
    codeHeader = Color(0xFF172B32),
    border = Color(0xFFB2CBCB),
    borderSubtle = Color(0x1F0D1F22),
    textPrimary = Color(0xFF0C1E21),
    textSecondary = Color(0xFF2B464A),
    textMuted = Color(0xFF4B686C),
    accent = Color(0xFF0D6B63),
    accentSoft = Color(0xFFD0ECEA),
    onAccent = Color(0xFFFFFFFF),
    accentSecondary = Color(0xFF0369A1),
    accentSecondarySoft = Color(0xFFDCF0FC),
    warning = Color(0xFF9A4D06),
    warningSoft = Color(0xFFFEF0CF),
    danger = Color(0xFFC81E1E),
    dangerSoft = Color(0xFFFDE2E2),
    glowPrimary = Color(0x0C0D6B63),
    glowSecondary = Color(0x0A0369A1),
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
