package app.yoinks.android.ui.screens.settings

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yoinks.android.R
import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadBehavior
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.ThemeMode
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoQuality
import app.yoinks.android.ui.common.errorMessageRes
import app.yoinks.android.ui.components.UniDownLogo
import app.yoinks.android.ui.components.UniDownTopBar
import app.yoinks.android.ui.components.UniDownWordmark
import app.yoinks.android.ui.components.glass
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme

private data class Choice<T>(val value: T, val label: String)

@Composable
fun SettingsScreen(
    onOpenLicenses: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val updating by viewModel.updating.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    val updatedFmt = stringResource(R.string.update_done)
    val latestFmt = stringResource(R.string.update_latest)
    val skipped = stringResource(R.string.update_skipped)
    val cleared = stringResource(R.string.log_cleared)
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            val msg = when (e) {
                is SettingsEvent.UpdateResult -> when (val r = e.result) {
                    is EngineUpdateResult.Updated -> updatedFmt.format(r.version ?: "?")
                    is EngineUpdateResult.AlreadyUpToDate -> latestFmt.format(r.version ?: "?")
                    EngineUpdateResult.SkippedDownloadsActive -> skipped
                }
                is SettingsEvent.Error -> resources.getString(errorMessageRes(e.type))
                SettingsEvent.LogCleared -> cleared
            }
            snackbar.showSnackbar(msg)
        }
    }

    fun <T> choose(title: String, options: List<Choice<T>>, current: T, onPick: (T) -> Unit) {
        dialog = {
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(title) },
                text = {
                    Column {
                        options.forEach { option ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .selectable(selected = option.value == current, role = Role.RadioButton) {
                                        onPick(option.value); dialog = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = option.value == current, onClick = null)
                                Text(option.label, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.close)) } },
            )
        }
    }

    val themeLabels = mapOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    val behaviorLabels = mapOf(
        DownloadBehavior.ASK to stringResource(R.string.behavior_ask),
        DownloadBehavior.AUTO_VIDEO to stringResource(R.string.behavior_auto_video),
        DownloadBehavior.AUTO_AUDIO to stringResource(R.string.behavior_auto_audio),
    )
    val containerLabels = mapOf(
        VideoContainer.MP4 to stringResource(R.string.container_mp4_desc),
        VideoContainer.MKV to stringResource(R.string.container_mkv_desc),
        VideoContainer.WEBM to stringResource(R.string.container_webm_desc),
    )
    val loading = stringResource(R.string.loading)
    val unknown = stringResource(R.string.unknown)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { UniDownTopBar(title = stringResource(R.string.nav_settings)) },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(contentPadding)) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(contentPadding)
                    .padding(bottom = 16.dp),
            ) {
                Group(stringResource(R.string.settings_general)) {
                    val behaviorTitle = stringResource(R.string.settings_behavior)
                    Item(Icons.Outlined.TouchApp, behaviorTitle, behaviorLabels.getValue(s.behavior)) {
                        choose(behaviorTitle, DownloadBehavior.entries.map { Choice(it, behaviorLabels.getValue(it)) }, s.behavior) { v -> viewModel.update { it.copy(behavior = v) } }
                    }
                    SwitchItem(Icons.Outlined.Notifications, stringResource(R.string.settings_notifications), stringResource(R.string.settings_notifications_desc), s.notificationsEnabled) { v ->
                        viewModel.update { it.copy(notificationsEnabled = v) }
                    }
                }

                Group(stringResource(R.string.settings_appearance)) {
                    val themeTitle = stringResource(R.string.settings_theme)
                    Item(Icons.Outlined.DarkMode, themeTitle, themeLabels.getValue(s.themeMode)) {
                        choose(themeTitle, ThemeMode.entries.map { Choice(it, themeLabels.getValue(it)) }, s.themeMode) { v -> viewModel.update { it.copy(themeMode = v) } }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SwitchItem(Icons.Outlined.Palette, stringResource(R.string.settings_dynamic_color), stringResource(R.string.settings_dynamic_color_desc), s.dynamicColor) { v ->
                            viewModel.update { it.copy(dynamicColor = v) }
                        }
                    }
                }

                Group(stringResource(R.string.settings_downloads)) {
                    val vqTitle = stringResource(R.string.settings_video_quality)
                    Item(Icons.Outlined.HighQuality, vqTitle, s.defaultVideoQuality.label) {
                        choose(vqTitle, VideoQuality.entries.map { Choice(it, it.label) }, s.defaultVideoQuality) { v -> viewModel.update { it.copy(defaultVideoQuality = v) } }
                    }
                    val aqTitle = stringResource(R.string.settings_audio_quality)
                    Item(Icons.Outlined.GraphicEq, aqTitle, s.defaultAudioQuality.label) {
                        choose(aqTitle, AudioQuality.entries.map { Choice(it, it.label) }, s.defaultAudioQuality) { v -> viewModel.update { it.copy(defaultAudioQuality = v) } }
                    }
                    val containerTitle = stringResource(R.string.settings_container)
                    Item(Icons.Outlined.Movie, containerTitle, containerLabels.getValue(s.container)) {
                        choose(containerTitle, VideoContainer.entries.map { Choice(it, containerLabels.getValue(it)) }, s.container) { v -> viewModel.update { it.copy(container = v) } }
                    }
                    val concurrentTitle = stringResource(R.string.settings_concurrent)
                    Item(Icons.Outlined.SwapVert, concurrentTitle, s.maxConcurrentDownloads.toString()) {
                        choose(
                            concurrentTitle,
                            (AppSettings.MIN_CONCURRENT..AppSettings.MAX_CONCURRENT).map { Choice(it, it.toString()) },
                            s.maxConcurrentDownloads,
                        ) { v -> viewModel.update { it.copy(maxConcurrentDownloads = v) } }
                    }
                }

                Group(stringResource(R.string.settings_storage)) {
                    Item(Icons.Outlined.Folder, stringResource(R.string.settings_save_location), stringResource(R.string.settings_save_location_value), onClick = null)
                }

                Group(stringResource(R.string.settings_engine)) {
                    SwitchItem(Icons.Outlined.Update, stringResource(R.string.settings_auto_update), stringResource(R.string.settings_auto_update_desc), s.autoUpdateEngine) { v ->
                        viewModel.update { it.copy(autoUpdateEngine = v) }
                    }
                    Item(Icons.Outlined.Terminal, stringResource(R.string.settings_ytdlp_version), versions?.ytDlp ?: if (versions == null) loading else unknown, onClick = null)
                    Item(Icons.Outlined.Layers, stringResource(R.string.settings_ffmpeg_version), versions?.ffmpeg ?: if (versions == null) loading else unknown, onClick = null)
                    Item(Icons.Outlined.Memory, stringResource(R.string.settings_python_version), versions?.python ?: if (versions == null) loading else unknown, onClick = null)
                    Item(Icons.Outlined.Extension, stringResource(R.string.settings_extractors), versions?.extractorCount?.toString() ?: if (versions == null) loading else unknown, onClick = null)
                    Item(
                        Icons.Outlined.SystemUpdate,
                        stringResource(if (updating) R.string.update_checking else R.string.settings_check_update),
                        null,
                        trailing = { if (updating) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = BrandColors.Violet) },
                        onClick = if (updating) null else { { viewModel.checkForEngineUpdate() } },
                    )
                }

                Group(stringResource(R.string.settings_about)) {
                    AboutHeader(viewModel.appVersion)
                    Item(Icons.Outlined.Info, stringResource(R.string.settings_app_version), viewModel.appVersion, onClick = null)
                    Item(Icons.Outlined.Shield, stringResource(R.string.settings_privacy), stringResource(R.string.settings_privacy_desc), onClick = null)
                    Item(Icons.Outlined.Code, stringResource(R.string.settings_licenses), null, onClick = onOpenLicenses)
                    Item(Icons.Outlined.BugReport, stringResource(R.string.settings_share_log), stringResource(R.string.settings_share_log_desc)) {
                        val file = viewModel.logFile()
                        if (file.exists()) {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            context.startActivity(Intent.createChooser(send, null))
                        }
                    }
                    Item(Icons.Outlined.CleaningServices, stringResource(R.string.settings_clear_log), null) { viewModel.clearLog() }
                }

                Text(
                    stringResource(R.string.fair_use),
                    style = MaterialTheme.typography.bodySmall,
                    color = UniDownTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
        }
    }
    dialog?.invoke()
}

