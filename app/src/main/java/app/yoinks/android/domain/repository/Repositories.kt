package app.yoinks.android.domain.repository

import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.domain.model.MediaInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

interface MediaRepository {
    /** Extracts metadata and formats. Does not download media. */
    suspend fun fetchInfo(url: String): MediaInfo
}

interface EngineRepository {
    val state: StateFlow<EngineState>
    suspend fun ensureReady()
    suspend fun versions(refresh: Boolean = false): EngineVersions
    suspend fun update(): EngineUpdateResult
    /** Runs a background update check when enabled and due. */
    suspend fun autoUpdateIfDue()
}

/** Result of removing a completed file from shared storage. */
sealed interface FileDeleteResult {
    data object Deleted : FileDeleteResult
    data object AlreadyGone : FileDeleteResult
    /** Android needs the user to confirm (file not owned by this install). */
    data class NeedsConsent(val intentSender: android.content.IntentSender) : FileDeleteResult
    data class Failed(val reason: String?) : FileDeleteResult
}

interface DownloadRepository {
    val tasks: Flow<List<DownloadTask>>
    val liveProgress: StateFlow<Map<Long, LiveProgress>>
    val activeCount: Flow<Int>

    suspend fun enqueue(info: MediaInfo, preset: DownloadPreset, optionLabel: String, estimatedBytes: Long?): Long
    suspend fun pause(id: Long)
    suspend fun resume(id: Long)
    suspend fun cancel(id: Long)
    suspend fun retry(id: Long)
    /** Removes the history entry; optionally deletes the downloaded file too. */
    suspend fun remove(id: Long, deleteFile: Boolean): FileDeleteResult?
    suspend fun clearFinished()
    /** Marks completed entries whose files were deleted outside the app. */
    suspend fun syncWithStorage()
}
