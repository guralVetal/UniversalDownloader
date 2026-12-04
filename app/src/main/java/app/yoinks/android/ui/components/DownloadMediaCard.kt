package app.yoinks.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.R
import app.yoinks.android.core.util.Formatters
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.model.ProcessingStage
import app.yoinks.android.ui.common.errorMessageRes
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme
import coil3.compose.AsyncImage

/** Everything a download card can ask for; the screen decides what each does. */
class DownloadCardActions(
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onCancel: () -> Unit,
    val onRetry: () -> Unit,
    val onOpen: () -> Unit,
    val onShare: () -> Unit,
    val onDelete: () -> Unit,
    val onRemove: () -> Unit,
    val onLocation: () -> Unit,
)

/**
 * Grid card for one download: thumbnail with play button and duration,
 * title, honest status, and the actions that fit the current state.
 */
@Composable
fun DownloadMediaCard(
    task: DownloadTask,
    live: LiveProgress?,
    actions: DownloadCardActions,
    modifier: Modifier = Modifier,
) {
    val c = UniDownTheme.colors
    val playable = task.status == DownloadStatus.COMPLETED && !task.fileMissing
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .pressScale(interaction, 0.98f)
            .glass(shape)
            .then(
                if (playable) Modifier.clickable(interaction, ripple(), role = Role.Button, onClickLabel = stringResource(R.string.action_open), onClick = actions.onOpen)
                else Modifier,
            )
            .testTag("download_${task.id}"),
    ) {
        Thumbnail(task, live, playable)
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )
            Spacer(Modifier.height(4.dp))
            StatusText(task, live, Modifier.padding(end = 8.dp))
            ActionRow(task, actions)
        }
    }
}

@Composable
private fun Thumbnail(task: DownloadTask, live: LiveProgress?, playable: Boolean) {
    val c = UniDownTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .padding(6.dp)
            .clip(RoundedCornerShape(15.dp)),
    ) {
        // Placeholder shown until (or instead of) the thumbnail.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF2B2370), Color(0xFF1A2A6B), Color(0xFF3A1F5C)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (task.kind == MediaKind.AUDIO) Icons.Filled.MusicNote else Icons.Outlined.Movie,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(36.dp),
            )
        }
        AsyncImage(
            model = task.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Bottom scrim keeps the badges readable on bright thumbnails.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))),
        )

        PlatformIcon(
            task.source.platform,
            size = 22.dp,
            depth = false,
            contentDescription = task.source.displayName,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
        )
        StatusChip(task, live, Modifier.align(Alignment.TopStart).padding(6.dp))

        if (playable) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f))))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (task.kind == MediaKind.AUDIO) Icons.Filled.MusicNote else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Formatters.duration(task.durationSeconds).takeIf { it.isNotEmpty() }?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Progress(task, live, Modifier.align(Alignment.BottomCenter))
    }
}

/** A thin progress bar along the bottom edge of the thumbnail; animated, never invented. */
@Composable
private fun Progress(task: DownloadTask, live: LiveProgress?, modifier: Modifier) {
    val barModifier = modifier.fillMaxWidth().height(4.dp)
    val track = Color.White.copy(alpha = 0.18f)
    when (task.status) {
        DownloadStatus.RUNNING, DownloadStatus.PROCESSING -> {
            val fraction = live?.fraction
            val stage = live?.stage ?: if (task.status == DownloadStatus.PROCESSING) ProcessingStage.FIXING else null
            if (stage != null || fraction == null) {
                LinearProgressIndicator(barModifier.testTag("progress_${task.id}"), color = BrandColors.Violet, trackColor = track, strokeCap = StrokeCap.Round)
            } else {
                val animated by animateFloatAsState(fraction, label = "progress")
                LinearProgressIndicator(
                    progress = { animated },
                    modifier = barModifier.testTag("progress_${task.id}"),
                    color = BrandColors.Violet,
                    trackColor = track,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                )
            }
        }
        DownloadStatus.PAUSED -> {
            val partial = task.totalBytes?.takeIf { it > 0 }?.let { total -> task.downloadedBytes.toFloat() / total }
            if (partial != null) {
                LinearProgressIndicator(
                    progress = { partial },
                    modifier = barModifier,
                    color = UniDownTheme.colors.textSecondary,
                    trackColor = track,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {},
                )
            }
        }
        else -> Unit
    }
}

