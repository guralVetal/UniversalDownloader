package app.yoinks.android.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.ui.theme.UniDownTheme

/** Compact glass card with a platform's icon and name, for the platforms grid. */
@Composable
fun PlatformCard(
    platform: Platform,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .pressScale(interaction, 0.94f)
            .glass(shape)
            .then(
                if (onClick != null) Modifier.clickable(interaction, ripple(), onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
                else Modifier,
            )
            .heightIn(min = 76.dp)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PlatformIcon(platform, size = 32.dp, depth = false)
        Spacer(Modifier.height(6.dp))
        Text(
            platform.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            color = UniDownTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
