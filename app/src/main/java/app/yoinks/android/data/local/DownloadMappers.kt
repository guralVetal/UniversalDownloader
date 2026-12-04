package app.yoinks.android.data.local

import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DetectedSource
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.model.VideoContainer
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun DownloadEntity.toDomain(): DownloadTask = DownloadTask(
    id = id,
    url = url,
    title = title,
    thumbnailUrl = thumbnailUrl,
    source = DetectedSource(platform, host),
    uploader = uploader,
    durationSeconds = durationSeconds,
    preset = preset(),
    optionLabel = optionLabel,
    status = status,
    errorType = errorType,
    errorDetail = errorDetail,
    downloadedBytes = downloadedBytes,
    totalBytes = totalBytes,
    estimatedBytes = estimatedBytes,
    fileUri = fileUri,
    fileName = fileName,
    fileLocation = fileLocation,
    fileSize = fileSize,
    mimeType = mimeType,
    fileMissing = fileMissing,
    createdAt = createdAt,
    completedAt = completedAt,
    attempts = attempts,
    infoJsonPath = infoJsonPath,
    infoFetchedAt = infoFetchedAt,
)

fun DownloadEntity.preset(): DownloadPreset = when (kind) {
    MediaKind.AUDIO -> DownloadPreset.Audio(audioQuality ?: AudioQuality.BEST)
    MediaKind.VIDEO -> DownloadPreset.Video(videoHeight, container ?: VideoContainer.MP4)
}

fun DownloadEntity.formatSizeMap(): Map<String, Long> = formatSizes?.let {
    runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull()
}.orEmpty()

fun encodeFormatSizes(sizes: Map<String, Long>): String? =
    sizes.takeIf { it.isNotEmpty() }?.let { json.encodeToString(it) }
