package app.yoinks.android.downloader.manager

import app.yoinks.android.core.common.ApplicationScope
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.core.util.MimeTypes
import app.yoinks.android.data.local.DownloadDao
import app.yoinks.android.data.local.DownloadEntity
import app.yoinks.android.data.local.formatSizeMap
import app.yoinks.android.data.local.preset
import app.yoinks.android.data.local.toDomain
import app.yoinks.android.data.storage.MediaStorage
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadStatus.CANCELLED
import app.yoinks.android.domain.model.DownloadStatus.COMPLETED
import app.yoinks.android.domain.model.DownloadStatus.FAILED
import app.yoinks.android.domain.model.DownloadStatus.PAUSED
import app.yoinks.android.domain.model.DownloadStatus.PROCESSING
import app.yoinks.android.domain.model.DownloadStatus.QUEUED
import app.yoinks.android.domain.model.DownloadStatus.RUNNING
import app.yoinks.android.domain.model.DownloadStatus.WAITING_FOR_NETWORK
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.domain.model.ProcessingStage
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.downloader.engine.EngineDownloadSpec
import app.yoinks.android.downloader.engine.EngineEvent
import app.yoinks.android.downloader.engine.MediaEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Queue + runner for download tasks. Room is the source of truth for task
 * state (so it survives restarts); fast-changing progress lives in
 * [liveProgress] and is persisted every few seconds.
 *
 * Pause = stop the engine process but keep partial files; resume re-runs the
 * same request in the same work directory and yt-dlp continues from the
 * partial data when the protocol supports it (plain HTTP and fragmented
 * HLS/DASH do; live streams do not).
 */
