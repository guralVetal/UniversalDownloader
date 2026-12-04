package app.yoinks.android.core

import app.yoinks.android.core.util.PlatformDetector
import app.yoinks.android.domain.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlatformDetectorTest {
    private fun p(url: String) = PlatformDetector.detect(url)?.platform

    @Test fun youtube() {
        assertEquals(Platform.YOUTUBE, p("https://www.youtube.com/watch?v=BaW_jenozKc"))
        assertEquals(Platform.YOUTUBE, p("https://youtu.be/BaW_jenozKc"))
        assertEquals(Platform.YOUTUBE, p("https://m.youtube.com/watch?v=1"))
        assertEquals(Platform.YOUTUBE_SHORTS, p("https://www.youtube.com/shorts/BaW_jenozKc"))
        assertEquals(Platform.YOUTUBE_MUSIC, p("https://music.youtube.com/watch?v=1"))
    }

    @Test fun socials() {
        assertEquals(Platform.X, p("https://x.com/SpaceX/status/1"))
        assertEquals(Platform.X, p("https://twitter.com/a/status/1"))
        assertEquals(Platform.INSTAGRAM_REELS, p("https://www.instagram.com/reel/Chunk8-jurw/"))
        assertEquals(Platform.INSTAGRAM, p("https://www.instagram.com/p/abc/"))
        assertEquals(Platform.THREADS, p("https://www.threads.net/@zuck/post/abc"))
        assertEquals(Platform.THREADS, p("https://www.threads.com/@zuck/post/abc"))
        assertEquals(Platform.TIKTOK, p("https://www.tiktok.com/@a/video/1"))
        assertEquals(Platform.TIKTOK, p("https://vm.tiktok.com/ZMabc/"))
        assertEquals(Platform.FACEBOOK, p("https://fb.watch/abc/"))
        assertEquals(Platform.REDDIT, p("https://www.reddit.com/r/a/comments/b/"))
        assertEquals(Platform.SOUNDCLOUD, p("https://soundcloud.com/a/b"))
        assertEquals(Platform.TWITCH, p("https://clips.twitch.tv/abc"))
        assertEquals(Platform.PINTEREST, p("https://pin.it/abc"))
    }

    @Test fun `unknown host is other with host label`() {
        val d = PlatformDetector.detect("https://www.example.org/video/1")!!
        assertEquals(Platform.OTHER, d.platform)
        assertEquals("example.org", d.displayName)
    }

    @Test fun `lookalike hosts are not matched`() {
        assertEquals(Platform.OTHER, p("https://notyoutube.com/watch?v=1"))
        assertEquals(Platform.OTHER, p("https://youtube.com.evil.example/watch"))
    }

    @Test fun `invalid url returns null`() {
        assertNull(PlatformDetector.detect("not a url"))
    }
}
