package app.yoinks.android.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yoinks.android.domain.model.ThemeMode

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF9C7DFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A2A8F),
    onPrimaryContainer = Color(0xFFE8DFFF),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF1E1452),
    secondaryContainer = Color(0xFF2A2560),
    onSecondaryContainer = Color(0xFFE4DCFF),
    tertiary = BrandColors.Orange,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF5A2418),
    onTertiaryContainer = Color(0xFFFFDAD2),
    background = BrandColors.Navy950,
    onBackground = BrandColors.TextPrimary,
    surface = BrandColors.Navy900,
    onSurface = BrandColors.TextPrimary,
    surfaceVariant = BrandColors.Navy800,
    onSurfaceVariant = BrandColors.TextSecondary,
    surfaceContainerLowest = BrandColors.Navy950,
    surfaceContainerLow = Color(0xFF0E1226),
    surfaceContainer = BrandColors.Navy900,
    surfaceContainerHigh = BrandColors.Navy800,
    surfaceContainerHighest = BrandColors.Navy700,
    surfaceBright = Color(0xFF242A50),
    inverseSurface = Color(0xFFE9E8F5),
    inverseOnSurface = BrandColors.Navy900,
    outline = Color(0xFF3A3F66),
    outlineVariant = BrandColors.Border,
    error = Color(0xFFFF7A8A),
    onError = Color(0xFF3A0010),
    errorContainer = Color(0xFF3A1428),
    onErrorContainer = Color(0xFFFFC9D1),
    scrim = Color.Black,
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B31E6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7DEFF),
    onPrimaryContainer = Color(0xFF1C0062),
    secondary = Color(0xFF5D5A7A),
    secondaryContainer = Color(0xFFE6E0FA),
    onSecondaryContainer = Color(0xFF1B1735),
    tertiary = Color(0xFFD9452B),
    background = LightUniDownColors.background,
    onBackground = LightUniDownColors.textPrimary,
    surface = Color.White,
    onSurface = LightUniDownColors.textPrimary,
    surfaceVariant = Color(0xFFEDEDF7),
    onSurfaceVariant = LightUniDownColors.textSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFE),
    surfaceContainer = Color(0xFFF3F3FA),
    surfaceContainerHigh = Color(0xFFEDEDF7),
    surfaceContainerHighest = Color(0xFFE6E6F2),
    outline = Color(0xFFB9BCD3),
    outlineVariant = LightUniDownColors.border,
    error = Color(0xFFBA1A3A),
    errorContainer = Color(0xFFFFDADF),
    onErrorContainer = Color(0xFF40000F),
)

// Roboto (the platform font): no bundled font files, crisp at every density,
// and it follows the user's font-size setting like any system text.
private val Sans = FontFamily.Default

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontFamily = Sans, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontFamily = Sans, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        headlineSmall = t.headlineSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        titleLarge = t.titleLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
        labelMedium = t.labelMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium),
    )
}

/** The wordmark: heavy, tight and slightly italic, after the brand reference. */
val WordmarkTextStyle = TextStyle(
    fontFamily = Sans,
    fontWeight = FontWeight.Black,
    fontSize = 24.sp,
    letterSpacing = (-0.5).sp,
    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Resolves the app's theme mode against the system setting. */
@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun UniDownTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeMode.isDark()
    val base = if (dark) DarkScheme else LightScheme
    // Dynamic color only re-tints Material accents (switches, progress, selection).
    // Backgrounds, glass surfaces and brand gradients stay UniDown.
    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        val dyn = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        base.copy(
            primary = dyn.primary,
            onPrimary = dyn.onPrimary,
            primaryContainer = dyn.primaryContainer,
            onPrimaryContainer = dyn.onPrimaryContainer,
            secondary = dyn.secondary,
            secondaryContainer = dyn.secondaryContainer,
            onSecondaryContainer = dyn.onSecondaryContainer,
        )
    } else base
    CompositionLocalProvider(LocalUniDownColors provides if (dark) DarkUniDownColors else LightUniDownColors) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
            // Screens sit on transparent scaffolds over the ambient background, so
            // default content (icons, text) to the theme's on-background color.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

/** Entry point to the UniDown design tokens, next to [MaterialTheme]. */
object UniDownTheme {
    val colors: UniDownColors
        @Composable @ReadOnlyComposable get() = LocalUniDownColors.current
}
