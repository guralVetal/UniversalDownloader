package app.yoinks.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** UniDown brand palette. Accents are shared by both themes; surfaces differ. */
object BrandColors {
    val Navy950 = Color(0xFF080B1C)
    val Navy900 = Color(0xFF10142B)
    val Navy800 = Color(0xFF151A35)
    val Navy700 = Color(0xFF1D2345)
    val Border = Color(0xFF292D4C)

    val Purple = Color(0xFF7045F5)
    val Violet = Color(0xFFA855F7)
    val Blue = Color(0xFF168BFF)
    val Orange = Color(0xFFFF6548)
    val Green = Color(0xFF22C55E)
    val Red = Color(0xFFFF5470)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA5A9C2)
}

/**
 * Design tokens that Material's ColorScheme has no slot for (glass surfaces,
 * glows, gradients). Read them through [UniDownTheme.colors].
 */
@Immutable
data class UniDownColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundElevated: Color,
    val card: Color,
    /** Translucent card fill used for glass surfaces over the ambient background. */
    val glass: Color,
    val glassStrong: Color,
    val border: Color,
    /** Top edge of a glass border: a faint light catching the rim. */
    val rimLight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val success: Color,
    val danger: Color,
    val glowPurple: Color,
    val glowBlue: Color,
    val glowOrange: Color,
) {
    /** Primary action gradient (Get formats, Download, selected nav item). */
    val primaryGradient: Brush get() = Brush.linearGradient(listOf(BrandColors.Purple, BrandColors.Violet))

    /** Full brand sweep used by the logo: blue → purple → violet → orange. */
    val brandGradient: Brush
        get() = Brush.linearGradient(listOf(BrandColors.Blue, BrandColors.Purple, BrandColors.Violet, BrandColors.Orange))

    /** Wordmark text: white into lavender, like the reference logo. */
    val wordmarkGradient: Brush
        get() = if (isDark) Brush.horizontalGradient(listOf(Color.White, Color(0xFFC9B6FF), Color(0xFFB792FF)))
        else Brush.horizontalGradient(listOf(Color(0xFF3B2CB8), BrandColors.Purple, BrandColors.Violet))
}

val DarkUniDownColors = UniDownColors(
    isDark = true,
    background = BrandColors.Navy950,
    backgroundElevated = BrandColors.Navy900,
    card = BrandColors.Navy800,
    glass = Color(0xB3151A35),
    glassStrong = Color(0xF2131833),
    border = BrandColors.Border,
    rimLight = Color(0x24FFFFFF),
    textPrimary = BrandColors.TextPrimary,
    textSecondary = BrandColors.TextSecondary,
    accent = Color(0xFFB69CFF),
    success = BrandColors.Green,
    danger = Color(0xFFFF7A8A),
    glowPurple = Color(0x667045F5),
    glowBlue = Color(0x40168BFF),
    glowOrange = Color(0x33FF6548),
)

val LightUniDownColors = UniDownColors(
    isDark = false,
    background = Color(0xFFF5F5FC),
    backgroundElevated = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    glass = Color(0xCCFFFFFF),
    glassStrong = Color(0xF2FFFFFF),
    border = Color(0xFFE2E3F0),
    rimLight = Color(0x80FFFFFF),
    textPrimary = Color(0xFF0E1130),
    textSecondary = Color(0xFF5B5F7A),
    accent = Color(0xFF5B31E6),
    success = Color(0xFF15803D),
    danger = Color(0xFFD12B48),
    glowPurple = Color(0x2E7045F5),
    glowBlue = Color(0x24168BFF),
    glowOrange = Color(0x1FFF6548),
)

val LocalUniDownColors = staticCompositionLocalOf { DarkUniDownColors }
