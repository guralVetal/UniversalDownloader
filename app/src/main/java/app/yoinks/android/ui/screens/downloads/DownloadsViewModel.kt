package app.yoinks.android.ui.screens.downloads

import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.repository.FileDeleteResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Status filter (from the filter menu). */
enum class DownloadsFilter { ALL, ACTIVE, COMPLETED, FAILED }

/** Media-type tabs: All / Video / Audio. */
enum class MediaFilter { ALL, VIDEO, AUDIO }

enum class DownloadsSort { NEWEST, OLDEST, NAME }

data class DownloadItem(val task: DownloadTask, val live: LiveProgress?)

data class DownloadsUiState(
    val items: List<DownloadItem> = emptyList(),
    val filter: DownloadsFilter = DownloadsFilter.ALL,
    val media: MediaFilter = MediaFilter.ALL,
    val sort: DownloadsSort = DownloadsSort.NEWEST,
    val query: String = "",
    /** Per-status counts over everything in history (used for "Clear finished"). */
    val counts: Map<DownloadsFilter, Int> = emptyMap(),
    /** Per-media-type counts after the status filter and search are applied (shown on the tabs). */
    val mediaCounts: Map<MediaFilter, Int> = emptyMap(),
    /** Total entries in history, before any filter. */
    val total: Int = 0,
    val loaded: Boolean = false,
) {
    val isFiltered: Boolean get() = filter != DownloadsFilter.ALL || media != MediaFilter.ALL || query.isNotBlank()
}

sealed interface DownloadsEvent {
    data class ConfirmDelete(val sender: IntentSender, val taskId: Long) : DownloadsEvent
    data object DeleteFailed : DownloadsEvent
}

private data class Query(val filter: DownloadsFilter, val media: MediaFilter, val sort: DownloadsSort, val text: String)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val logger: AppLogger,
) : ViewModel() {

    private val query = MutableStateFlow(Query(DownloadsFilter.ALL, MediaFilter.ALL, DownloadsSort.NEWEST, ""))
    private val _events = Channel<DownloadsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val state: StateFlow<DownloadsUiState> = combine(repository.tasks, repository.liveProgress, query) { tasks, live, q ->
        val counts = DownloadsFilter.entries.associateWith { key -> tasks.count { matches(it, key) } }
        val text = q.text.trim()
        val searched = tasks.filter { matches(it, q.filter) && matchesText(it, text) }
        val mediaCounts = MediaFilter.entries.associateWith { m -> searched.count { matches(it, m) } }
        val visible = searched.filter { matches(it, q.media) }.let { list ->
            when (q.sort) {
                // Ties (same millisecond) keep a stable order by id.
                DownloadsSort.NEWEST -> list.sortedWith(compareByDescending<DownloadTask> { it.createdAt }.thenByDescending { it.id })
                DownloadsSort.OLDEST -> list.sortedWith(compareBy<DownloadTask> { it.createdAt }.thenBy { it.id })
                DownloadsSort.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            }
        }
        DownloadsUiState(
            items = visible.map { DownloadItem(it, live[it.id]) },
            filter = q.filter,
            media = q.media,
            sort = q.sort,
            query = q.text,
            counts = counts,
            mediaCounts = mediaCounts,
            total = tasks.size,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    private fun matches(task: DownloadTask, f: DownloadsFilter): Boolean = when (f) {
        DownloadsFilter.ALL -> true
        DownloadsFilter.ACTIVE -> task.status.isActive || task.status == DownloadStatus.PAUSED
        DownloadsFilter.COMPLETED -> task.status == DownloadStatus.COMPLETED
        DownloadsFilter.FAILED -> task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED
    }

    private fun matches(task: DownloadTask, m: MediaFilter): Boolean = when (m) {
        MediaFilter.ALL -> true
        MediaFilter.VIDEO -> task.kind == MediaKind.VIDEO
        MediaFilter.AUDIO -> task.kind == MediaKind.AUDIO
    }

    private fun matchesText(task: DownloadTask, text: String): Boolean =
        text.isEmpty() || listOfNotNull(task.title, task.uploader, task.source.displayName, task.fileName)
            .any { it.contains(text, ignoreCase = true) }

    fun setFilter(f: DownloadsFilter) = query.update { it.copy(filter = f) }
    fun setMedia(m: MediaFilter) = query.update { it.copy(media = m) }
    fun setSort(s: DownloadsSort) = query.update { it.copy(sort = s) }
    fun setQuery(text: String) = query.update { it.copy(text = text) }
    fun clearFilters() = query.update { it.copy(filter = DownloadsFilter.ALL, media = MediaFilter.ALL, text = "") }


    /** Detects files deleted outside the app (e.g. in a file manager). */
    fun sync() = viewModelScope.launch {
        runCatching { repository.syncWithStorage() }.onFailure { logger.w(TAG, "sync failed", it) }
    }

    fun pause(id: Long) = launchSafely { repository.pause(id) }
    fun resume(id: Long) = launchSafely { repository.resume(id) }
    fun cancel(id: Long) = launchSafely { repository.cancel(id) }
    fun retry(id: Long) = launchSafely { repository.retry(id) }
    fun clearFinished() = launchSafely { repository.clearFinished() }

    fun remove(id: Long, deleteFile: Boolean) = launchSafely {
        when (val result = repository.remove(id, deleteFile)) {
            is FileDeleteResult.NeedsConsent -> _events.send(DownloadsEvent.ConfirmDelete(result.intentSender, id))
            is FileDeleteResult.Failed -> _events.send(DownloadsEvent.DeleteFailed)
            else -> Unit
        }
    }

    /** The user approved the system delete dialog: the file is gone, drop the entry. */
    fun onDeleteConfirmed(id: Long) = launchSafely { repository.remove(id, deleteFile = false) }

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: Exception) {
            logger.e(TAG, "action failed", e)
        }
    }

    private companion object {
        const val TAG = "Downloads"
    }
}
