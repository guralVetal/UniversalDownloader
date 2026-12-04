package app.yoinks.android.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.data.local.AppDatabase
import app.yoinks.android.data.local.DownloadDao
import app.yoinks.android.data.local.DownloadEntity
import app.yoinks.android.data.repository.DownloadRepositoryImpl
import app.yoinks.android.data.storage.MediaStorage
import app.yoinks.android.data.storage.SavedMedia
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.model.DetectedSource
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.MediaFormat
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.MediaKind
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.repository.FileDeleteResult
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.downloader.engine.EngineDownloadSpec
import app.yoinks.android.downloader.engine.EngineEvent
import app.yoinks.android.downloader.engine.MediaEngine
import app.yoinks.android.downloader.manager.DownloadEvents
import app.yoinks.android.downloader.manager.DownloadManager
import app.yoinks.android.downloader.manager.NetworkMonitor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DownloadManagerTest {

    @get:Rule val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var dao: DownloadDao
    private lateinit var engine: FakeEngine
    private lateinit var storage: FakeStorage
    private lateinit var settings: FakeSettings
    private lateinit var network: FakeNetwork
    private lateinit var events: FakeEvents
    private lateinit var logger: AppLogger

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .build()
        dao = db.downloadDao()
        engine = FakeEngine()
        storage = FakeStorage(tmp.newFolder("work"), tmp.newFolder("Download"))
        settings = FakeSettings()
        network = FakeNetwork()
        events = FakeEvents()
        logger = AppLogger(context)
    }

    @After fun tearDown() {
        realScopes.forEach { it.cancel() }
        db.close()
    }

    private val scopeErrors = java.util.concurrent.CopyOnWriteArrayList<Throwable>()

    private val realScopes = mutableListOf<kotlinx.coroutines.CoroutineScope>()

    private fun TestScope.manager(realTime: Boolean = false): DownloadManager {
        if (realTime) {
            // Real dispatcher: delays (e.g. the "give up waiting for network" timer) run in real time.
            val scope = kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default +
                    kotlinx.coroutines.CoroutineExceptionHandler { _, t -> scopeErrors += t },
            ).also { realScopes += it }
            return DownloadManager(dao, engine, storage, settings, network, events, logger, scope).also { it.start() }
        }
        val scope = kotlinx.coroutines.CoroutineScope(
            backgroundScope.coroutineContext + kotlinx.coroutines.SupervisorJob(backgroundScope.coroutineContext[kotlinx.coroutines.Job]) +
                kotlinx.coroutines.CoroutineExceptionHandler { _, t -> scopeErrors += t },
        )
        return DownloadManager(dao, engine, storage, settings, network, events, logger, scope).also { it.start() }
    }

    private fun entity(title: String = "Clip", estimated: Long? = 1000) = DownloadEntity(
        url = "https://www.youtube.com/watch?v=$title",
        title = title,
        thumbnailUrl = null,
        platform = Platform.YOUTUBE,
        host = "youtube.com",
        uploader = null,
        durationSeconds = 10.0,
        kind = MediaKind.VIDEO,
        videoHeight = 720,
        container = VideoContainer.MP4,
        audioQuality = null,
        optionLabel = "720p · MP4",
        status = DownloadStatus.QUEUED,
        estimatedBytes = estimated,
        createdAt = System.nanoTime(),
        updatedAt = 0,
        infoJsonPath = null,
    )


    /**
     * Room completes DAO calls on its own threads, so virtual-time helpers alone
     * return too early. Pump the test scheduler until the task reaches [status].
     */
    private suspend fun TestScope.awaitStatus(id: Long, status: DownloadStatus, skipDelays: Boolean = true): DownloadEntity {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            if (skipDelays) advanceUntilIdle() else runCurrent()
            val e = dao.get(id)
            if (e?.status == status) {
                if (skipDelays) advanceUntilIdle() else runCurrent()
                return dao.get(id)!!
            }
            if (System.currentTimeMillis() > deadline) throw AssertionError("task $id stuck in ${e?.status}, expected $status; errors=${scopeErrors.map { it.stackTraceToString().take(1500) }}")
            Thread.sleep(5)
        }
    }

    private suspend fun TestScope.settle() {
        repeat(20) { advanceUntilIdle(); Thread.sleep(5) }
    }

    @Test fun `queued download completes and is saved to Downloads`() = runTest(dispatcher) {
        val m = manager()
        val id = m.enqueue(entity())
        val done = awaitStatus(id, DownloadStatus.COMPLETED)
        settle()
        assertEquals(DownloadStatus.COMPLETED, done.status)
        assertEquals("Download/Clip.mp4", done.fileLocation)
        assertEquals("video/mp4", done.mimeType)
        assertEquals(4L, done.fileSize)
        assertNotNull(done.completedAt)
        assertTrue(File(storage.downloads, "Clip.mp4").exists())
        assertFalse("work dir cleaned up", storage.workDirFor(id).exists())
        assertEquals(listOf(id), events.completed.map { it.id })
        assertTrue(events.serviceStarts > 0)
    }

    @Test fun `respects the concurrency limit`() = runTest(dispatcher) {
        settings.state.value = AppSettings(maxConcurrentDownloads = 1)
        val gate = CompletableDeferred<Unit>()
        engine.behavior = { spec -> gate.await(); completeWith(spec) }
        val m = manager()
        val a = m.enqueue(entity("A"))
        val b = m.enqueue(entity("B"))
        awaitStatus(a, DownloadStatus.RUNNING)
        settle()
        assertEquals(DownloadStatus.QUEUED, dao.get(b)!!.status)
        assertEquals(1, engine.calls.size)

        gate.complete(Unit)
        awaitStatus(a, DownloadStatus.COMPLETED)
        awaitStatus(b, DownloadStatus.COMPLETED)
    }

    @Test fun `pause keeps partial data and resume continues in the same work dir`() = runTest(dispatcher) {
        var firstRun = true
        engine.behavior = { spec ->
            if (firstRun) {
                firstRun = false
                spec.workDir.mkdirs()
                File(spec.workDir, "Clip.mp4.part").writeText("pa")
                emit(EngineEvent.Progress(2, 4, 0.5f, 1.0, 2, 1, 1))
                awaitCancellation()
            } else {
                assertTrue("partial file survives pause", File(spec.workDir, "Clip.mp4.part").exists())
                completeWith(spec)
            }
        }
        val m = manager()
        val id = m.enqueue(entity())
        awaitStatus(id, DownloadStatus.RUNNING)
        settle()
        assertEquals(0.5f, m.liveProgress.value[id]?.fraction)

        m.pause(id)
        val paused = awaitStatus(id, DownloadStatus.PAUSED)
        assertEquals(2L, paused.downloadedBytes)

        m.resume(id)
        awaitStatus(id, DownloadStatus.COMPLETED)
        assertEquals(2, engine.calls.size)
        assertEquals(engine.calls[0].workDir, engine.calls[1].workDir)
    }

    @Test fun `cancel stops the task and deletes partial files`() = runTest(dispatcher) {
        engine.behavior = { spec ->
            spec.workDir.mkdirs()
            File(spec.workDir, "x.part").writeText("p")
            awaitCancellation()
        }
        val m = manager()
        val id = m.enqueue(entity())
        awaitStatus(id, DownloadStatus.RUNNING)
        settle()
        m.cancel(id)
        val e = awaitStatus(id, DownloadStatus.CANCELLED)
        assertEquals(ErrorType.CANCELLED, e.errorType)
        assertFalse(storage.workDirFor(id).exists())
        assertTrue(events.completed.isEmpty())
    }

    @Test fun `classified failure is stored and retry re-extracts`() = runTest(dispatcher) {
        var fail = true
        engine.behavior = { spec ->
            if (fail) throw AppException(ErrorType.UNAVAILABLE, "Video unavailable")
            completeWith(spec)
        }
        val m = manager()
        val infoJson = tmp.newFile("info.json").apply { writeText("{}") }
        val id = m.enqueue(entity().copy(infoJsonPath = infoJson.absolutePath, infoFetchedAt = System.currentTimeMillis()))
        val failed = awaitStatus(id, DownloadStatus.FAILED)
        settle()
        assertEquals(ErrorType.UNAVAILABLE, failed.errorType)
        assertEquals("Video unavailable", failed.errorDetail)
        // the event follows the status write after a Room read on Room's own executor
        repeat(100) { if (events.failed.isEmpty()) { settle(); Thread.sleep(20) } }
        assertEquals(1, events.failed.size)
        assertEquals(infoJson.absolutePath, engine.calls[0].infoJsonPath)

        fail = false
        m.retry(id)
        val retried = awaitStatus(id, DownloadStatus.COMPLETED)
        assertNull(retried.errorType)
        assertNull("manual retry must not reuse possibly expired stream URLs", engine.calls[1].infoJsonPath)
        assertEquals(2, retried.attempts)
    }

    @Test fun `network loss waits for connectivity then resumes`() = runTest(dispatcher) {
        var calls = 0
        engine.behavior = { spec ->
            calls++
            if (calls == 1) {
                network.online.value = false
                throw AppException(ErrorType.NETWORK, "timed out")
            }
            completeWith(spec)
        }
        val m = manager(realTime = true)
        val id = m.enqueue(entity())
        awaitStatus(id, DownloadStatus.WAITING_FOR_NETWORK, skipDelays = false)

        network.online.value = true
        awaitStatus(id, DownloadStatus.COMPLETED, skipDelays = false)
        assertEquals(2, calls)
    }

    @Test fun `network failures give up after the retry budget`() = runTest(dispatcher) {
        engine.behavior = { throw AppException(ErrorType.NETWORK, "Connection reset") }
        val m = manager()
        val id = m.enqueue(entity())
        val e = awaitStatus(id, DownloadStatus.FAILED)
        assertEquals(ErrorType.NETWORK, e.errorType)
        assertEquals(DownloadManager.MAX_AUTO_RETRIES + 1, engine.calls.size)
    }

    @Test fun `tasks running when the process died are marked interrupted`() = runTest(dispatcher) {
        val id = dao.insert(entity().copy(status = DownloadStatus.RUNNING))
        manager()
        val e = awaitStatus(id, DownloadStatus.PAUSED)
        assertEquals(ErrorType.INTERRUPTED, e.errorType)
        assertTrue(engine.calls.isEmpty())
    }

    @Test fun `queued tasks from a previous session start on launch`() = runTest(dispatcher) {
        val id = dao.insert(entity())
        manager()
        awaitStatus(id, DownloadStatus.COMPLETED)
    }

    @Test fun `insufficient storage fails before downloading`() = runTest(dispatcher) {
        storage.free = 10_000_000
        val m = manager()
        val id = m.enqueue(entity(estimated = 500_000_000))
        assertEquals(ErrorType.INSUFFICIENT_STORAGE, awaitStatus(id, DownloadStatus.FAILED).errorType)
        assertTrue(engine.calls.isEmpty())
    }

    @Test fun `history repository enqueues, deletes files and syncs`() = runTest(dispatcher) {
        val m = manager()
        val repo = DownloadRepositoryImpl(dao, m, storage, logger)
        val info = MediaInfo(
            id = "x", originalUrl = "https://youtu.be/x", webpageUrl = "https://www.youtube.com/watch?v=x",
            title = "Clip", uploader = "me", durationSeconds = 5.0, thumbnailUrl = null, extractor = "Youtube",
            source = DetectedSource(Platform.YOUTUBE, "youtube.com"), isLive = false,
            formats = listOf(MediaFormat("137", "mp4", "avc1", "none", 1920, 1080, 30.0, 1000.0, null, 5000, null, "https", null)),
        )
        val id = repo.enqueue(info, DownloadPreset.Video(1080, VideoContainer.MP4), "1080p · MP4", 5000)
        awaitStatus(id, DownloadStatus.COMPLETED)
        settle()
        val task = repo.tasks.first().single()
        assertEquals(id, task.id)
        assertEquals(DownloadStatus.COMPLETED, task.status)
        assertEquals("https://www.youtube.com/watch?v=x", task.url)
        assertEquals(DownloadPreset.Video(1080, VideoContainer.MP4), task.preset)

        // File deleted outside the app → marked missing
        File(storage.downloads, "Clip.mp4").delete()
        repo.syncWithStorage()
        assertTrue(dao.get(id)!!.fileMissing)

        // Second download, then delete with file
        val id2 = repo.enqueue(info.copy(title = "Other", webpageUrl = "https://www.youtube.com/watch?v=Other"), DownloadPreset.Video(1080, VideoContainer.MP4), "1080p", 5000)
        awaitStatus(id2, DownloadStatus.COMPLETED)
        settle()
        assertTrue(File(storage.downloads, "Other.mp4").exists())
        assertEquals(FileDeleteResult.Deleted, repo.remove(id2, deleteFile = true))
        assertFalse(File(storage.downloads, "Other.mp4").exists())
        assertNull(dao.get(id2))

        repo.clearFinished()
        assertTrue(repo.tasks.first().isEmpty())
    }

    // ---- fakes ---------------------------------------------------------------------------------

    private suspend fun FlowCollector<EngineEvent>.completeWith(spec: EngineDownloadSpec) {
        emit(EngineEvent.Progress(4, 4, 1f, null, null, 1, 1))
        emit(EngineEvent.Processing(app.yoinks.android.domain.model.ProcessingStage.MERGING))
        spec.workDir.mkdirs()
        val title = spec.url.substringAfter("v=")
        val name = if (title == "x" || title.isBlank()) "file" else title
        val f = File(spec.workDir, "$name.mp4").apply { writeText("data") }
        emit(EngineEvent.Completed(f))
    }

    private inner class FakeEngine : MediaEngine {
        val calls = mutableListOf<EngineDownloadSpec>()
        var behavior: suspend FlowCollector<EngineEvent>.(EngineDownloadSpec) -> Unit = { completeWith(it) }
        override val state: StateFlow<EngineState> = MutableStateFlow(EngineState.Ready("test"))
        override suspend fun ensureReady() = Unit
        override suspend fun fetchInfo(url: String): MediaInfo = error("not used")
        override fun download(spec: EngineDownloadSpec): Flow<EngineEvent> = flow {
            calls += spec
            behavior(spec)
        }
        override suspend fun versions(refresh: Boolean) = EngineVersions("test", null, null, null)
        override suspend fun update() = EngineUpdateResult.AlreadyUpToDate("test")
    }

    private class FakeStorage(private val work: File, val downloads: File) : MediaStorage {
        var free = Long.MAX_VALUE
        override fun canWrite() = true
        override suspend fun publish(file: File, mimeType: String): SavedMedia {
            // name the published file after the task title the fake engine wrote
            val target = File(downloads, file.name.let { if (it.startsWith("file")) "Clip.mp4" else it })
            file.copyTo(target, overwrite = true)
            return SavedMedia(target.toURI().toString(), target.name, "Download/${target.name}", target.length())
        }
        override suspend fun exists(uri: String) = File(java.net.URI(uri)).exists()
        override suspend fun delete(uri: String): FileDeleteResult =
            if (File(java.net.URI(uri)).delete()) FileDeleteResult.Deleted else FileDeleteResult.AlreadyGone
        override fun workFreeBytes() = free
        override fun sharedFreeBytes() = free
        override fun workDirFor(taskId: Long) = File(work, taskId.toString())
    }

    private class FakeSettings : SettingsRepository {
        val state = MutableStateFlow(AppSettings())
        override val settings: Flow<AppSettings> = state
        override suspend fun current() = state.value
        override suspend fun update(transform: (AppSettings) -> AppSettings) { state.value = transform(state.value) }
    }

    private class FakeNetwork : NetworkMonitor {
        val online = MutableStateFlow(true)
        override val isOnline: Flow<Boolean> = online
        override fun isOnlineNow() = online.value
    }

    private class FakeEvents : DownloadEvents {
        var serviceStarts = 0
        val completed = mutableListOf<DownloadTask>()
        val failed = mutableListOf<DownloadTask>()
        override fun ensureForegroundService() { serviceStarts++ }
        override suspend fun onCompleted(task: DownloadTask) { completed += task }
        override suspend fun onFailed(task: DownloadTask) { failed += task }
    }
}
