package app.yoinks.android.ui.screens.formats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.yoinks.android.R
import app.yoinks.android.core.util.Formatters
import app.yoinks.android.domain.model.AudioOption
import app.yoinks.android.domain.model.VideoOption
import app.yoinks.android.ui.screens.home.HomeUiState
import app.yoinks.android.ui.screens.home.PickerTab
import app.yoinks.android.ui.components.PrimaryGradientButton
import app.yoinks.android.ui.theme.UniDownTheme
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatPickerSheet(
    state: HomeUiState,
    onDismiss: () -> Unit,
    onTab: (PickerTab) -> Unit,
    onVideo: (VideoOption) -> Unit,
    onAudio: (AudioOption) -> Unit,
    onDownload: () -> Unit,
) {
    val info = state.info ?: return
    val options = state.options ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = UniDownTheme.colors.backgroundElevated,
    ) {
        Column(Modifier.navigationBarsPadding()) {
            // Media header
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(120.dp)
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.small),
                ) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.matchParentSizeCompat()) {}
                    AsyncImage(
                        model = info.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSizeCompat(),
                    )
                    Formatters.duration(info.durationSeconds).takeIf { it.isNotEmpty() }?.let {
                        Surface(
                            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        ) {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(info.source.displayName, info.uploader).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            info.playlistCount?.let {
                Text(
                    stringResource(R.string.playlist_first_only, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))

            SecondaryTabRow(selectedTabIndex = state.tab.ordinal) {
                Tab(
                    selected = state.tab == PickerTab.VIDEO,
                    onClick = { onTab(PickerTab.VIDEO) },
                    text = { Text(stringResource(R.string.tab_video)) },
                    modifier = Modifier.testTag("tab_video"),
                )
                Tab(
                    selected = state.tab == PickerTab.AUDIO,
                    onClick = { onTab(PickerTab.AUDIO) },
                    text = { Text(stringResource(R.string.tab_audio)) },
                    modifier = Modifier.testTag("tab_audio"),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (state.tab) {
                    PickerTab.VIDEO -> {
                        if (options.video.isEmpty()) item { Note(stringResource(R.string.no_video_formats)) }
                        items(options.video, key = { "v${it.height}" }) { option ->
                            OptionRow(
                                selected = state.selectedVideo == option,
                                title = option.label,
                                badge = listOfNotNull(option.qualityBadge, if (option.isHdr) "HDR" else null).joinToString(" "),
                                subtitle = listOfNotNull(
                                    Formatters.codecName(option.videoCodec),
                                    Formatters.codecName(option.audioCodec),
                                    option.fps?.takeIf { it > 30 }?.let { "${it}fps" },
                                ).joinToString(" + ").ifEmpty { null },
                                size = option.estimatedBytes,
                                onClick = { onVideo(option) },
                                tag = "video_option_${option.resolution ?: "best"}",
                            )
                        }
                        item {
                            Note(stringResource(R.string.container_note, state.container.label))
                            if (state.selectedVideo?.needsMerge == true) Note(stringResource(R.string.merge_note))
                        }
                    }
                    PickerTab.AUDIO -> {
                        if (options.audio.isEmpty()) item { Note(stringResource(R.string.no_audio_formats)) }
                        items(options.audio, key = { "a${it.quality}" }) { option ->
                            OptionRow(
                                selected = state.selectedAudio == option,
                                title = option.quality.label,
                                badge = "MP3",
                                subtitle = null,
                                size = option.estimatedBytes,
                                onClick = { onAudio(option) },
                                tag = "audio_option_${option.quality.name}",
                            )
                        }
                        item {
                            Note(stringResource(R.string.audio_note))
                            options.sourceAudioKbps?.let { Note(stringResource(R.string.audio_source, it)) }
                        }
                    }
                }
            }

            val canDownload = when (state.tab) {
                PickerTab.VIDEO -> state.selectedVideo != null
                PickerTab.AUDIO -> state.selectedAudio != null
            }
            PrimaryGradientButton(
                onClick = onDownload,
                enabled = canDownload && !state.starting,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("download_button"),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.download))
            }
        }
    }
}

@Composable
private fun OptionRow(
    selected: Boolean,
    title: String,
    badge: String?,
    subtitle: String?,
    size: Long?,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(tag),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    if (!badge.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(badge, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                if (size != null) stringResource(R.string.approx_size, Formatters.bytes(size)) else stringResource(R.string.size_unknown),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
