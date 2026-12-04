package app.yoinks.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yoinks.android.R
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme
import app.yoinks.android.ui.theme.WordmarkTextStyle

/**
 * The UniDown app mark, drawn from the same vectors as the launcher icon so
 * the two can never drift apart. Adaptive layers are 108dp with the visible
 * part in the middle 72dp, hence the 1.5× scale.
 */
@Composable
fun UniDownLogo(size: Dp, modifier: Modifier = Modifier, glow: Boolean = true) {
    val shape = RoundedCornerShape(percent = 28)
    Box(
        modifier
            .size(size)
            .then(
                if (glow) Modifier.shadow(size * 0.3f, shape, clip = false, ambientColor = BrandColors.Purple, spotColor = BrandColors.Violet)
                else Modifier,
            )
            .clip(shape),
    ) {
        val layer = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = layer)
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = layer)
    }
}

/** "UniDown" in the brand's heavy italic with a white-to-lavender fill. */
@Composable
fun UniDownWordmark(modifier: Modifier = Modifier, fontSize: TextUnit = 24.sp) {
    Text(
        "UniDown",
        style = WordmarkTextStyle.copy(fontSize = fontSize, brush = UniDownTheme.colors.wordmarkGradient),
        modifier = modifier,
        maxLines = 1,
    )
}

/**
 * Compact top bar shared by all top-level screens.
 *
 * With [title] null it shows the brand (logo + wordmark), centered, as on Home.
 * Otherwise it shows the screen title, with optional [actions] on the right.
 */
@Composable
fun UniDownTopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title == null) {
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UniDownLogo(size = 34.dp)
                Spacer(Modifier.width(10.dp))
                UniDownWordmark(Modifier.semantics { heading() })
            }
        } else {
            if (navigationIcon != null) navigationIcon() else Spacer(Modifier.width(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.merge(TextStyle(color = UniDownTheme.colors.textPrimary)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
            )
            actions()
        }
    }
}
