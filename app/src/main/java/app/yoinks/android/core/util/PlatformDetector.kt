package app.yoinks.android.core.util

import app.yoinks.android.domain.model.DetectedSource
import app.yoinks.android.domain.model.Platform
import java.net.URI

/** Cosmetic platform detection from the URL host/path. yt-dlp decides real support. */
object PlatformDetector {

    private val HOSTS: List<Pair<List<String>, Platform>> = listOf(
        listOf("music.youtube.com") to Platform.YOUTUBE_MUSIC,
        listOf("youtube.com", "youtu.be", "youtube-nocookie.com") to Platform.YOUTUBE,
        listOf("x.com", "twitter.com", "fxtwitter.com", "vxtwitter.com") to Platform.X,
        listOf("instagram.com", "instagr.am") to Platform.INSTAGRAM,
        listOf("threads.net", "threads.com") to Platform.THREADS,
        listOf("tiktok.com") to Platform.TIKTOK,
        listOf("facebook.com", "fb.watch", "fb.com") to Platform.FACEBOOK,
        listOf("reddit.com", "redd.it") to Platform.REDDIT,
        listOf("vimeo.com") to Platform.VIMEO,
        listOf("dailymotion.com", "dai.ly") to Platform.DAILYMOTION,
        listOf("twitch.tv") to Platform.TWITCH,
        listOf("soundcloud.com") to Platform.SOUNDCLOUD,
        listOf("pinterest.com", "pin.it") to Platform.PINTEREST,
        listOf("bilibili.com", "b23.tv") to Platform.BILIBILI,
        listOf("bandcamp.com") to Platform.BANDCAMP,
    )

    fun detect(url: String): DetectedSource? {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path.orEmpty().lowercase()
        val bareHost = host.removePrefix("www.").removePrefix("m.")

        val platform = HOSTS.firstOrNull { (hosts, _) ->
            hosts.any { h -> host == h || host.endsWith(".$h") }
        }?.second ?: Platform.OTHER

        val refined = when {
            platform == Platform.YOUTUBE && path.startsWith("/shorts/") -> Platform.YOUTUBE_SHORTS
            platform == Platform.INSTAGRAM && (path.startsWith("/reel/") || path.startsWith("/reels/")) -> Platform.INSTAGRAM_REELS
            else -> platform
        }
        return DetectedSource(refined, bareHost)
    }

    /** Platforms highlighted on the home screen. */
    val featured: List<Platform> = listOf(
        Platform.YOUTUBE, Platform.X, Platform.INSTAGRAM, Platform.THREADS, Platform.TIKTOK,
        Platform.FACEBOOK, Platform.REDDIT, Platform.VIMEO, Platform.SOUNDCLOUD, Platform.TWITCH,
    )
}
