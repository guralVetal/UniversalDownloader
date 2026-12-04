package app.yoinks.android.domain.model

enum class DownloadStatus {
    QUEUED,
    RUNNING,
    /** FFmpeg merge/convert/metadata or copying into Downloads. Progress is indeterminate. */
    PROCESSING,
    PAUSED,
    /** Failed because the connection dropped; resumes automatically when it is back. */
    WAITING_FOR_NETWORK,
    COMPLETED,
    FAILED,
    CANCELLED;

    val isActive: Boolean get() = this == QUEUED || this == RUNNING || this == PROCESSING || this == WAITING_FOR_NETWORK
    val isRunning: Boolean get() = this == RUNNING || this == PROCESSING
}

enum class MediaKind { VIDEO, AUDIO }

data class DownloadTask(
    val id: Long,
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val source: DetectedSource,
    val uploader: String?,
    val durationSeconds: Double?,
    val preset: DownloadPreset,
    val optionLabel: String,
    val status: DownloadStatus,
    val errorType: ErrorType?,
    val errorDetail: String?,
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val estimatedBytes: Long?,
    val fileUri: String?,
    val fileName: String?,
    /** Human readable location, e.g. "Download/video.mp4". */
    val fileLocation: String?,
    val fileSize: Long?,
    val mimeType: String?,
    val fileMissing: Boolean,
    val createdAt: Long,
    val completedAt: Long?,
    val attempts: Int,
    val infoJsonPath: String?,
    val infoFetchedAt: Long?,
) {
    val kind: MediaKind get() = if (preset is DownloadPreset.Audio) MediaKind.AUDIO else MediaKind.VIDEO
}

/** In-memory, high-frequency progress (persisted to Room only occasionally). */
data class LiveProgress(
    val downloadedBytes: Long,
    val totalBytes: Long?,
    /** 0..1, null when it cannot be determined honestly. */
    val fraction: Float?,
    val speedBytesPerSec: Double?,
    val etaSeconds: Long?,
    val part: Int,
    val partCount: Int,
    val stage: ProcessingStage?,
)

enum class ProcessingStage { MERGING, EXTRACTING_AUDIO, EMBEDDING, FIXING, SAVING }
