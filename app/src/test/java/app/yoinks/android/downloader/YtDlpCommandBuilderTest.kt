package app.yoinks.android.downloader

import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.downloader.ytdlp.YtDlpCommandBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class YtDlpCommandBuilderTest {

    private val work = File("/data/work/7")

    private fun List<String>.valueOf(flag: String): String? = indexOf(flag).takeIf { it >= 0 }?.let { getOrNull(it + 1) }

    @Test fun `mp4 1080 prefers h264 and never re-encodes`() {
        val args = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Video(1080, VideoContainer.MP4), work, null)
        val selector = args.valueOf("-f")!!
        assertTrue(selector.startsWith("bv*[height=1080][vcodec~='^(avc|h264)']+ba[ext=m4a]/"))
        assertTrue(selector.contains("/bv*[height=1080]+ba/b[height=1080]/"))
        assertTrue(selector.endsWith("/bv*+ba/b"))
        assertEquals("mp4", args.valueOf("--merge-output-format"))
        assertFalse(args.contains("--recode-video"))
        assertFalse(args.contains("-x"))
    }

    @Test fun `best available without heights`() {
        assertEquals("bv*+ba/b", YtDlpCommandBuilder.videoSelector(null, VideoContainer.MP4))
        assertEquals("bv*[ext=webm]+ba[ext=webm]/bv*+ba/b", YtDlpCommandBuilder.videoSelector(null, VideoContainer.WEBM))
    }

    @Test fun `webm falls back to mkv container`() {
        assertEquals("webm/mkv", YtDlpCommandBuilder.mergeFormat(VideoContainer.WEBM))
        assertEquals("mkv", YtDlpCommandBuilder.mergeFormat(VideoContainer.MKV))
    }

    @Test fun `mp3 extraction with metadata and cover art`() {
        val args = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Audio(AudioQuality.K320), work, null)
        assertEquals("ba/b", args.valueOf("-f"))
        assertTrue(args.contains("-x"))
        assertEquals("mp3", args.valueOf("--audio-format"))
        assertEquals("320K", args.valueOf("--audio-quality"))
        assertTrue(args.contains("--embed-thumbnail"))
        assertTrue(args.contains("--embed-metadata"))
        assertEquals("0", YtDlpCommandBuilder.audioQualityArg(AudioQuality.BEST))
    }

    @Test fun `output goes to the task work dir with a readable name`() {
        val args = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Video(720, VideoContainer.MP4), work, null)
        assertEquals(work.absolutePath, args.valueOf("-P"))
        assertEquals("%(title).150B.%(ext)s", args.valueOf("-o"))
        val i = args.indexOf("--print-to-file")
        assertEquals("after_move:filepath", args[i + 1])
        assertEquals(File(work, ".yoinks-result").absolutePath, args[i + 2])
        assertTrue(args.contains("--windows-filenames"))
        assertTrue(args.contains("--continue"))
        assertTrue(args.contains("--no-playlist"))
    }

    @Test fun `progress template is machine readable`() {
        val args = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Video(720, VideoContainer.MP4), work, null)
        assertTrue(args.valueOf("--progress-template")!!.startsWith("download:YOINKS|"))
        assertTrue(args.contains("--newline"))
    }

    @Test fun `cached metadata is reused when given`() {
        val args = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Video(720, VideoContainer.MP4), work, "/cache/info/a.json")
        assertEquals("/cache/info/a.json", args.valueOf("--load-info-json"))
        val noInfo = YtDlpCommandBuilder.downloadArgs(DownloadPreset.Video(720, VideoContainer.MP4), work, null)
        assertFalse(noInfo.contains("--load-info-json"))
    }

    @Test fun `info args dump single json without downloading`() {
        val args = YtDlpCommandBuilder.infoArgs()
        assertTrue(args.contains("--dump-single-json"))
        assertEquals("1", args.valueOf("--playlist-items"))
    }
}
