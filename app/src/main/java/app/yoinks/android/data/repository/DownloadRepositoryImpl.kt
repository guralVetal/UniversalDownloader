package app.yoinks.android.data.repository

import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.data.local.DownloadDao
import app.yoinks.android.data.local.DownloadEntity
import app.yoinks.android.data.local.encodeFormatSizes
import app.yoinks.android.data.local.toDomain
import app.yoinks.android.data.storage.MediaStorage
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.repository.FileDeleteResult
import app.yoinks.android.downloader.manager.DownloadManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    private val dao: DownloadDao,
    private val manager: DownloadManager,
    private val storage: MediaStorage,
    private val logger: AppLogger,
) : DownloadRepository {

    override val tasks: Flow<List<DownloadTask>> = dao.observeAll().map { list -> list.map { it.toDomain() } }
    override val liveProgress: StateFlow<Map<Long, LiveProgress>> = manager.liveProgress
    override val activeCount: Flow<Int> = dao.observeCount(DownloadManager.ACTIVE_STATUSES)

    override suspend fun enqueue(info: MediaInfo, preset: DownloadPreset, optionLabel: String, estimatedBytes: Long?): Long {
        val now = System.currentTimeMillis()
        val entity = DownloadEntity(
            url = info.webpageUrl.takeIf { it.startsWith("http") } ?: info.originalUrl,
            title = info.title,
            thumbnailUrl = info.thumbnailUrl,
            platform = info.source.platform,
            host = info.source.host,
            uploader = info.uploader,
            durationSeconds = info.durationSeconds,
            kind = if (preset is DownloadPreset.Audio) MediaKind.AUDIO else MediaKind.VIDEO,
            videoHeight = (preset as? DownloadPreset.Video)?.maxHeight,
            container = (preset as? DownloadPreset.Video)?.container,
            audioQuality = (preset as? DownloadPreset.Audio)?.quality,
            optionLabel = optionLabel,
            status = DownloadStatus.QUEUED,
            estimatedBytes = estimatedBytes,
            createdAt = now,
            updatedAt = now,
            infoJsonPath = info.infoJsonPath,
            infoFetchedAt = info.fetchedAtMillis,
            formatSizes = encodeFormatSizes(
                info.formats.mapNotNull { f -> f.sizeBytes(null)?.let { f.formatId to it } }.toMap(),
            ),
        )
        return manager.enqueue(entity)
    }

    override suspend fun pause(id: Long) = manager.pause(id)
    override suspend fun resume(id: Long) = manager.resume(id)
    override suspend fun cancel(id: Long) = manager.cancel(id)
    override suspend fun retry(id: Long) = manager.retry(id)

    override suspend fun remove(id: Long, deleteFile: Boolean): FileDeleteResult? {
        val entity = dao.get(id) ?: return null
        if (entity.status.isActive || entity.status == DownloadStatus.PAUSED) manager.discard(id)
        var result: FileDeleteResult? = null
        if (deleteFile && entity.fileUri != null) {
            result = storage.delete(entity.fileUri)
            if (result is FileDeleteResult.NeedsConsent || result is FileDeleteResult.Failed) {
                // keep the entry until the user confirms / so they can retry
                return result
            }
        }
        dao.delete(id)
        logger.i("DownloadRepo", "removed #$id (deleteFile=$deleteFile → $result)")
        return result
    }

    override suspend fun clearFinished() {
        dao.deleteByStatus(listOf(DownloadStatus.COMPLETED, DownloadStatus.FAILED, DownloadStatus.CANCELLED))
    }

    override suspend fun syncWithStorage() {
        dao.getByStatus(listOf(DownloadStatus.COMPLETED)).forEach { e ->
            val uri = e.fileUri ?: return@forEach
            val missing = !storage.exists(uri)
            if (missing != e.fileMissing) dao.setFileMissing(e.id, missing)
        }
    }
}
