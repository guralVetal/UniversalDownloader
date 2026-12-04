package app.yoinks.android

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.yoinks.android.data.local.DownloadDao
import app.yoinks.android.data.local.DownloadEntity
import app.yoinks.android.data.storage.MediaStorage
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.usecase.FormatOptionsBuilder
import app.yoinks.android.downloader.engine.MediaEngine
import app.yoinks.android.downloader.manager.DownloadManager
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/**
 * Runs the real yt-dlp + FFmpeg engine against public content on a device or
 * emulator with internet access. Sites change constantly: where a site can
 * legitimately refuse anonymous access (Instagram, TikTok, Threads) the test
 * accepts either a successful extraction or a correctly *classified* refusal,
 * and logs which one happened (tag "YoinksIT").
 *
 * Content used: YouTube "TEST VIDEO" (C0DPdy98e4c), "Me at the zoo"
 * (jNQXAC9IVRw), Big Buck Bunny (Blender Foundation, CC-BY, metadata only),
 * NASA posts on X (US government work), yt-dlp's own extractor test URLs.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class EngineIntegrationTest {

    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var engine: MediaEngine
    @Inject lateinit var downloads: DownloadRepository
    @Inject lateinit var manager: DownloadManager
    @Inject lateinit var dao: DownloadDao
    @Inject lateinit var storage: MediaStorage

    private val created = mutableListOf<Long>()

    @Before fun setUp() = runBlocking {
        hilt.inject()
        setNetwork(true)
        withTimeout(180_000) { engine.ensureReady() }
        manager.start()
    }

    @After fun tearDown() = runBlocking {
        setNetwork(true)
        created.forEach { runCatching { downloads.remove(it, deleteFile = true) } }
    }

    // 1. YouTube video with multiple resolutions
    @Test fun youtubeMultipleResolutions(): Unit = runBlocking {
        val info = youtube("https://www.youtube.com/watch?v=aqz-KE-bpKQ")
        assertEquals(Platform.YOUTUBE, info.source.platform)
        val resolutions = FormatOptionsBuilder.build(info, VideoContainer.MP4).video.mapNotNull { it.resolution }
        log("youtube resolutions: $resolutions")
        assertTrue(resolutions.containsAll(listOf(2160, 1440, 1080, 720, 480, 360)))
        assertEquals(resolutions.sortedDescending(), resolutions)
    }

    // 2. YouTube Shorts URL form
    @Test fun youtubeShorts(): Unit = runBlocking {
        val info = youtube("https://www.youtube.com/shorts/jNQXAC9IVRw")
        assertEquals(Platform.YOUTUBE_SHORTS, info.source.platform)
        assertEquals("jNQXAC9IVRw", info.id)
        assertTrue(info.formats.isNotEmpty())
    }

    // 3. Instagram Reel
    @Test fun instagramReel(): Unit = runBlocking {
        val outcome = infoOrError("https://www.instagram.com/reel/Chunk8-jurw/")
        acceptSuccessOr(outcome, ErrorType.AUTH_REQUIRED, ErrorType.RATE_LIMITED, ErrorType.PRIVATE, ErrorType.GEO_RESTRICTED)
        (outcome as? Result.Ok)?.let { assertEquals(Platform.INSTAGRAM_REELS, it.info.source.platform) }
    }

    // 4. TikTok video
    @Test fun tiktokVideo(): Unit = runBlocking {
        val url = "https://www.tiktok.com/@scout2015/video/6718335390845095173"
        // TikTok intermittently serves anonymous clients a page without video data; one retry.
        val outcome = infoOrError(url).let { if (it is Result.Err && it.type == ErrorType.EXTRACTION_FAILED) infoOrError(url) else it }
        acceptSuccessOr(outcome, ErrorType.GEO_RESTRICTED, ErrorType.RATE_LIMITED, ErrorType.AUTH_REQUIRED, ErrorType.EXTRACTION_FAILED)
        (outcome as? Result.Ok)?.let {
            val options = FormatOptionsBuilder.build(it.info, VideoContainer.MP4).video
            // vertical video labelled by its short side
            assertTrue(options.all { o -> (o.resolution ?: 0) <= (o.height ?: 0) })
        }
    }

    // 5. X/Twitter video: extract and download end-to-end
    @Test fun xVideoDownload(): Unit = runBlocking {
        val info = engine.fetchInfo("https://x.com/NASA/status/2085101081260904717")
        assertEquals(Platform.X, info.source.platform)
        val option = FormatOptionsBuilder.build(info, VideoContainer.MP4).video.first { it.resolution == 360 }
        val task = downloadAndWait(info, DownloadPreset.Video(option.height, VideoContainer.MP4), option.estimatedBytes)
        assertEquals("video/mp4", task.mimeType)
        assertMedia(task, expectVideoHeight = 360, expectAudio = true)
    }

    // 6. Threads: no dedicated extractor in current yt-dlp; must fail cleanly or succeed
    @Test fun threadsPost(): Unit = runBlocking {
        val outcome = infoOrError("https://www.threads.net/@zuck/post/C3cSs3ksB4W")
        acceptSuccessOr(outcome, ErrorType.UNSUPPORTED_SITE, ErrorType.AUTH_REQUIRED, ErrorType.UNAVAILABLE)
    }

    // 7. MP3 extraction with metadata + cover art
    @Test fun mp3Extraction(): Unit = runBlocking {
        val info = engine.fetchInfo("https://x.com/NASA/status/2041690396586090592")
        val task = downloadAndWait(info, DownloadPreset.Audio(AudioQuality.K128), null)
        assertEquals("audio/mpeg", task.mimeType)
        assertTrue(task.fileName!!.endsWith(".mp3"))
        val bytes = readHead(task.fileUri!!, 512 * 1024)
        assertEquals("ID3", String(bytes, 0, 3))
        assertTrue("title tag embedded", String(bytes, Charsets.ISO_8859_1).contains("TIT2"))
        assertTrue("cover art embedded", String(bytes, Charsets.ISO_8859_1).contains("APIC"))
        assertMedia(task, expectVideoHeight = null, expectAudio = true)
    }

    // 8. Separate video + audio streams merged by FFmpeg (DASH)
    @Test fun dashMergeWithFfmpeg(): Unit = runBlocking {
        val info = youtube("https://www.youtube.com/watch?v=C0DPdy98e4c")
        val option = FormatOptionsBuilder.build(info, VideoContainer.MP4).video.first()
        log("merge option: ${option.label} ${option.videoCodec}+${option.audioCodec} merge=${option.needsMerge}")
        assertTrue("YouTube serves this resolution as separate streams", option.needsMerge)
        val task = downloadAndWait(info, DownloadPreset.Video(option.height, VideoContainer.MP4), option.estimatedBytes)
        assertTrue(task.fileName!!.endsWith(".mp4"))
        assertMedia(task, expectVideoHeight = option.height, expectAudio = true)
    }

    // 9. Unsupported URL
    @Test fun unsupportedUrl(): Unit = runBlocking {
        val outcome = infoOrError("https://example.com/")
        assertTrue(outcome is Result.Err)
        assertEquals(ErrorType.UNSUPPORTED_SITE, (outcome as Result.Err).type)
    }

    // 10. Network interruption: extraction fails clearly; a download waits and resumes when back online
    @Test fun networkInterruption(): Unit = runBlocking {
        val info = engine.fetchInfo("https://x.com/NASA/status/2041690396586090592")
        setNetwork(false)
        try {
            val outcome = infoOrError("https://x.com/NASA/status/2085101081260904717")
            assertEquals(ErrorType.NETWORK, (outcome as Result.Err).type)

            val option = FormatOptionsBuilder.build(info, VideoContainer.MP4).video.last()
            val id = downloads.enqueue(info, DownloadPreset.Video(option.height, VideoContainer.MP4), option.label, option.estimatedBytes)
            created += id
            val waiting = awaitStatus(id, setOf(DownloadStatus.WAITING_FOR_NETWORK), 240_000)
            assertEquals(ErrorType.NETWORK, waiting.errorType)
        } finally {
            setNetwork(true)
        }
        val done = awaitStatus(created.last(), setOf(DownloadStatus.COMPLETED, DownloadStatus.FAILED), 300_000)
        assertEquals(DownloadStatus.COMPLETED, done.status)
    }

    // ---- helpers --------------------------------------------------------------------------------

    private sealed interface Result {
        data class Ok(val info: MediaInfo) : Result
        data class Err(val type: ErrorType, val detail: String?) : Result
    }

    /**
     * YouTube shows a "confirm you're not a bot" wall to IPs that made many anonymous
     * requests (common on CI and emulators). That is the site refusing this network,
     * not an app defect, so the test is reported as *skipped*, never as passed.
     */
    private suspend fun youtube(url: String): MediaInfo = try {
        engine.fetchInfo(url)
    } catch (e: AppException) {
        org.junit.Assume.assumeTrue("YouTube rate-limited this network: ${e.detail}", e.type != ErrorType.RATE_LIMITED)
        throw e
    }

    private suspend fun infoOrError(url: String): Result = try {
        Result.Ok(engine.fetchInfo(url)).also { log("$url -> OK ${it.info.title} (${it.info.formats.size} formats)") }
    } catch (e: AppException) {
        log("$url -> ${e.type}: ${e.detail}")
        Result.Err(e.type, e.detail)
    }

    private fun acceptSuccessOr(outcome: Result, vararg allowed: ErrorType) {
        when (outcome) {
            is Result.Ok -> assertTrue(outcome.info.formats.isNotEmpty())
            is Result.Err -> assertTrue("unexpected ${outcome.type}: ${outcome.detail}", outcome.type in allowed)
        }
    }

    private suspend fun downloadAndWait(info: MediaInfo, preset: DownloadPreset, estimate: Long?): DownloadEntity {
        val id = downloads.enqueue(info, preset, preset.toString(), estimate)
        created += id
        val task = awaitStatus(id, setOf(DownloadStatus.COMPLETED, DownloadStatus.FAILED), 300_000)
        if (task.status == DownloadStatus.FAILED) fail("download failed: ${task.errorType} ${task.errorDetail}")
        assertNotNull(task.fileUri)
        assertTrue(storage.exists(task.fileUri!!))
        assertTrue(task.fileLocation!!.startsWith("Download/"))
        assertTrue((task.fileSize ?: 0) > 0)
        assertTrue("work dir removed", !storage.workDirFor(id).exists())
        log("downloaded ${task.fileLocation} (${task.fileSize} B)")
        return task
    }

    private suspend fun awaitStatus(id: Long, statuses: Set<DownloadStatus>, timeoutMs: Long): DownloadEntity =
        withTimeout(timeoutMs) {
            while (true) {
                val e = dao.get(id)
                if (e != null && e.status in statuses) return@withTimeout e
                delay(500)
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        }

    private fun assertMedia(task: DownloadEntity, expectVideoHeight: Int?, expectAudio: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, Uri.parse(task.fileUri))
            val hasVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            log("media: video=$hasVideo audio=$hasAudio h=${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)}")
            assertEquals(expectAudio, hasAudio)
            if (expectVideoHeight != null) {
                assertTrue(hasVideo)
                val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
                assertTrue("height $h/$w for $expectVideoHeight", h == expectVideoHeight || w == expectVideoHeight)
            }
        } finally {
            r.release()
        }
    }

    private fun readHead(uri: String, max: Int): ByteArray {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return context.contentResolver.openInputStream(Uri.parse(uri))!!.use { input ->
            val buf = ByteArray(max)
            var n = 0
            while (n < max) { val r = input.read(buf, n, max - n); if (r < 0) break; n += r }
            buf.copyOf(n)
        }
    }

    private suspend fun setNetwork(on: Boolean) {
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val verb = if (on) "enable" else "disable"
        listOf("svc wifi $verb", "svc data $verb").forEach { cmd ->
            // read to EOF so the command has finished before we continue
            android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(cmd)).use { it.readBytes() }
        }
        delay(if (on) 6_000 else 3_000)
    }

    private fun log(msg: String) = Log.i("YoinksIT", msg)
}
