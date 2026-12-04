package app.yoinks.android.core

import app.yoinks.android.core.util.UrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {
    @Test fun `accepts plain https url`() {
        assertEquals("https://www.youtube.com/watch?v=BaW_jenozKc", UrlParser.extract("https://www.youtube.com/watch?v=BaW_jenozKc"))
    }

    @Test fun `trims whitespace`() {
        assertEquals("https://youtu.be/abc", UrlParser.extract("  https://youtu.be/abc \n"))
    }

    @Test fun `extracts url from shared text`() {
        val shared = "Check out this video! https://vm.tiktok.com/ZMabc123/ #fyp"
        assertEquals("https://vm.tiktok.com/ZMabc123/", UrlParser.extract(shared))
    }

    @Test fun `strips trailing punctuation from sentences`() {
        assertEquals("https://x.com/user/status/1", UrlParser.extract("look (https://x.com/user/status/1)."))
        assertEquals("https://x.com/user/status/1", UrlParser.extract("wow https://x.com/user/status/1!"))
    }

    @Test fun `keeps balanced parentheses inside url`() {
        assertEquals("https://en.wikipedia.org/wiki/Foo_(bar)", UrlParser.extract("https://en.wikipedia.org/wiki/Foo_(bar)"))
    }

    @Test fun `adds scheme to bare domains`() {
        assertEquals("https://youtu.be/abc", UrlParser.extract("youtu.be/abc"))
        assertEquals("https://www.instagram.com/reel/xyz/", UrlParser.extract("www.instagram.com/reel/xyz/"))
    }

    @Test fun `rejects non links`() {
        assertNull(UrlParser.extract(""))
        assertNull(UrlParser.extract(null))
        assertNull(UrlParser.extract("hello world"))
        assertNull(UrlParser.extract("just some words."))
        assertNull(UrlParser.extract("ftp://example.com/file"))
        assertNull(UrlParser.extract("javascript:alert(1)"))
        assertNull(UrlParser.extract("https://nohost"))
        assertFalse(UrlParser.isValid("youtube"))
    }

    @Test fun `is case insensitive for scheme`() {
        assertTrue(UrlParser.isValid("HTTPS://YouTube.com/watch?v=1"))
    }

    @Test fun `host helper strips www`() {
        assertEquals("youtube.com", UrlParser.hostOf("https://www.youtube.com/watch?v=1"))
    }
}
