package app.yoinks.android.downloader

import app.yoinks.android.domain.model.ProcessingStage
import app.yoinks.android.downloader.ytdlp.ProgressTracker
import app.yoinks.android.downloader.ytdlp.YtDlpOutputParser
import app.yoinks.android.downloader.ytdlp.YtDlpOutputParser.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressParsingTest {

    private fun progress(s: String) = YtDlpOutputParser.parse(s) as Line.Progress

    @Test fun `parses progress template line`() {
        val p = progress("YOINKS|downloading|1048576|4194304|NA|524288.5|6|NA|NA")
        assertEquals("downloading", p.status)
        assertEquals(1_048_576L, p.downloadedBytes)
        assertEquals(4_194_304L, p.totalBytes)
        assertNull(p.totalBytesEstimate)
        assertEquals(524288.5, p.speed!!, 0.01)
        assertEquals(6L, p.eta)
        assertNull(p.fragmentIndex)
    }

    @Test fun `parses float byte counts from fragment downloads`() {
        val p = progress("YOINKS|downloading|2048.0|NA|10240.0|NA|NA|3|10")
        assertEquals(2048L, p.downloadedBytes)
        assertEquals(10240L, p.totalBytesEstimate)
        assertEquals(3, p.fragmentIndex)
        assertEquals(10, p.fragmentCount)
    }

    @Test fun `recognises other lines`() {
        assertEquals(Line.FormatsSelected(listOf("137", "140")), YtDlpOutputParser.parse("[info] BaW_jenozKc: Downloading 1 format(s): 137+140"))
        assertEquals(Line.Destination("/w/a.f137.mp4"), YtDlpOutputParser.parse("[download] Destination: /w/a.f137.mp4"))
        assertEquals(Line.PostProcessing(ProcessingStage.MERGING), YtDlpOutputParser.parse("[Merger] Merging formats into \"/w/a.mp4\""))
        assertEquals(Line.PostProcessing(ProcessingStage.EXTRACTING_AUDIO), YtDlpOutputParser.parse("[ExtractAudio] Destination: /w/a.mp3"))
        assertEquals(Line.PostProcessing(ProcessingStage.EMBEDDING), YtDlpOutputParser.parse("[EmbedThumbnail] ffmpeg: Adding thumbnail to \"/w/a.mp3\""))
        assertEquals(Line.PostProcessing(ProcessingStage.FIXING), YtDlpOutputParser.parse("[FixupM3u8] Fixing MPEG-TS in MP4 container of \"/w/a.mp4\""))
        assertTrue(YtDlpOutputParser.parse("[youtube] Extracting URL: https://youtu.be/x") is Line.Other)
        assertTrue(YtDlpOutputParser.parse("") is Line.Other)
    }

    @Test fun `single file progress`() {
        val t = ProgressTracker()
        t.onFormatsSelected(listOf("18"))
        t.onDestination()
        val e = t.onProgress(progress("YOINKS|downloading|250|1000|NA|100|7|NA|NA"))
        assertEquals(0.25f, e.fraction!!, 0.001f)
        assertEquals(1000L, e.totalBytes)
        assertEquals(7L, e.etaSeconds)
        assertEquals(1, e.partCount)
    }

    @Test fun `two streams with known sizes give one combined bar`() {
        val t = ProgressTracker(mapOf("137" to 900L, "140" to 100L))
        t.onFormatsSelected(listOf("137", "140"))
        t.onDestination()
        val mid = t.onProgress(progress("YOINKS|downloading|450|900|NA|100|NA|NA|NA"))
        assertEquals(0.45f, mid.fraction!!, 0.001f)
        assertEquals(1000L, mid.totalBytes)
        t.onProgress(progress("YOINKS|finished|900|900|NA|NA|NA|NA|NA"))
        t.onDestination()
        val audio = t.onProgress(progress("YOINKS|downloading|50|100|NA|50|NA|NA|NA"))
        assertEquals(0.95f, audio.fraction!!, 0.001f)
        assertEquals(2, audio.part)
        assertEquals(2, audio.partCount)
        // remaining 50 bytes at 50 B/s
        assertEquals(1L, audio.etaSeconds)
    }

    @Test fun `unknown second stream size never fakes a combined total`() {
        val t = ProgressTracker()
        t.onFormatsSelected(listOf("137", "140"))
        t.onDestination()
        val e = t.onProgress(progress("YOINKS|downloading|450|900|NA|100|5|NA|NA"))
        assertNull(e.totalBytes)
        assertEquals(0.5f, e.fraction!!, 0.001f) // current part only
        assertEquals(1, e.part)
        assertEquals(2, e.partCount)
        assertNull(e.etaSeconds)
    }

    @Test fun `no size and no fragments means indeterminate`() {
        val t = ProgressTracker()
        t.onDestination()
        val e = t.onProgress(progress("YOINKS|downloading|1234|NA|NA|NA|NA|NA|NA"))
        assertNull(e.fraction)
        assertEquals(1234L, e.downloadedBytes)
    }

    @Test fun `fragment counts give a fraction when bytes are unknown`() {
        val t = ProgressTracker()
        t.onDestination()
        val e = t.onProgress(progress("YOINKS|downloading|1234|NA|NA|NA|NA|5|20"))
        assertEquals(0.25f, e.fraction!!, 0.001f)
    }
}
