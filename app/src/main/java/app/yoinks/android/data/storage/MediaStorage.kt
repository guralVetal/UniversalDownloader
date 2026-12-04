package app.yoinks.android.data.storage

import app.yoinks.android.domain.repository.FileDeleteResult
import java.io.File

/** Shared-storage operations for finished downloads. */
interface MediaStorage {
    /** False only on Android 8–9 when the legacy storage permission is missing. */
    fun canWrite(): Boolean

    /** Copies [file] into the public Downloads folder and makes it visible to other apps. */
    suspend fun publish(file: File, mimeType: String): SavedMedia

    suspend fun exists(uri: String): Boolean

    suspend fun delete(uri: String): FileDeleteResult

    /** Free bytes where yt-dlp writes temporary files. */
    fun workFreeBytes(): Long

    /** Free bytes in shared storage (Downloads). */
    fun sharedFreeBytes(): Long

    /** Private scratch directory for one task. */
    fun workDirFor(taskId: Long): File
}

data class SavedMedia(
    val uri: String,
    val displayName: String,
    /** e.g. "Download/My video.mp4" */
    val location: String,
    val sizeBytes: Long,
)