@Singleton
class DownloadManager @Inject constructor(
    private val dao: DownloadDao,
    private val engine: MediaEngine,
    private val storage: MediaStorage,
    private val settings: SettingsRepository,
    private val network: NetworkMonitor,
    private val events: DownloadEvents,
    private val logger: AppLogger,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private enum class StopReason { PAUSE, CANCEL }

    private val _live = MutableStateFlow<Map<Long, LiveProgress>>(emptyMap())
    val liveProgress: StateFlow<Map<Long, LiveProgress>> = _live.asStateFlow()

    private val jobs = ConcurrentHashMap<Long, Job>()
    private val stopRequests = ConcurrentHashMap<Long, StopReason>()
    private val autoRetries = ConcurrentHashMap<Long, Int>()
    private val scheduleMutex = Mutex()
    private val started = AtomicBoolean(false)

    val runningCount: Int get() = jobs.size

    /** Recovers state after a restart and starts processing the queue. Idempotent. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            recoverInterrupted()
            schedule()
        }
        scope.launch {
            settings.settings.map { it.maxConcurrentDownloads }.distinctUntilChanged().drop(1).collect { schedule() }
        }
        scope.launch {
            network.isOnline.filter { it }.collect { requeueWaitingForNetwork() }
        }
    }

    private suspend fun recoverInterrupted() {
        val stale = dao.getByStatus(listOf(RUNNING, PROCESSING))
        stale.filter { !jobs.containsKey(it.id) }.forEach {
            logger.w(TAG, "task #${it.id} was interrupted by process death")
            dao.updateStatusWithError(it.id, PAUSED, ErrorType.INTERRUPTED, null)
        }
    }

    suspend fun enqueue(entity: DownloadEntity): Long {
        val id = dao.insert(entity.copy(status = QUEUED))
        logger.i(TAG, "queued #$id ${entity.optionLabel}")
        events.ensureForegroundService()
        schedule()
        return id
    }

    suspend fun pause(id: Long) {
        val job = jobs[id]
        if (job != null) {
            stopRequests[id] = StopReason.PAUSE
            job.cancelAndJoin()
        } else {
            val e = dao.get(id) ?: return
            if (e.status == QUEUED || e.status == WAITING_FOR_NETWORK) dao.updateStatusWithError(id, PAUSED, null, null)
        }
    }

    suspend fun resume(id: Long) {
        val e = dao.get(id) ?: return
        if (e.status != PAUSED && e.status != WAITING_FOR_NETWORK) return
        dao.updateStatusWithError(id, QUEUED, null, null)
        events.ensureForegroundService()
        schedule()
    }

    suspend fun cancel(id: Long) {
        val job = jobs[id]
        if (job != null) {
            stopRequests[id] = StopReason.CANCEL
            job.cancelAndJoin()
        } else {
            val e = dao.get(id) ?: return
            if (e.status != COMPLETED) {
                dao.updateStatusWithError(id, CANCELLED, ErrorType.CANCELLED, null)
                cleanup(id, e.infoJsonPath)
            }
        }
    }

    /** Manual retry: always re-extracts (cached stream URLs may have expired). */
    suspend fun retry(id: Long) {
        val e = dao.get(id) ?: return
        if (e.status != FAILED && e.status != CANCELLED && e.status != PAUSED) return
        autoRetries.remove(id)
        dao.update(
            e.copy(
                status = QUEUED, errorType = null, errorDetail = null,
                infoJsonPath = null, updatedAt = System.currentTimeMillis(),
            ),
        )
        e.infoJsonPath?.let { File(it).delete() }
        events.ensureForegroundService()
        schedule()
    }

    /** Stops a task (if running) and removes its scratch files. Used before deleting history. */
    suspend fun discard(id: Long) {
        jobs[id]?.let {
            stopRequests[id] = StopReason.CANCEL
            it.cancelAndJoin()
        }
        cleanup(id, dao.get(id)?.infoJsonPath)
    }

    /** Pauses everything, e.g. when the system ends our foreground-service time budget. */
    suspend fun pauseAll(reason: ErrorType?) {
        jobs.keys.toList().forEach { id ->
            stopRequests[id] = StopReason.PAUSE
            jobs[id]?.cancelAndJoin()
            if (reason != null) dao.get(id)?.let { dao.updateStatusWithError(id, PAUSED, reason, null) }
        }
        dao.getByStatus(listOf(QUEUED, WAITING_FOR_NETWORK)).forEach { dao.updateStatusWithError(it.id, PAUSED, reason, null) }
    }

    suspend fun schedule() = scheduleMutex.withLock {
        val max = settings.current().maxConcurrentDownloads
        val queued = dao.getByStatus(listOf(QUEUED))
        for (entity in queued) {
            if (jobs.size >= max) break
            if (jobs.containsKey(entity.id)) continue
            launchTask(entity)
        }
    }

    private suspend fun launchTask(entity: DownloadEntity) {
        val now = System.currentTimeMillis()
        val running = entity.copy(
            status = RUNNING, errorType = null, errorDetail = null,
            attempts = entity.attempts + 1, updatedAt = now,
        )
        dao.update(running)
        events.ensureForegroundService()
        val job = scope.launch(start = CoroutineStart.LAZY) { runTask(running) }
        jobs[entity.id] = job
        job.invokeOnCompletion {
            jobs.remove(entity.id)
            _live.update { it - entity.id }
            scope.launch { schedule() }
        }
        job.start()
    }

    private suspend fun runTask(entity: DownloadEntity) {
        val id = entity.id
        val workDir = storage.workDirFor(id)
        try {
            checkStorage(entity)
            val infoJson = entity.infoJsonPath?.takeIf {
                val fetched = entity.infoFetchedAt ?: 0
                System.currentTimeMillis() - fetched < INFO_JSON_MAX_AGE_MS && File(it).isFile
            }
            val spec = EngineDownloadSpec(
                taskId = id,
                url = entity.url,
                preset = entity.preset(),
                workDir = workDir,
                infoJsonPath = infoJson,
                knownFormatSizes = entity.formatSizeMap(),
            )

            var status = RUNNING
            var lastPersist = 0L
            var output: File? = null
            var last: LiveProgress? = null

            engine.download(spec).collect { event ->
                when (event) {
                    is EngineEvent.Progress -> {
                        if (status != RUNNING) {
                            status = RUNNING
                            dao.updateStatus(id, RUNNING)
                        }
                        val live = LiveProgress(
                            downloadedBytes = event.downloadedBytes,
                            totalBytes = event.totalBytes,
                            fraction = event.fraction,
                            speedBytesPerSec = event.speedBytesPerSec,
                            etaSeconds = event.etaSeconds,
                            part = event.part,
                            partCount = event.partCount,
                            stage = null,
                        )
                        last = live
                        _live.update { it + (id to live) }
                        val now = System.currentTimeMillis()
                        if (now - lastPersist > PERSIST_INTERVAL_MS) {
                            lastPersist = now
                            dao.updateProgress(id, event.downloadedBytes, event.totalBytes)
                        }
                    }
                    is EngineEvent.Processing -> {
                        if (status != PROCESSING) {
                            status = PROCESSING
                            dao.updateStatus(id, PROCESSING)
                        }
                        setStage(id, event.stage, last)
                    }
                    is EngineEvent.Completed -> output = event.file
                }
            }

            val file = output ?: throw AppException(ErrorType.EXTRACTION_FAILED, "No output file")
            dao.updateStatus(id, PROCESSING)
            setStage(id, ProcessingStage.SAVING, last)
            val mime = MimeTypes.forFileName(file.name)
            val saved = storage.publish(file, mime)

            val current = dao.get(id) ?: entity
            val done = current.copy(
                status = COMPLETED,
                errorType = null,
                errorDetail = null,
                fileUri = saved.uri,
                fileName = saved.displayName,
                fileLocation = saved.location,
                fileSize = saved.sizeBytes,
                mimeType = mime,
                fileMissing = false,
                downloadedBytes = saved.sizeBytes,
                totalBytes = saved.sizeBytes,
                completedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                infoJsonPath = null,
            )
            dao.update(done)
            autoRetries.remove(id)
            cleanup(id, entity.infoJsonPath)
            logger.i(TAG, "task #$id completed → ${saved.location}")
            events.onCompleted(done.toDomain())
        } catch (c: CancellationException) {
            withContext(NonCancellable) {
                when (stopRequests.remove(id)) {
                    StopReason.PAUSE -> {
                        _live.value[id]?.let { dao.updateProgress(id, it.downloadedBytes, it.totalBytes) }
                        dao.updateStatusWithError(id, PAUSED, null, null)
                        logger.i(TAG, "task #$id paused")
                    }
                    StopReason.CANCEL -> {
                        dao.updateStatusWithError(id, CANCELLED, ErrorType.CANCELLED, null)
                        cleanup(id, entity.infoJsonPath)
                        logger.i(TAG, "task #$id cancelled")
                    }
                    null -> dao.updateStatusWithError(id, PAUSED, ErrorType.INTERRUPTED, null)
                }
            }
            throw c
        } catch (e: AppException) {
            handleFailure(entity, e)
        } catch (t: Throwable) {
            logger.e(TAG, "task #$id crashed", t)
            handleFailure(entity, AppException(ErrorType.UNKNOWN, t.message?.take(200), t))
        }
    }

    private fun setStage(id: Long, stage: ProcessingStage, last: LiveProgress?) {
        val base = last ?: LiveProgress(0, null, null, null, null, 1, 1, null)
        _live.update { it + (id to base.copy(stage = stage, speedBytesPerSec = null, etaSeconds = null)) }
    }

    private suspend fun handleFailure(entity: DownloadEntity, e: AppException) {
        val id = entity.id
        logger.w(TAG, "task #$id failed: ${e.type} ${e.detail.orEmpty()}")
        if (e.type == ErrorType.NETWORK) {
            val attempt = (autoRetries[id] ?: 0) + 1
            autoRetries[id] = attempt
            if (attempt <= MAX_AUTO_RETRIES) {
                dao.updateStatusWithError(id, WAITING_FOR_NETWORK, ErrorType.NETWORK, e.detail)
                scope.launch {
                    if (network.isOnlineNow()) {
                        // Online but the request failed: back off, then try again.
                        delay(RETRY_BACKOFF_MS * attempt)
                        requeueIfWaiting(id)
                    } else {
                        // Offline: the network callback normally requeues. Also poll, since
                        // connectivity callbacks are not guaranteed on every device; give up after a while.
                        repeat((MAX_NETWORK_WAIT_MS / NETWORK_POLL_MS).toInt()) {
                            delay(NETWORK_POLL_MS)
                            if (dao.get(id)?.status != WAITING_FOR_NETWORK) return@launch
                            if (network.isOnlineNow()) { requeueIfWaiting(id); return@launch }
                        }
                        if (dao.get(id)?.status == WAITING_FOR_NETWORK) failTask(id, e)
                    }
                }
                return
            }
        }
        failTask(id, e)
    }

    private suspend fun failTask(id: Long, e: AppException) {
        dao.updateStatusWithError(id, FAILED, e.type, e.detail)
        autoRetries.remove(id)
        dao.get(id)?.let { events.onFailed(it.toDomain()) }
    }

    private suspend fun requeueIfWaiting(id: Long) {
        val e = dao.get(id) ?: return
        if (e.status == WAITING_FOR_NETWORK) {
            dao.updateStatusWithError(id, QUEUED, null, null)
            schedule()
        }
    }

    private suspend fun requeueWaitingForNetwork() {
        val waiting = dao.getByStatus(listOf(WAITING_FOR_NETWORK))
        if (waiting.isEmpty()) return
        logger.i(TAG, "network is back: requeueing ${waiting.size} task(s)")
        waiting.forEach { dao.updateStatusWithError(it.id, QUEUED, null, null) }
        schedule()
    }

    private fun checkStorage(entity: DownloadEntity) {
        if (!storage.canWrite()) {
            throw AppException(ErrorType.STORAGE_WRITE_FAILED, "Storage permission is required on this Android version")
        }
        val estimate = entity.estimatedBytes ?: return
        // Peak usage: downloaded parts/merged file in app storage + the copy in Downloads.
        val needed = (estimate * 2.1).toLong() + SAFETY_MARGIN_BYTES
        val free = minOf(storage.workFreeBytes(), storage.sharedFreeBytes())
        if (free < needed) {
            throw AppException(ErrorType.INSUFFICIENT_STORAGE, "Needs about ${needed / 1_048_576} MB, ${free / 1_048_576} MB free")
        }
    }

    private fun cleanup(id: Long, infoJsonPath: String?) {
        storage.workDirFor(id).deleteRecursively()
        infoJsonPath?.let { File(it).delete() }
    }

    companion object {
        private const val TAG = "DownloadManager"
        private const val PERSIST_INTERVAL_MS = 2_000L
        private const val INFO_JSON_MAX_AGE_MS = 30 * 60 * 1000L
        const val MAX_AUTO_RETRIES = 3
        private const val RETRY_BACKOFF_MS = 5_000L
        private const val MAX_NETWORK_WAIT_MS = 15 * 60 * 1000L
        private const val SAFETY_MARGIN_BYTES = 50L * 1024 * 1024

        const val NETWORK_POLL_MS = 5_000L
        val ACTIVE_STATUSES: List<DownloadStatus> = listOf(QUEUED, RUNNING, PROCESSING, WAITING_FOR_NETWORK)
    }
}
