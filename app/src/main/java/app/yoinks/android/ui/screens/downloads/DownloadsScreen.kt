package app.yoinks.android.ui.screens.downloads

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yoinks.android.R
import app.yoinks.android.core.util.FileIntents
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.ui.components.DownloadCardActions
import app.yoinks.android.ui.components.DownloadMediaCard
import app.yoinks.android.ui.components.EmptyState
import app.yoinks.android.ui.components.SegmentedTab
import app.yoinks.android.ui.components.SegmentedTabs
import app.yoinks.android.ui.components.UniDownTopBar
import app.yoinks.android.ui.components.glass
import app.yoinks.android.ui.theme.BrandColors
import app.yoinks.android.ui.theme.UniDownTheme
import kotlinx.coroutines.launch

@Composable
fun DownloadsScreen(
    onOpenHome: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var pendingDeleteId by rememberSaveable { mutableLongStateOf(-1L) }
    val noApp = stringResource(R.string.no_app_to_open)
    val scope = rememberCoroutineScope()
    fun start(intent: Intent) {
        if (!tryStart(context, intent)) scope.launch { snackbar.showSnackbar(noApp) }
    }
    val deleteFailed = stringResource(R.string.delete_failed)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.sync() }

    val deleteConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingDeleteId >= 0) viewModel.onDeleteConfirmed(pendingDeleteId)
        pendingDeleteId = -1
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DownloadsEvent.ConfirmDelete -> {
                    pendingDeleteId = event.taskId
                    deleteConsent.launch(IntentSenderRequest.Builder(event.sender).build())
                }
                DownloadsEvent.DeleteFailed -> snackbar.showSnackbar(deleteFailed)
            }
        }
    }

    var confirmDelete by remember { mutableStateOf<DownloadTask?>(null) }
    var showLocation by remember { mutableStateOf<DownloadTask?>(null) }
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AnimatedContent(searching, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "search") { isSearching ->
                if (isSearching) {
                    SearchBar(
                        query = state.query,
                        onQuery = viewModel::setQuery,
                        onClose = { searching = false; viewModel.setQuery("") },
                    )
                } else {
                    UniDownTopBar(title = stringResource(R.string.nav_downloads)) {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        FilterMenu(state, viewModel)
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(contentPadding)) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val all = stringResource(R.string.filter_all)
            val video = stringResource(R.string.filter_video)
            val audio = stringResource(R.string.filter_audio)
            fun label(text: String, m: MediaFilter) = (state.mediaCounts[m] ?: 0).let { n -> if (state.loaded) "$text ($n)" else text }
            SegmentedTabs(
                tabs = listOf(
                    SegmentedTab(MediaFilter.ALL, label(all, MediaFilter.ALL), Icons.Outlined.LibraryMusic, "media_all"),
                    SegmentedTab(MediaFilter.VIDEO, label(video, MediaFilter.VIDEO), Icons.Outlined.Videocam, "media_video"),
                    SegmentedTab(MediaFilter.AUDIO, label(audio, MediaFilter.AUDIO), Icons.Outlined.Audiotrack, "media_audio"),
                ),
                selected = state.media,
                onSelect = viewModel::setMedia,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            when {
                !state.loaded -> Unit
                state.items.isEmpty() && state.total == 0 -> Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Outlined.Download,
                        title = stringResource(R.string.empty_downloads),
                        message = stringResource(R.string.empty_downloads_hint),
                        actionLabel = stringResource(R.string.go_home),
                        onAction = onOpenHome,
                    )
                }
                state.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Outlined.SearchOff,
                        title = stringResource(R.string.no_matches),
                        message = stringResource(R.string.no_matches_hint),
                        actionLabel = stringResource(R.string.clear_filters),
                        onAction = { viewModel.clearFilters(); searching = false },
                    )
                }
                else -> {
                    val layoutDirection = LocalLayoutDirection.current
                    LazyVerticalGrid(
                        // Two columns on phones, more on wide screens and in landscape.
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp + contentPadding.calculateStartPadding(layoutDirection),
                            end = 16.dp + contentPadding.calculateEndPadding(layoutDirection),
                            top = 8.dp,
                            bottom = 16.dp + contentPadding.calculateBottomPadding(),
                        ),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().testTag("downloads_list"),
                    ) {
                        items(state.items, key = { it.task.id }) { item ->
                            val task = item.task
                            DownloadMediaCard(
                                task = task,
                                live = item.live,
                                actions = DownloadCardActions(
                                    onPause = { viewModel.pause(task.id) },
                                    onResume = { viewModel.resume(task.id) },
                                    onCancel = { viewModel.cancel(task.id) },
                                    onRetry = { viewModel.retry(task.id) },
                                    onOpen = { task.fileUri?.let { start(FileIntents.open(context, it, task.mimeType)) } },
                                    onShare = { task.fileUri?.let { start(FileIntents.share(context, it, task.mimeType, task.title)) } },
                                    onDelete = { confirmDelete = task },
                                    onRemove = { viewModel.remove(task.id, deleteFile = false) },
                                    onLocation = { showLocation = task },
                                ),
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_message, task.fileName ?: task.title)) },
            confirmButton = {
                TextButton(onClick = { viewModel.remove(task.id, deleteFile = true); confirmDelete = null }) {
                    Text(stringResource(R.string.delete_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.remove(task.id, deleteFile = false); confirmDelete = null }) {
                    Text(stringResource(R.string.remove_only))
                }
            },
        )
    }

    showLocation?.let { task ->
        AlertDialog(
            onDismissRequest = { showLocation = null },
            title = { Text(stringResource(R.string.location_title)) },
            text = { Text("Internal storage › ${task.fileLocation ?: task.fileName}") },
            confirmButton = {
                TextButton(onClick = { start(FileIntents.showDownloadsFolder()); showLocation = null }) {
                    Text(stringResource(R.string.open_downloads_app))
                }
            },
            dismissButton = { TextButton(onClick = { showLocation = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val c = UniDownTheme.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_close_search))
        }
        val shape = RoundedCornerShape(percent = 50)
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .glass(shape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.search_hint), color = c.textSecondary, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(BrandColors.Violet),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("downloads_search"),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear), tint = c.textSecondary)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun FilterMenu(state: DownloadsUiState, viewModel: DownloadsViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.action_filter_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuHeader(stringResource(R.string.filter_status))
            DownloadsFilter.entries.forEach { f ->
                val label = when (f) {
                    DownloadsFilter.ALL -> R.string.filter_all
                    DownloadsFilter.ACTIVE -> R.string.filter_active
                    DownloadsFilter.COMPLETED -> R.string.filter_completed
                    DownloadsFilter.FAILED -> R.string.filter_failed
                }
                val count = state.counts[f] ?: 0
                CheckItem(stringResource(R.string.filter_count, stringResource(label), count), state.filter == f) {
                    viewModel.setFilter(f); open = false
                }
            }
            HorizontalDivider()
            MenuHeader(stringResource(R.string.sort_title))
            listOf(
                DownloadsSort.NEWEST to R.string.sort_newest,
                DownloadsSort.OLDEST to R.string.sort_oldest,
                DownloadsSort.NAME to R.string.sort_name,
            ).forEach { (sort, label) ->
                CheckItem(stringResource(label), state.sort == sort) { viewModel.setSort(sort); open = false }
            }
            if ((state.counts[DownloadsFilter.COMPLETED] ?: 0) + (state.counts[DownloadsFilter.FAILED] ?: 0) > 0) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_clear_finished)) },
                    leadingIcon = { Icon(Icons.Filled.DeleteSweep, null) },
                    onClick = { viewModel.clearFinished(); open = false },
                )
            }
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = UniDownTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun CheckItem(text: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        trailingIcon = { if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = UniDownTheme.colors.accent) },
        onClick = onClick,
    )
}

/** Starts [intent]; returns false when no installed app can handle it. */
private fun tryStart(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}
