package app.yoinks.android.ui.screens.home

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yoinks.android.R
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.ui.common.errorMessageRes
import app.yoinks.android.ui.components.LoadingState
import app.yoinks.android.ui.components.PlatformCard
import app.yoinks.android.ui.components.PlatformIcon
import app.yoinks.android.ui.components.PlatformIconCollage
import app.yoinks.android.ui.components.PrimaryGradientButton
import app.yoinks.android.ui.components.SecondaryButton
import app.yoinks.android.ui.components.SectionHeader
import app.yoinks.android.ui.components.UniDownTopBar
import app.yoinks.android.ui.components.UrlInputField
import app.yoinks.android.ui.components.glass
import app.yoinks.android.ui.components.shortLabel
import app.yoinks.android.ui.screens.formats.FormatPickerSheet
import app.yoinks.android.ui.theme.UniDownTheme
import kotlinx.coroutines.launch
import java.text.NumberFormat

/** Shown on Home, two rows of four. Threads is left out: current yt-dlp has no Threads extractor. */
private val POPULAR = listOf(
    Platform.YOUTUBE, Platform.INSTAGRAM, Platform.TIKTOK, Platform.X,
    Platform.FACEBOOK, Platform.VIMEO, Platform.REDDIT, Platform.TWITCH,
)

/** Everything in the "See all" sheet: sites the app recognises and yt-dlp has extractors for. */
private val ALL_PLATFORMS = POPULAR + listOf(
    Platform.YOUTUBE_MUSIC, Platform.SOUNDCLOUD, Platform.DAILYMOTION, Platform.PINTEREST, Platform.BILIBILI, Platform.BANDCAMP,
)

private val HOMEPAGES = mapOf(
    Platform.YOUTUBE to "https://www.youtube.com/",
    Platform.YOUTUBE_MUSIC to "https://music.youtube.com/",
    Platform.INSTAGRAM to "https://www.instagram.com/",
    Platform.TIKTOK to "https://www.tiktok.com/",
    Platform.X to "https://x.com/",
    Platform.FACEBOOK to "https://www.facebook.com/watch/",
    Platform.VIMEO to "https://vimeo.com/",
    Platform.REDDIT to "https://www.reddit.com/",
    Platform.TWITCH to "https://www.twitch.tv/",
    Platform.SOUNDCLOUD to "https://soundcloud.com/",
    Platform.DAILYMOTION to "https://www.dailymotion.com/",
    Platform.PINTEREST to "https://www.pinterest.com/",
    Platform.BILIBILI to "https://www.bilibili.com/",
    Platform.BANDCAMP to "https://bandcamp.com/",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDownloads: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val queuedText = stringResource(R.string.queued_snackbar)
    val viewText = stringResource(R.string.view)
    val clipboardEmpty = stringResource(R.string.clipboard_empty)
    val storageNeeded = stringResource(R.string.storage_permission_needed)
    val noApp = stringResource(R.string.no_app_to_open)
    var showAllPlatforms by rememberSaveable { mutableStateOf(false) }

    // Closing the format sheet must not hand focus back to the link field: that
    // would pop the keyboard up again and hide the navigation bar.
    LaunchedEffect(state.showPicker) { focus.clearFocus() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.Queued -> scope.launch {
                    if (snackbar.showSnackbar(queuedText, actionLabel = viewText) == SnackbarResult.ActionPerformed) onOpenDownloads()
                }
            }
        }
    }

    // Download needs: notifications (Android 13+, optional) and legacy storage (Android 8–9, required).
    var pendingDownload by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (pendingDownload) {
            pendingDownload = false
            viewModel.download()
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.download() else scope.launch { snackbar.showSnackbar(storageNeeded) }
    }
    var askedNotifications by rememberSaveable { mutableStateOf(false) }

    fun startDownload() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotifications &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askedNotifications = true
            pendingDownload = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        viewModel.download()
    }

    fun pasteFromClipboard() {
        val clip = context.getSystemService(ClipboardManager::class.java)
            ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        if (clip.isNullOrBlank()) scope.launch { snackbar.showSnackbar(clipboardEmpty) } else viewModel.onPaste(clip)
    }

    fun openPlatform(platform: Platform) {
        val url = HOMEPAGES[platform] ?: return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(noApp) }
        }
    }

    val form: @Composable ColumnScope.() -> Unit = {
        LinkForm(
            state = state,
            onUrlChange = viewModel::onUrlChange,
            onPaste = ::pasteFromClipboard,
            onClear = viewModel::clear,
            onFetch = { focus.clearFocus(); viewModel.fetch() },
            onCancel = viewModel::cancelFetch,
            onRetryEngine = viewModel::retryEngine,
        )
        Spacer(Modifier.height(28.dp))
        PlatformsSection(
            onSeeAll = { showAllPlatforms = true },
            onOpen = ::openPlatform,
        )
        Spacer(Modifier.height(20.dp))
        SupportedInfo(state.extractorCount)
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(contentPadding)) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 720.dp
            // Keep the hero modest on short screens so the link field stays above the fold.
            val heroWidth = (maxHeight * 0.52f).coerceIn(220.dp, 360.dp)
            // Side by side, the whole hero (brand, icons, headline) must fit above the
            // floating bar: size the collage from the height that is left.
            val sideHeroWidth = ((maxHeight - contentPadding.calculateBottomPadding() - 190.dp) / 0.66f).coerceIn(140.dp, 420.dp)
            if (wide) {
                // Landscape phones and tablets: hero on the left, the form on the right.
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        UniDownTopBar()
                        Hero(collageMaxWidth = sideHeroWidth)
                    }
                    Spacer(Modifier.width(32.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .imePadding()
                            .padding(contentPadding)
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(Modifier.widthIn(max = 520.dp), content = form)
                    }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(contentPadding)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 560.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        UniDownTopBar()
                        Hero(collageMaxWidth = heroWidth)
                        Spacer(Modifier.height(24.dp))
                        form()
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (state.showPicker) {
        FormatPickerSheet(
            state = state,
            onDismiss = viewModel::dismissPicker,
            onTab = viewModel::selectTab,
            onVideo = viewModel::selectVideo,
            onAudio = viewModel::selectAudio,
            onDownload = ::startDownload,
        )
    }

    if (showAllPlatforms) {
        AllPlatformsSheet(
            extractorCount = state.extractorCount,
            ytDlpVersion = state.ytDlpVersion,
            onOpen = { showAllPlatforms = false; openPlatform(it) },
            onDismiss = { showAllPlatforms = false },
        )
    }
}

