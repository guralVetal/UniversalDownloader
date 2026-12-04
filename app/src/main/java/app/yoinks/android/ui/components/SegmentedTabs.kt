package app.yoinks.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.ui.theme.UniDownTheme

@Immutable
data class SegmentedTab<T>(val value: T, val label: String, val icon: ImageVector, val tag: String? = null)

/** Pill tabs; the selected one fills with the violet gradient. */
@Composable
fun <T> SegmentedTabs(
    tabs: List<SegmentedTab<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { tab ->
            Segment(tab, tab.value == selected, onClick = { onSelect(tab.value) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun <T> Segment(tab: SegmentedTab<T>, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = UniDownTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val interaction = remember { MutableInteractionSource() }
    val fill by animateFloatAsState(if (selected) 1f else 0f, label = "segment")
    val content by animateColorAsState(if (selected) Color.White else c.textSecondary, label = "segmentColor")
    Box(
        modifier
            .pressScale(interaction)
            .heightIn(min = 44.dp)
            .clip(shape)
            .then(if (selected) Modifier else Modifier.glass(shape))
            .selectable(selected, interactionSource = interaction, indication = ripple(), role = Role.Tab, onClick = onClick)
            .then(if (tab.tag != null) Modifier.testTag(tab.tag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = fill }
                .background(c.primaryGradient),
        )
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(tab.icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tab.label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