@Composable
private fun StatusChip(task: DownloadTask, live: LiveProgress?, modifier: Modifier) {
    val c = UniDownTheme.colors
    val (text, color) = when (task.status) {
        DownloadStatus.RUNNING -> (live?.fraction?.let { "${(it * 100).toInt()}%" } ?: stringResource(R.string.status_downloading)) to BrandColors.Purple
        DownloadStatus.PROCESSING -> stringResource(R.string.status_processing) to BrandColors.Purple
        DownloadStatus.QUEUED -> stringResource(R.string.status_queued) to BrandColors.Blue
        DownloadStatus.WAITING_FOR_NETWORK -> stringResource(R.string.status_waiting_network) to BrandColors.Blue
        DownloadStatus.PAUSED -> stringResource(R.string.status_paused) to Color(0xFF5B5F7A)
        DownloadStatus.FAILED -> stringResource(R.string.status_failed) to c.danger
        DownloadStatus.CANCELLED -> stringResource(R.string.status_cancelled) to Color(0xFF5B5F7A)
        DownloadStatus.COMPLETED -> if (task.fileMissing) stringResource(R.string.status_file_missing) to c.danger else return
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.88f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun StatusText(task: DownloadTask, live: LiveProgress?, modifier: Modifier = Modifier) {
    val c = UniDownTheme.colors
    val style = MaterialTheme.typography.bodySmall
    when (task.status) {
        DownloadStatus.RUNNING, DownloadStatus.PROCESSING -> {
            val stage = live?.stage ?: if (task.status == DownloadStatus.PROCESSING) ProcessingStage.FIXING else null
            val text = if (stage != null) {
                stringResource(
                    when (stage) {
                        ProcessingStage.MERGING -> R.string.status_merging
                        ProcessingStage.EXTRACTING_AUDIO -> R.string.status_extracting
                        ProcessingStage.EMBEDDING -> R.string.status_embedding
                        ProcessingStage.FIXING -> R.string.status_fixing
                        ProcessingStage.SAVING -> R.string.status_saving
                    },
                )
            } else if (live == null) {
                stringResource(R.string.status_downloading)
            } else {
                listOfNotNull(
                    progressBytes(live).ifEmpty { null },
                    Formatters.speed(live.speedBytesPerSec).ifEmpty { null },
                    Formatters.eta(live.etaSeconds).ifEmpty { null }?.let { stringResource(R.string.eta_left, it) },
                    if (live.partCount > 1 && live.totalBytes == null) stringResource(R.string.part_of, live.part, live.partCount) else null,
                ).joinToString(" · ").ifEmpty { stringResource(R.string.status_downloading) }
            }
            Text(text, style = style, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier)
        }
        DownloadStatus.PAUSED -> Text(
            stringResource(if (task.errorType == ErrorType.INTERRUPTED) R.string.status_interrupted else R.string.status_paused) +
                (Formatters.bytes(task.downloadedBytes).takeIf { task.downloadedBytes > 0 }?.let { " · $it" } ?: ""),
            style = style, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier,
        )
        DownloadStatus.COMPLETED -> Text(
            if (task.fileMissing) stringResource(R.string.status_file_missing)
            else listOfNotNull(task.optionLabel.ifBlank { null }, Formatters.bytes(task.fileSize).ifEmpty { null }).joinToString(" · "),
            style = style,
            color = if (task.fileMissing) c.danger else c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        DownloadStatus.FAILED -> {
            var showDetail by rememberSaveable(task.id) { mutableStateOf(false) }
            Column(modifier) {
                Text(stringResource(errorMessageRes(task.errorType)), style = style, color = c.danger, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val detail = task.errorDetail
                if (!detail.isNullOrBlank()) {
                    TextButton(onClick = { showDetail = true }, contentPadding = PaddingValues(0.dp)) {
                        Text(stringResource(R.string.details), style = MaterialTheme.typography.labelMedium)
                    }
                    if (showDetail) {
                        AlertDialog(
                            onDismissRequest = { showDetail = false },
                            title = { Text(stringResource(R.string.error_details_title)) },
                            text = {
                                Column {
                                    Text(stringResource(errorMessageRes(task.errorType)), style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                    SelectionContainer { Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary) }
                                }
                            },
                            confirmButton = { TextButton(onClick = { showDetail = false }) { Text(stringResource(R.string.close)) } },
                        )
                    }
                }
            }
        }
        DownloadStatus.QUEUED -> Text(stringResource(R.string.status_queued), style = style, color = c.textSecondary, modifier = modifier)
        DownloadStatus.WAITING_FOR_NETWORK -> Text(stringResource(R.string.status_waiting_network), style = style, color = c.textSecondary, modifier = modifier)
        DownloadStatus.CANCELLED -> Text(stringResource(R.string.status_cancelled), style = style, color = c.textSecondary, modifier = modifier)
    }
}

private fun progressBytes(live: LiveProgress): String {
    val done = Formatters.bytes(live.downloadedBytes)
    val total = Formatters.bytes(live.totalBytes)
    return when {
        done.isNotEmpty() && total.isNotEmpty() -> "$done / $total"
        else -> done
    }
}

@Composable
private fun ActionRow(task: DownloadTask, a: DownloadCardActions) {
    val tint = UniDownTheme.colors.textSecondary
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun Action(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, tag: String?, onClick: () -> Unit) {
            IconButton(onClick = onClick, modifier = if (tag != null) Modifier.testTag(tag) else Modifier) {
                Icon(icon, contentDescription = stringResource(label), tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        when (task.status) {
            DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.WAITING_FOR_NETWORK -> {
                Action(Icons.Filled.Pause, R.string.action_pause, "pause_${task.id}", a.onPause)
                Action(Icons.Filled.Close, R.string.action_cancel, "cancel_${task.id}", a.onCancel)
            }
            DownloadStatus.PROCESSING -> Action(Icons.Filled.Close, R.string.action_cancel, "cancel_${task.id}", a.onCancel)
            DownloadStatus.PAUSED -> {
                Action(Icons.Filled.PlayArrow, R.string.action_resume, "resume_${task.id}", a.onResume)
                Action(Icons.Filled.Close, R.string.action_cancel, "cancel_${task.id}", a.onCancel)
            }
            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                Action(Icons.Filled.Refresh, R.string.action_retry, "retry_${task.id}", a.onRetry)
                Action(Icons.Filled.Delete, R.string.action_remove_history, "remove_${task.id}", a.onRemove)
            }
            DownloadStatus.COMPLETED -> {
                if (!task.fileMissing) Action(Icons.Filled.Share, R.string.action_share, "share_${task.id}", a.onShare)
                Box {
                    Action(Icons.Filled.MoreVert, R.string.action_more, "more_${task.id}") { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (!task.fileMissing) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_location)) },
                                leadingIcon = { Icon(Icons.Filled.Folder, null) },
                                onClick = { menu = false; a.onLocation() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete)) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                onClick = { menu = false; a.onDelete() },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_remove_history)) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                onClick = { menu = false; a.onRemove() },
                            )
                        }
                    }
                }
            }
        }
    }
}
