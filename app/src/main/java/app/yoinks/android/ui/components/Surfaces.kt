package app.yoinks.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.yoinks.android.ui.theme.UniDownColors
import app.yoinks.android.ui.theme.UniDownTheme

/**
 * The app-wide backdrop: deep navy plus three soft, static light pools
 * (violet top, blue left, orange right). Drawn once per frame with plain
 * radial gradients, no blur, so it costs next to nothing on mid-range GPUs.
 */
@Composable
fun Modifier.ambientBackground(colors: UniDownColors = UniDownTheme.colors): Modifier = this
    .background(Brush.verticalGradient(listOf(colors.background, colors.backgroundElevated, colors.background)))
    .drawBehind {
        val w = size.width
        val h = size.height
        val r = maxOf(w, h)
        drawRect(Brush.radialGradient(listOf(colors.glowPurple, Color.Transparent), Offset(w * 0.5f, h * 0.05f), r * 0.55f))
        drawRect(Brush.radialGradient(listOf(colors.glowBlue, Color.Transparent), Offset(-w * 0.1f, h * 0.55f), r * 0.5f))
        drawRect(Brush.radialGradient(listOf(colors.glowOrange, Color.Transparent), Offset(w * 1.1f, h * 0.35f), r * 0.45f))
    }

/** A translucent "glass" panel: tinted fill, hairline border that catches light at the top. */
@Composable
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(20.dp),
    strong: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier {
    val c = UniDownTheme.colors
    return this
        .clip(shape)
        .background(if (strong) c.glassStrong else c.glass, shape)
        .border(borderWidth, Brush.verticalGradient(listOf(c.rimLight, c.border, c.border)), shape)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.glass(shape, strong), content = content)
}
