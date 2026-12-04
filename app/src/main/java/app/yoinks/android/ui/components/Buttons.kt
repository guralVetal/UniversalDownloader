package app.yoinks.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme

/** Shrinks slightly while pressed: tactile feedback without layout changes. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

private val PillShape = RoundedCornerShape(percent = 50)

/** The main call to action: violet gradient pill with a soft colored glow. */
@Composable
fun PrimaryGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, label = "enabled")
    Row(
        modifier
            .pressScale(interaction)
            .graphicsLayer { this.alpha = alpha }
            .heightIn(min = 56.dp)
            .shadow(if (enabled) 14.dp else 0.dp, PillShape, clip = false, ambientColor = BrandColors.Purple, spotColor = BrandColors.Purple)
            .clip(PillShape)
            .background(UniDownTheme.colors.primaryGradient)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent)))
            .clickable(interaction, ripple(color = Color.White), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonContent(Color.White, content)
    }
}

/** Secondary action: translucent glass pill. */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val c = UniDownTheme.colors
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, label = "enabled")
    Row(
        modifier
            .pressScale(interaction)
            .graphicsLayer { this.alpha = alpha }
            .heightIn(min = 56.dp)
            .clip(PillShape)
            .background(
                Brush.verticalGradient(
                    if (c.isDark) listOf(Color(0x33FFFFFF), Color(0x14FFFFFF))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFF0EEFB)),
                ),
            )
            .border(1.dp, Brush.verticalGradient(listOf(c.rimLight, c.border)), PillShape)
            .clickable(interaction, ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonContent(c.textPrimary, content)
    }
}

@Composable
private fun RowScope.ButtonContent(color: Color, content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides color,
        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelLarge.merge(TextStyle(color = color, fontSize = 16.sp)),
    ) { content() }
}
