package app.yoinks.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.ui.theme.UniDownTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One tile of the hero: center and size as fractions of the collage width. */
private data class CollageTile(
    val platform: Platform,
    val cx: Float,
    val cy: Float,
    val size: Float,
    val rotation: Float,
    val z: Float,
    val alpha: Float = 1f,
)

// Composition after the UI reference: four large, overlapping, tilted tiles
// (Facebook behind, Instagram on top, YouTube in front, TikTok to the right)
// and three small, dimmer ones further back for depth.
private val TILES = listOf(
    CollageTile(Platform.TWITCH, 0.11f, 0.20f, 0.13f, -14f, 0f, alpha = 0.55f),
    CollageTile(Platform.X, 0.90f, 0.16f, 0.12f, 12f, 0f, alpha = 0.55f),
    CollageTile(Platform.SOUNDCLOUD, 0.90f, 0.86f, 0.12f, -10f, 0f, alpha = 0.5f),
    CollageTile(Platform.FACEBOOK, 0.31f, 0.30f, 0.27f, -12f, 1f),
    CollageTile(Platform.TIKTOK, 0.71f, 0.62f, 0.28f, 11f, 2f),
    CollageTile(Platform.INSTAGRAM, 0.56f, 0.32f, 0.33f, 8f, 3f),
    CollageTile(Platform.YOUTUBE, 0.36f, 0.68f, 0.30f, -9f, 4f),
)

/** Height of the collage relative to its width. */
private const val ASPECT = 0.66f

/**
 * Floating glossy platform icons that say "works with all of these" at a glance.
 * The tiles settle in with one short spring the first time the screen opens;
 * nothing animates continuously afterwards.
 */
@Composable
fun PlatformIconCollage(modifier: Modifier = Modifier, contentDescription: String? = null) {
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { TILES.map { Animatable(if (played) 1f else 0f) } }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        progress.forEachIndexed { i, anim ->
            launch {
                delay(i * 45L)
                anim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
            }
        }
        played = true
    }
    val colors = UniDownTheme.colors

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
    ) {
        val w = maxWidth
        val h = w * ASPECT
        Box(Modifier.fillMaxWidth().height(h)) {
            // Ambient light pooled behind the icons.
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                drawCircle(Brush.radialGradient(listOf(colors.glowPurple, Color.Transparent), c, size.width * 0.5f), size.width * 0.5f, c)
                drawCircle(
                    Brush.radialGradient(listOf(colors.glowOrange, Color.Transparent), Offset(size.width * 0.72f, size.height * 0.6f), size.width * 0.3f),
                    size.width * 0.3f,
                    Offset(size.width * 0.72f, size.height * 0.6f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(colors.glowBlue, Color.Transparent), Offset(size.width * 0.28f, size.height * 0.35f), size.width * 0.3f),
                    size.width * 0.3f,
                    Offset(size.width * 0.28f, size.height * 0.35f),
                )
            }
            TILES.forEachIndexed { i, tile ->
                val side = w * tile.size
                val p = progress[i]
                PlatformIcon(
                    platform = tile.platform,
                    size = side,
                    depth = tile.alpha == 1f,
                    modifier = Modifier
                        .zIndex(tile.z)
                        .offset(x = w * tile.cx - side / 2, y = h * tile.cy - side / 2)
                        .graphicsLayer {
                            val v = p.value
                            alpha = tile.alpha * v.coerceIn(0f, 1f)
                            scaleX = 0.6f + 0.4f * v
                            scaleY = 0.6f + 0.4f * v
                            translationY = (1f - v) * 24.dp.toPx()
                            rotationZ = tile.rotation * v
                        },
                )
            }
        }
    }
}