@Composable
private fun Hero(collageMaxWidth: Dp, modifier: Modifier = Modifier) {
    val c = UniDownTheme.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        PlatformIconCollage(
            contentDescription = stringResource(R.string.hero_description),
            modifier = Modifier.widthIn(max = collageMaxWidth),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.headline),
            style = MaterialTheme.typography.headlineMedium,
            color = c.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LinkForm(
    state: HomeUiState,
    onUrlChange: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onFetch: () -> Unit,
    onCancel: () -> Unit,
    onRetryEngine: () -> Unit,
) {
    val c = UniDownTheme.colors
    val inputError = state.error != null && state.url.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        UrlInputField(
            value = state.url,
            onValueChange = onUrlChange,
            placeholder = stringResource(R.string.url_hint),
            onPaste = onPaste,
            onClear = onClear,
            onGo = onFetch,
            pasteDescription = stringResource(R.string.paste),
            clearDescription = stringResource(R.string.clear),
            enabled = !state.loading,
            isError = inputError,
            errorDescription = state.error?.let { stringResource(errorMessageRes(it.type)) },
            modifier = Modifier.fillMaxWidth().testTag("url_input"),
        )

        AnimatedVisibility(
            visible = state.detected != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            state.detected?.let { source ->
                Row(
                    Modifier.padding(start = 12.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformIcon(source.platform, size = 20.dp, depth = false)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.detected_platform, source.displayName),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.accent,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton(onClick = onPaste, enabled = !state.loading) {
                Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.paste))
            }
            AnimatedContent(
                targetState = state.loading,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "fetch",
            ) { loading ->
                if (loading) {
                    // Tapping while fetching cancels, as before.
                    SecondaryButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.fetching_formats), maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel), modifier = Modifier.size(18.dp))
                    }
                } else {
                    PrimaryGradientButton(
                        onClick = onFetch,
                        enabled = state.url.isNotBlank() && state.engine !is EngineState.Failed,
                        modifier = Modifier.fillMaxWidth().testTag("get_formats"),
                    ) {
                        Text(stringResource(R.string.get_formats), maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        EngineStatus(state.engine, onRetry = onRetryEngine)

        AnimatedVisibility(visible = state.error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            state.error?.let { error ->
                ErrorCard(error, onRetry = if (error.type != ErrorType.INVALID_URL) onFetch else null)
            }
        }
    }
}

@Composable
private fun EngineStatus(engine: EngineState, onRetry: () -> Unit) {
    val text = when (engine) {
        EngineState.Initializing -> stringResource(R.string.engine_initializing)
        is EngineState.Updating -> stringResource(R.string.engine_updating)
        is EngineState.Failed -> stringResource(R.string.engine_failed)
        else -> null
    } ?: return
    if (engine is EngineState.Failed) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = UniDownTheme.colors.danger, modifier = Modifier.weight(1f))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
        }
    } else {
        LoadingState(text, Modifier.padding(top = 14.dp, start = 8.dp))
    }
}

