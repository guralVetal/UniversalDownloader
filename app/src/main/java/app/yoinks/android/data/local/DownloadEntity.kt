package app.yoinks.android.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.domain.model.VideoContainer

@Entity(tableName = "downloads", indices = [Index("status"), Index("created_at")])
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    @ColumnInfo(name = "thumbnail_url") val thumbnailUrl: String?,
    val platform: Platform,
    val host: String,
    val uploader: String?,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Double?,
    val kind: MediaKind,
    @ColumnInfo(name = "video_height") val videoHeight: Int?,
    val container: VideoContainer?,
    @ColumnInfo(name = "audio_quality") val audioQuality: AudioQuality?,
    @ColumnInfo(name = "option_label") val optionLabel: String,
    val status: DownloadStatus,
    @ColumnInfo(name = "error_type") val errorType: ErrorType? = null,
    @ColumnInfo(name = "error_detail") val errorDetail: String? = null,
    @ColumnInfo(name = "downloaded_bytes") val downloadedBytes: Long = 0,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long? = null,
    @ColumnInfo(name = "estimated_bytes") val estimatedBytes: Long? = null,
    @ColumnInfo(name = "file_uri") val fileUri: String? = null,
    @ColumnInfo(name = "file_name") val fileName: String? = null,
    @ColumnInfo(name = "file_location") val fileLocation: String? = null,
    @ColumnInfo(name = "file_size") val fileSize: Long? = null,
    @ColumnInfo(name = "mime_type") val mimeType: String? = null,
    @ColumnInfo(name = "file_missing") val fileMissing: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    val attempts: Int = 0,
    @ColumnInfo(name = "info_json_path") val infoJsonPath: String? = null,
    @ColumnInfo(name = "info_fetched_at") val infoFetchedAt: Long? = null,
    /** JSON map of format id → size, for multi-stream progress. */
    @ColumnInfo(name = "format_sizes") val formatSizes: String? = null,
)
