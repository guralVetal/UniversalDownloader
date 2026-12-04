package app.yoinks.android.core

import app.yoinks.android.core.logging.Redactor
import app.yoinks.android.core.util.Formatters
import app.yoinks.android.core.util.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersAndRedactorTest {
    @Test fun bytes() {
        assertEquals("", Formatters.bytes(null))
        assertEquals("512 B", Formatters.bytes(512))
        assertEquals("1.5 KB", Formatters.bytes(1536))
        assertEquals("5.2 MB", Formatters.bytes(5_500_000))
        assertEquals("1.4 GB", Formatters.bytes(1_500_000_000))
    }

    @Test fun duration() {
        assertEquals("0:10", Formatters.duration(10.0))
        assertEquals("2:03", Formatters.duration(123.4))
        assertEquals("1:01:01", Formatters.duration(3661.0))
        assertEquals("", Formatters.duration(null))
    }

    @Test fun codecs() {
        assertEquals("H.264", Formatters.codecName("avc1.640028"))
        assertEquals("VP9", Formatters.codecName("vp09.00.40.08"))
        assertEquals("AV1", Formatters.codecName("av01.0.12M.08"))
        assertEquals("AAC", Formatters.codecName("mp4a.40.2"))
        assertEquals("Opus", Formatters.codecName("opus"))
        assertEquals(null, Formatters.codecName("none"))
    }

    @Test fun mime() {
        assertEquals("video/mp4", MimeTypes.forFileName("a.b.mp4"))
        assertEquals("audio/mpeg", MimeTypes.forFileName("song.MP3"))
        assertEquals("video/x-matroska", MimeTypes.forExtension("mkv"))
        assertEquals("application/octet-stream", MimeTypes.forExtension("xyz"))
    }

    @Test fun `redacts secrets`() {
        val text = "GET https://a.com/v?id=1&token=abc123&sig=XYZ Cookie: SID=secret; HSID=x --cookies /sdcard/c.txt --password hunter2"
        val out = Redactor.redact(text)
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("XYZ"))
        assertFalse(out.contains("SID=secret"))
        assertFalse(out.contains("/sdcard/c.txt"))
        assertFalse(out.contains("hunter2"))
        assertTrue(out.contains("id=1"))
    }
}
