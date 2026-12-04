package app.yoinks.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.ui.theme.UniDownTheme

@Immutable
data class NavItem(
    val key: Any,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val badge: Int = 0,
)

/**
 * Floating, rounded glass navigation bar. The selected destination sits on a
 * violet gradient pill that fades and grows in. Pads itself for the system
 * navigation bar (edge-to-edge).
 */
@Composable
fun BottomNavigationBar(
    items: List<NavItem>,
    selectedKey: Any?,
    onSelect: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = UniDownTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .glass(shape, strong = true)
                .padding(6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            items.forEach { item ->
                NavButton(item, selected = item.key == selectedKey, onClick = { onSelect(item) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavButton(item: NavItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = UniDownTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val interaction = remember { MutableInteractionSource() }
    val selection by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 500f), label = "nav")
    val content by animateColorAsState(if (selected) Color.White else c.textSecondary, label = "navColor")
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab, interactionSource = interaction, indication = ripple())
            .pressScale(interaction),
        contentAlignment = Alignment.Center,
    ) {
        // The pill behind the selected item.
        Box(
            Modifier
                .matchParentSize()
                .padding(horizontal = 6.dp)
                .graphicsLayer {
                    alpha = selection
                    scaleX = 0.7f + 0.3f * selection
                    scaleY = 0.85f + 0.15f * selection
                }
                .clip(shape)
                .background(c.primaryGradient),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
            val icon = @Composable {
                Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            }
            if (item.badge > 0) {
                BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.tertiary) { Text(item.badge.toString()) } }) { icon() }
            } else icon()
            Spacer(Modifier.height(2.dp))
            Text(item.label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
