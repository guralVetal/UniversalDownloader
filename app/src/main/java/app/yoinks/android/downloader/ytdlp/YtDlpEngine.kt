package app.yoinks.android.downloader.ytdlp

import android.content.Context
import app.yoinks.android.core.common.IoDispatcher
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.core.logging.Redactor
import app.yoinks.android.core.util.UrlParser
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.ProcessingStage
import app.yoinks.android.downloader.engine.EngineDownloadSpec
import app.yoinks.android.downloader.engine.EngineEvent
import app.yoinks.android.downloader.engine.MediaEngine
import app.yoinks.android.downloader.engine.ProcessReaper
import app.yoinks.android.downloader.ffmpeg.FfmpegRuntime
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [MediaEngine] backed by youtubedl-android: an embedded CPython runtime that
 * runs the official yt-dlp zipapp, plus Termux-built FFmpeg and QuickJS
 * (for YouTube's JS challenges). No root, no server.
 */
@Singleton
class YtDlpEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val ffmpeg: FfmpegRuntime,
    private val logger: AppLogger,
) : MediaEngine {

    private val _state = MutableStateFlow<EngineState>(EngineState.NotInitialized)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val lifecycleLock = Mutex()

    /**
     * The update rewrites the yt-dlp zipapp in place; a Python process reading it at
     * that moment fails with ZipImportError. Every run passes through [updateGate]
     * and is counted in [activeRuns]; an update holds the gate (no new runs start)
     * and waits until the active runs have finished.
     */
    private val updateGate = Mutex()
    private val activeRuns = java.util.concurrent.atomic.AtomicInteger(0)
    private val runningDownloads = AtomicInteger(0)
    @Volatile private var cachedVersions: EngineVersions? = null

    private val infoDir: File get() = File(context.cacheDir, "info").apply { mkdirs() }
    private val ytDlpCacheDir: File get() = File(context.cacheDir, "yt-dlp-cache").apply { mkdirs() }

    override suspend fun ensureReady() {
        if (_state.value is EngineState.Ready) return
        lifecycleLock.withLock {
            if (_state.value is EngineState.Ready) return
            _state.value = EngineState.Initializing
            try {
                withContext(io) {
                    YoutubeDL.init(context)
                    FFmpeg.init(context)
                    ffmpeg.applyLibraryOverrides()
                }
                val version = readYtDlpVersion()
                logger.i(TAG, "engine ready, yt-dlp $version")
                _state.value = EngineState.Ready(version)
            } catch (e: Exception) {
                logger.e(TAG, "engine init failed", e)
                _state.value = EngineState.Failed(ErrorType.ENGINE_NOT_READY, e.message)
                throw AppException(ErrorType.ENGINE_NOT_READY, e.message, e)
            }
        }
    }

    /** Waits while an update swaps the yt-dlp files. */
    private suspend fun awaitUsable() {
        ensureReady()
        state.first { it is EngineState.Ready }
    }

    override suspend fun fetchInfo(url: String): MediaInfo {
        val normalized = UrlParser.extract(url) ?: throw AppException(ErrorType.INVALID_URL)
        awaitUsable()
        val request = YoutubeDLRequest(normalized)
        request.addCommands(YtDlpCommandBuilder.infoArgs())
        // must be an "option" (not a raw command) or the library appends --no-cache-dir
        request.addOption("--cache-dir", ytDlpCacheDir.absolutePath)

        logger.i(TAG, "fetching info for ${Redactor.redact(normalized)}")
        val processId = "info-${UUID.randomUUID()}"
        val response = runCancellable(processId, null) {
            YoutubeDL.execute(request, processId, null)
        }
        val parsed = withContext(io) { YtDlpInfoParser.parse(response.out, normalized) }
        val file = File(infoDir, "${UUID.randomUUID()}.json")
        withContext(io) { file.writeText(parsed.itemJson) }
        logger.i(TAG, "info ok: ${parsed.info.extractor}, ${parsed.info.formats.size} formats")
        return parsed.info.copy(infoJsonPath = file.absolutePath)
    }

    override fun download(spec: EngineDownloadSpec): Flow<EngineEvent> = callbackFlow {
        awaitUsable()
        spec.workDir.mkdirs()
        File(spec.workDir, YtDlpCommandBuilder.RESULT_FILE_NAME).delete()

        val useInfoJson = spec.infoJsonPath?.takeIf { File(it).isFile }
        val request = if (useInfoJson != null) YoutubeDLRequest(emptyList<String>()) else YoutubeDLRequest(spec.url)
        request.addCommands(YtDlpCommandBuilder.downloadArgs(spec.preset, spec.workDir, useInfoJson))
        // must be an "option" (not a raw command) or the library appends --no-cache-dir
        request.addOption("--cache-dir", ytDlpCacheDir.absolutePath)

        val tracker = ProgressTracker(spec.knownFormatSizes)
        var lastStage: ProcessingStage? = null
        val processId = "task-${spec.taskId}-${UUID.randomUUID()}"
        logger.i(TAG, "download #${spec.taskId} start (${spec.preset}), infoJson=${useInfoJson != null}")

        val callback: (Float, Long, String) -> Unit = { _, _, line ->
            when (val parsed = YtDlpOutputParser.parse(line)) {
                is YtDlpOutputParser.Line.Progress -> {
                    lastStage = null
                    trySend(tracker.onProgress(parsed))
                }
                is YtDlpOutputParser.Line.FormatsSelected -> tracker.onFormatsSelected(parsed.formatIds)
                is YtDlpOutputParser.Line.Destination -> tracker.onDestination()
                is YtDlpOutputParser.Line.PostProcessing -> if (parsed.stage != lastStage) {
                    lastStage = parsed.stage
                    // stage changes are rare and must not be dropped; this runs on the reader thread
                    trySendBlocking(EngineEvent.Processing(parsed.stage))
                }
                else -> Unit
            }
        }

        val job = launch(io) {
            runningDownloads.incrementAndGet()
            try {
                runCancellable(processId, spec.workDir.absolutePath) {
                    YoutubeDL.execute(request, processId, callback)
                }
                val file = resolveOutputFile(spec.workDir)
                    ?: throw AppException(ErrorType.EXTRACTION_FAILED, "yt-dlp finished without producing a file")
                logger.i(TAG, "download #${spec.taskId} finished: ${file.name} (${file.length()} B)")
                send(EngineEvent.Completed(file))
                close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                close(e)
            } finally {
                runningDownloads.decrementAndGet()
            }
        }
        awaitClose { job.cancel() }
    }.flowOn(io)

    /**
     * Runs a blocking youtubedl-android call so that coroutine cancellation
     * kills the process tree, and maps failures to [AppException].
     */
    private suspend fun <T> runCancellable(
        processId: String,
        processMarker: String?,
        gated: Boolean = true,
        block: () -> T,
    ): T {
        if (!gated) return runCancellableUngated(processId, processMarker, block)
        updateGate.withLock { activeRuns.incrementAndGet() }
        try {
            return runCancellableUngated(processId, processMarker, block)
        } finally {
            activeRuns.decrementAndGet()
        }
    }

    private suspend fun <T> runCancellableUngated(processId: String, processMarker: String?, block: () -> T): T = coroutineScope {
        val call = async(io) {
            try {
                block()
            } catch (e: YoutubeDL.CanceledException) {
                throw CancellationException("cancelled")
            } catch (e: YoutubeDLException) {
                val message = e.message.orEmpty()
                logger.w(TAG, "yt-dlp failed: ${YtDlpErrorClassifier.lastErrorLine(message) ?: message.takeLast(500)}")
                throw YtDlpErrorClassifier.classify(message)
            } catch (e: InterruptedException) {
                throw CancellationException("interrupted")
            }
        }
        try {
            call.await()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                // The process may not be registered yet; keep trying until the call returns.
                while (!call.isCompleted) {
                    YoutubeDL.destroyProcessById(processId)
                    processMarker?.let { ProcessReaper.killProcessesMentioning(it) }
                    delay(200)
                }
                processMarker?.let { ProcessReaper.killProcessesMentioning(it) }
            }
            throw e
        }
    }

    private fun resolveOutputFile(workDir: File): File? {
        val result = File(workDir, YtDlpCommandBuilder.RESULT_FILE_NAME)
        val fromPrint = result.takeIf { it.isFile }?.readLines()?.map { it.trim() }?.lastOrNull { it.isNotEmpty() }
            ?.let(::File)?.takeIf { it.isFile }
        if (fromPrint != null) return fromPrint
        // Fallback: the single finished media file left in the work dir.
        return workDir.listFiles()
            ?.filter { it.isFile && !it.name.startsWith('.') && !isPartial(it.name) }
            ?.maxByOrNull { it.length() }
    }

    private fun isPartial(name: String) = name.endsWith(".part") || name.endsWith(".ytdl") ||
        name.contains(".part-Frag") || name.endsWith(".temp") || name.endsWith(".json") ||
        name.endsWith(".jpg") || name.endsWith(".webp") || name.endsWith(".png")

    override suspend fun versions(refresh: Boolean): EngineVersions {
        cachedVersions?.takeIf { !refresh }?.let { return it }
        awaitUsable()
        val ytDlp = readYtDlpVersion()
        val ffmpegVersion = ffmpeg.version()
        val python = runCatching {
            withContext(io) { File(context.noBackupFilesDir, "youtubedl-android/packages/python/usr/lib").list()
                ?.firstOrNull { it.matches(Regex("""python3\.\d+""")) }?.removePrefix("python") }
        }.getOrNull()
        val extractors = runCatching { countExtractors() }.onFailure { logger.w(TAG, "extractor count failed", it) }.getOrNull()
        val result = EngineVersions(ytDlp, ffmpegVersion, python, extractors)
        // An update may have finished while this ran; never cache a stale snapshot.
        val current = (state.value as? EngineState.Ready)?.ytDlpVersion
        if (ytDlp != null && ytDlp == current && extractors != null) cachedVersions = result
        return result
    }

    private suspend fun readYtDlpVersion(gated: Boolean = true): String? = runCatching {
        val id = "version-${UUID.randomUUID()}"
        val response = runCancellable(id, null, gated) { YoutubeDL.execute(YoutubeDLRequest(emptyList<String>()).addOption("--version"), id, null) }
        response.out.trim().lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
    }.onFailure { logger.w(TAG, "could not read yt-dlp version", it) }.getOrNull()

    /** Number of extractors in the *installed* yt-dlp, so the UI never overstates support. */
    private suspend fun countExtractors(): Int {
        val id = "extractors-${UUID.randomUUID()}"
        val response = runCancellable(id, null) {
            YoutubeDL.execute(YoutubeDLRequest(emptyList<String>()).addOption("--list-extractors"), id, null)
        }
        return response.out.lineSequence().count { it.isNotBlank() && !it.contains("(CURRENTLY BROKEN)") }
    }

    override suspend fun update(): EngineUpdateResult {
        ensureReady()
        if (runningDownloads.get() > 0) return EngineUpdateResult.SkippedDownloadsActive
        return lifecycleLock.withLock { updateGate.withLock {
            // No new yt-dlp runs can start now; let the running ones (info fetches,
            // version checks) finish. Downloads were excluded above.
            val waitUntil = System.nanoTime() + UPDATE_WAIT_NS
            while (activeRuns.get() > 0) {
                if (System.nanoTime() > waitUntil || runningDownloads.get() > 0) {
                    return@withLock EngineUpdateResult.SkippedDownloadsActive
                }
                delay(200)
            }
            val before = (state.value as? EngineState.Ready)?.ytDlpVersion
            _state.value = EngineState.Updating(before)
            try {
                val status = withContext(io) { YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE) }
                val after = readYtDlpVersion(gated = false)
                cachedVersions = null
                logger.i(TAG, "yt-dlp update: $status ($before -> $after)")
                _state.value = EngineState.Ready(after)
                if (status == YoutubeDL.UpdateStatus.DONE && after != before) EngineUpdateResult.Updated(after)
                else EngineUpdateResult.AlreadyUpToDate(after)
            } catch (e: Exception) {
                logger.e(TAG, "yt-dlp update failed", e)
                _state.value = EngineState.Ready(before)
                throw AppException(ErrorType.ENGINE_UPDATE_FAILED, e.message?.take(200), e)
            }
        } }
    }

    private companion object {
        const val TAG = "YtDlpEngine"
        const val UPDATE_WAIT_NS = 120_000_000_000L // 2 min
    }
}
