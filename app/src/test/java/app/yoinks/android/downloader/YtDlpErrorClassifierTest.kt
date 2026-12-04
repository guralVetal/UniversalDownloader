package app.yoinks.android.downloader

import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.downloader.ytdlp.YtDlpErrorClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class YtDlpErrorClassifierTest {

    private fun type(stderr: String) = YtDlpErrorClassifier.classify(stderr).type

    @Test fun `real yt-dlp error lines`() {
        assertEquals(ErrorType.UNSUPPORTED_SITE, type("ERROR: Unsupported URL: https://example.com/"))
        assertEquals(ErrorType.UNAVAILABLE, type("ERROR: [youtube] xxxxxxxxxxx: Video unavailable"))
        // seen on-device with yt-dlp 2026.11.23
        assertEquals(ErrorType.UNAVAILABLE, type("ERROR: [youtube] BaW_jenozKc: This video is unavailable"))
        assertEquals(ErrorType.PRIVATE, type("ERROR: [youtube] abc: Private video. Sign in if you've been granted access to this video"))
        assertEquals(ErrorType.RATE_LIMITED, type("ERROR: [youtube] abc: Sign in to confirm you’re not a bot. Use --cookies-from-browser or --cookies for the authentication."))
        assertEquals(ErrorType.AUTH_REQUIRED, type("ERROR: [youtube] abc: Sign in to confirm your age. This video may be inappropriate for some users."))
        assertEquals(ErrorType.AUTH_REQUIRED, type("ERROR: [Instagram] Chunk8-jurw: Requested content is not available, rate-limit reached or login required. Use --cookies"))
        assertEquals(ErrorType.RATE_LIMITED, type("ERROR: [tiktok] 1: Unable to download webpage: HTTP Error 429: Too Many Requests"))
        assertEquals(ErrorType.NETWORK, type("ERROR: [youtube] abc: Unable to download API page: <urlopen error [Errno 7] No address associated with hostname> (caused by TransportError)"))
        assertEquals(ErrorType.NETWORK, type("ERROR: [download] Got error: The read operation timed out. Giving up after 10 retries"))
        assertEquals(ErrorType.FORMAT_UNAVAILABLE, type("ERROR: [youtube] abc: Requested format is not available. Use --list-formats for a list of available formats"))
        assertEquals(ErrorType.DRM_PROTECTED, type("ERROR: [Vimeo] 1: This video is DRM protected"))
        assertEquals(ErrorType.GEO_RESTRICTED, type("ERROR: [BBC] x: This video is not available in your country"))
        // must not be mistaken for "media removed" because of the words "not found"/"unavailable"
        assertEquals(ErrorType.FFMPEG_FAILED, type("ERROR: Postprocessing: ffprobe and ffmpeg not found. Please install or provide the path using --ffmpeg-location"))
        assertEquals(ErrorType.FFMPEG_FAILED, type("ERROR: You have requested merging of multiple formats but ffmpeg is not installed. Aborting due to --abort-on-error"))
        assertEquals(ErrorType.STORAGE_WRITE_FAILED, type("ERROR: unable to open for writing: [Errno 13] Permission denied: '/storage/emulated/0/Download/a.mp4'"))
        assertEquals(ErrorType.INSUFFICIENT_STORAGE, type("ERROR: unable to write data: [Errno 28] No space left on device"))
        assertEquals(ErrorType.UNAVAILABLE, type("ERROR: [twitter] 123: Tweet not found"))
        assertEquals(ErrorType.UNAVAILABLE, type("ERROR: [youtube] abc: This video has been removed by the uploader"))
        assertEquals(ErrorType.GEO_RESTRICTED, type("ERROR: [TikTok] 6748451240264420610: Your IP address is blocked from accessing this post"))
        assertEquals(ErrorType.AUTH_REQUIRED, type("ERROR: [vimeo] 76979871: The web client only works when logged-in. Use --cookies, --cookies-from-browser"))
        assertEquals(ErrorType.FFMPEG_FAILED, type("ERROR: Postprocessing: Conversion failed!"))
        assertEquals(ErrorType.INSUFFICIENT_STORAGE, type("ERROR: unable to write data: [Errno 28] No space left on device"))
        assertEquals(ErrorType.LIVE_NOT_SUPPORTED, type("ERROR: [youtube] abc: This live event will begin in 3 hours."))
    }

    @Test fun `uncategorised error is an extraction failure, garbage is unknown`() {
        assertEquals(ErrorType.EXTRACTION_FAILED, type("ERROR: [generic] Some brand new failure"))
        assertEquals(ErrorType.UNKNOWN, type("Traceback (most recent call last):\n  File x"))
    }

    @Test fun `uses the last error line and strips prefixes`() {
        val stderr = """
            WARNING: [youtube] something
            ERROR: [youtube] first problem
            ERROR: [youtube] BaW_jenozKc: Video unavailable
        """.trimIndent()
        assertEquals("Video unavailable", YtDlpErrorClassifier.lastErrorLine(stderr))
        assertEquals("Video unavailable", YtDlpErrorClassifier.classify(stderr).detail)
    }

    @Test fun `details are redacted`() {
        val e = YtDlpErrorClassifier.classify("ERROR: [x] Unable to download webpage https://a.com/?token=SECRET123")
        assertFalse(e.detail!!.contains("SECRET123"))
    }
}