/** A titled glass card holding a group of settings rows. */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = UniDownTheme.colors.accent,
        modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)), content = content)
}

@Composable
private fun AboutHeader(version: String) {
    val c = UniDownTheme.colors
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        UniDownLogo(size = 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            UniDownWordmark(fontSize = MaterialTheme.typography.headlineSmall.fontSize)
            Text(stringResource(R.string.app_subtitle), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodySmall, color = c.textSecondary.copy(alpha = 0.8f))
        }
    }
    HorizontalDivider(color = c.border)
}

/** Rounded, gradient-tinted badge for a row's icon. */
@Composable
private fun IconBadge(icon: ImageVector) {
    val c = UniDownTheme.colors
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    if (c.isDark) listOf(Color(0x557045F5), Color(0x33A855F7)) else listOf(Color(0x267045F5), Color(0x1AA855F7)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) {
    val c = UniDownTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun Item(
    icon: ImageVector,
    title: String,
    value: String?,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    SettingRow(
        icon = icon,
        title = title,
        subtitle = value,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        trailing = {
            when {
                trailing != null -> trailing()
                onClick != null -> Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = UniDownTheme.colors.textSecondary,
                )
            }
        },
    )
}

@Composable
private fun SwitchItem(icon: ImageVector, title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(
        icon = icon,
        title = title,
        subtitle = description,
        modifier = Modifier.selectable(selected = checked, role = Role.Switch) { onChange(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedTrackColor = Color.Transparent,
                ),
            )
        },
    )
}
