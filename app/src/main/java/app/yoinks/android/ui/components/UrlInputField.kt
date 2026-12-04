package app.yoinks.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme

/**
 * Rounded glass link field. Leading link icon, placeholder, and a trailing
 * action that is "paste" while empty and "clear" once there is text.
 * The border lights up violet when focused and red on error.
 */
@Composable
fun UrlInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onGo: () -> Unit,
    pasteDescription: String,
    clearDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorDescription: String? = null,
) {
    val c = UniDownTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(percent = 50)
    val borderStart by animateColorAsState(
        when {
            isError -> c.danger
            focused -> BrandColors.Purple
            else -> c.rimLight
        },
        label = "border",
    )
    val borderEnd by animateColorAsState(
        when {
            isError -> c.danger
            focused -> BrandColors.Violet
            else -> c.border
        },
        label = "border",
    )
    val text = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = text,
        cursorBrush = SolidColor(BrandColors.Violet),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = modifier
            .semantics { if (isError && errorDescription != null) error(errorDescription) },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clip(shape)
                    .background(if (c.isDark) Color(0x991A1F3F) else Color.White)
                    .border(if (focused || isError) 1.5.dp else 1.dp, Brush.horizontalGradient(listOf(borderStart, borderEnd)), shape)
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Link,
                    contentDescription = null,
                    tint = if (focused) c.accent else c.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f).padding(vertical = 16.dp)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = text.copy(color = c.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
                AnimatedContent(
                    targetState = value.isEmpty(),
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.7f)) },
                    label = "trailing",
                ) { empty ->
                    if (empty) {
                        IconButton(onClick = onPaste, enabled = enabled) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = pasteDescription, tint = c.textSecondary)
                        }
                    } else {
                        IconButton(onClick = onClear, enabled = enabled) {
                            Icon(Icons.Filled.Close, contentDescription = clearDescription, tint = c.textSecondary)
                        }
                    }
                }
            }
        },
    )
}
