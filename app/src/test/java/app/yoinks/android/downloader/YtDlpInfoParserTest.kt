package app.yoinks.android.downloader

import app.yoinks.android.TestFixtures
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.Platform
import app.yoinks.android.downloader.ytdlp.YtDlpInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class YtDlpInfoParserTest {

    @Test fun `parses youtube metadata`() {
        val info = TestFixtures.info("youtube.json", "https://youtu.be/BaW_jenozKc")
        assertEquals("BaW_jenozKc", info.id)
        assertTrue(info.title.startsWith("youtube-dl test video"))
        assertEquals("Philipp Hagemeister", info.uploader)
        assertEquals(10.0, info.durationSeconds!!, 0.0)
        assertEquals(Platform.YOUTUBE, info.source.platform)
        assertEquals("https://www.youtube.com/watch?v=BaW_jenozKc", info.webpageUrl)
        assertFalse(info.isLive)
        assertNull(info.playlistCount)
    }

    @Test fun `drops storyboard pseudo formats`() {
        val info = TestFixtures.info("youtube.json")
        assertTrue(info.formats.none { it.formatId == "sb0" })
        assertEquals(16, info.formats.size)
    }

    @Test fun `parses format details`() {
        val f = TestFixtures.info("youtube.json").formats.first { it.formatId == "137" }
        assertEquals(1080, f.height)
        assertEquals(1920, f.width)
        assertEquals("avc1.640028", f.vcodec)
        assertTrue(f.isVideoOnly)
        assertEquals(5_500_000L, f.filesize)
        val audio = TestFixtures.info("youtube.json").formats.first { it.formatId == "140" }
        assertTrue(audio.isAudioOnly)
        assertEquals(129.5, audio.abr!!, 0.01)
    }

    @Test fun `playlist resolves to first entry`() {
        val parsed = YtDlpInfoParser.parse(TestFixtures.raw("playlist.json"), "https://x.com/user/status/1234")
        assertEquals("First clip", parsed.info.title)
        assertEquals(2, parsed.info.playlistCount)
        assertEquals(Platform.X, parsed.info.source.platform)
        assertTrue(parsed.itemJson.contains("\"First clip\""))
        assertFalse(parsed.itemJson.contains("Second clip"))
    }

    @Test fun `live flag`() {
        assertTrue(TestFixtures.info("live.json").isLive)
    }

    @Test fun `garbage output is an extraction error`() {
        try {
            YtDlpInfoParser.parse("WARNING: something\nnot json", "https://a.com")
            fail()
        } catch (e: AppException) {
            assertEquals(ErrorType.EXTRACTION_FAILED, e.type)
        }
    }

    @Test fun `no formats is format unavailable`() {
        try {
            YtDlpInfoParser.parse("""{"id":"x","title":"t","formats":[]}""", "https://a.com")
            fail()
        } catch (e: AppException) {
            assertEquals(ErrorType.FORMAT_UNAVAILABLE, e.type)
        }
    }

    @Test fun `single url item without formats list`() {
        val info = YtDlpInfoParser.parse("""{"id":"x","title":"t","url":"https://cdn/x.mp4","ext":"mp4","height":480}""", "https://a.com").info
        assertEquals(1, info.formats.size)
        assertEquals(480, info.formats[0].height)
    }

    @Test fun `numbers given as floats and nulls are tolerated`() {
        val info = YtDlpInfoParser.parse(
            """{"id":"x","title":null,"duration":12.5,"formats":[{"format_id":"a","height":720.0,"width":null,"filesize":1.5E6,"vcodec":"avc1","acodec":"none"}]}""",
            "https://a.com",
        ).info
        assertEquals("x", info.title) // falls back to id
        assertEquals(720, info.formats[0].height)
        assertEquals(1_500_000L, info.formats[0].filesize)
    }
}
