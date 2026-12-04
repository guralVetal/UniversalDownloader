package app.yoinks.android.domain.model

/**
 * Well-known sources we can name in the UI. Detection is purely cosmetic:
 * every URL, known or not, is handed to yt-dlp, whose extractors decide
 * whether it is actually supported.
 */
enum class Platform(val label: String) {
    YOUTUBE("YouTube"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    YOUTUBE_MUSIC("YouTube Music"),
    X("X / Twitter"),
    INSTAGRAM("Instagram"),
    INSTAGRAM_REELS("Instagram Reels"),
    THREADS("Threads"),
    TIKTOK("TikTok"),
    FACEBOOK("Facebook"),
    REDDIT("Reddit"),
    VIMEO("Vimeo"),
    DAILYMOTION("Dailymotion"),
    TWITCH("Twitch"),
    SOUNDCLOUD("SoundCloud"),
    PINTEREST("Pinterest"),
    BILIBILI("Bilibili"),
    BANDCAMP("Bandcamp"),
    OTHER("Other site"),
}

/** A platform plus the host it was detected from (used to label [Platform.OTHER]). */
data class DetectedSource(val platform: Platform, val host: String) {
    val displayName: String get() = if (platform == Platform.OTHER) host else platform.label
}