@Composable
private fun ErrorCard(error: UiError, onRetry: (() -> Unit)?) {
    val c = UniDownTheme.colors
    var showDetail by remember(error) { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .glass(shape)
            .border(1.dp, c.danger.copy(alpha = 0.55f), shape)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)
            .testTag("error_card"),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = c.danger)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(errorMessageRes(error.type)),
                color = c.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
        }
        if (showDetail && error.detail != null) {
            SelectionContainer {
                Text(
                    error.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, start = 36.dp, end = 8.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (error.detail != null && !showDetail) {
                TextButton(onClick = { showDetail = true }) { Text(stringResource(R.string.details)) }
            }
            if (onRetry != null) TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
        }
    }
}

@Composable
private fun PlatformsSection(onSeeAll: () -> Unit, onOpen: (Platform) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.popular_platforms)) {
            TextButton(onClick = onSeeAll) { Text(stringResource(R.string.see_all), color = UniDownTheme.colors.textSecondary) }
        }
        Spacer(Modifier.height(8.dp))
        PlatformGrid(POPULAR, onOpen)
    }
}

/** Responsive grid: four columns on phones, more as width allows (cards stay ≥ 72dp wide). */
@Composable
private fun PlatformGrid(platforms: List<Platform>, onOpen: (Platform) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 10.dp
        val columns = ((maxWidth + gap) / (72.dp + gap)).toInt().coerceIn(3, 6).let { if (it == 5) 4 else it }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            platforms.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { p ->
                        PlatformCard(
                            platform = p,
                            onClick = { onOpen(p) },
                            onClickLabel = stringResource(R.string.open_platform, p.shortLabel),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SupportedInfo(extractorCount: Int?) {
    val c = UniDownTheme.colors
    val headline = if (extractorCount != null) {
        stringResource(R.string.supported_count, NumberFormat.getIntegerInstance().format((extractorCount / 100) * 100))
    } else stringResource(R.string.supported_count_unknown)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(headline, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        }
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.supported_categories), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.supported_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllPlatformsSheet(
    extractorCount: Int?,
    ytDlpVersion: String?,
    onOpen: (Platform) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = UniDownTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.backgroundElevated,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(stringResource(R.string.all_platforms_title), style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.platforms_hint), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Spacer(Modifier.height(16.dp))
            Box { PlatformGrid(ALL_PLATFORMS, onOpen) }
            Spacer(Modifier.height(16.dp))
            val more = if (extractorCount != null && ytDlpVersion != null) {
                val rounded = (extractorCount / 100) * 100
                stringResource(R.string.supported_more, rounded, ytDlpVersion)
                    .replace(rounded.toString(), NumberFormat.getIntegerInstance().format(rounded))
            } else stringResource(R.string.supported_more_unknown)
            Text(more, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.supported_disclaimer), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
    }
}
