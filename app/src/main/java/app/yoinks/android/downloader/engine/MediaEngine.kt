package app.yoinks.android.downloader.engine

import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.ProcessingStage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Replaceable media extraction/download backend. The UI and business logic
 * only ever talk to this interface; the yt-dlp implementation lives in
 * `downloader.ytdlp`. All failures are thrown as
 * [app.yoinks.android.domain.model.AppException].
 */
interface MediaEngine {
    val state: StateFlow<EngineState>

    /** Unpacks runtimes on first launch. Safe to call repeatedly. */
    suspend fun ensureReady()

    suspend fun fetchInfo(url: String): MediaInfo

    /**
     * Cold flow that runs one download while collected. Cancelling the
     * collector kills the engine process (partial files are kept so the same
     * spec can continue later where the protocol allows it).
     */
    fun download(spec: EngineDownloadSpec): Flow<EngineEvent>

    suspend fun versions(refresh: Boolean = false): EngineVersions

    /** Updates the extractor engine itself (yt-dlp) from its official release channel. */
    suspend fun update(): EngineUpdateResult
}

data class EngineDownloadSpec(
    val taskId: Long,
    val url: String,
    val preset: DownloadPreset,
    /** Private working directory; the finished file is moved out by the caller. */
    val workDir: File,
    /** Previously fetched metadata; lets the engine skip a second extraction. */
    val infoJsonPath: String?,
    /** Known sizes of individual formats by id, for honest multi-stream progress. */
    val knownFormatSizes: Map<String, Long> = emptyMap(),
)

sealed interface EngineEvent {
    data class Progress(
        val downloadedBytes: Long,
        val totalBytes: Long?,
        val fraction: Float?,
        val speedBytesPerSec: Double?,
        val etaSeconds: Long?,
        val part: Int,
        val partCount: Int,
    ) : EngineEvent

    data class Processing(val stage: ProcessingStage) : EngineEvent

    data class Completed(val file: File) : EngineEvent
}
