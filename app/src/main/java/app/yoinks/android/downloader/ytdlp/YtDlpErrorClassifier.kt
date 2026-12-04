package app.yoinks.android.downloader.ytdlp

import app.yoinks.android.core.logging.Redactor
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.ErrorType

/** Maps yt-dlp/FFmpeg stderr to a user-facing [ErrorType]. Pure. */
object YtDlpErrorClassifier {

    private val RULES: List<Pair<ErrorType, Regex>> = listOf(
        ErrorType.INSUFFICIENT_STORAGE to Regex("""(?i)no space left on device|ENOSPC|disk quota"""),
        ErrorType.DRM_PROTECTED to Regex("""(?i)\bDRM\b|drm.protected|widevine"""),
        ErrorType.UNSUPPORTED_SITE to Regex("""(?i)unsupported url|no suitable (?:info)?extractor"""),
        ErrorType.PRIVATE to Regex("""(?i)private video|video is private|this (?:account|profile|post) is private|is a private|private (?:account|profile|post)"""),
        // YouTube's anti-bot wall for an IP that made too many anonymous requests
        ErrorType.RATE_LIMITED to Regex("""(?i)confirm you.re not a bot"""),
        ErrorType.AUTH_REQUIRED to Regex(
            """(?i)sign in to confirm|login required|log in|requires? (?:a )?(?:login|authentication|account)|""" +
                """use --cookies|--cookies-from-browser|age.restricted|confirm your age|inappropriate for some users|members.only|""" +
                """join this channel|premium|subscriber.only|requested content is not available.*(?:login|rate)|empty media response""",
        ),
        ErrorType.RATE_LIMITED to Regex("""(?i)http error 429|too many requests|rate.?limit|try again later"""),
        ErrorType.GEO_RESTRICTED to Regex("""(?i)not available in your country|geo.?restrict|blocked it in your country|from your location|ip address is blocked|not available in your region"""),
        ErrorType.LIVE_NOT_SUPPORTED to Regex("""(?i)live event will begin|premieres in|is live now and|this live stream recording is not available"""),
        ErrorType.FORMAT_UNAVAILABLE to Regex("""(?i)requested format is not available|no video formats found|format not available"""),
        ErrorType.INSUFFICIENT_STORAGE to Regex("""(?i)no space left on device|errno 28|disk quota"""),
        ErrorType.STORAGE_WRITE_FAILED to Regex("""(?i)permission denied|read-only file system|errno 13|errno 30|unable to (?:open|write|rename) (?:for writing|file)"""),
        ErrorType.FFMPEG_FAILED to Regex("""(?i)ffmpeg|ffprobe|postprocessing|conversion failed|error opening output|invalid data found when processing|cannot link executable"""),
        ErrorType.UNAVAILABLE to Regex(
            """(?i)\bunavailable\b|is not available|has been removed|no longer available|does not exist|""" +
                """http error 404|http error 410|(?:video|post|tweet|status|page|media|content|user|account|channel) (?:was )?not found|""" +
                """content is unavailable|(?:been|was) deleted|account (?:has been )?terminated|copyright claim""",
        ),
        ErrorType.NETWORK to Regex(
            """(?i)unable to download (?:webpage|json|api|video data)|urlopen error|getaddrinfo|name resolution|""" +
                """network is unreachable|timed out|connection (?:reset|refused|aborted)|failed to resolve|""" +
                """no address associated|ssl|remote end closed|incompleteread|eof occurred|""" +
                """giving up after \d+ retries|unable to connect|nodename nor servname|broken pipe""",
        ),
    )

    fun classify(stderr: String, fallback: ErrorType = ErrorType.EXTRACTION_FAILED): AppException {
        val rawError = rawLastErrorLine(stderr)
        val detail = rawError?.let(::cleanErrorLine)
        val haystack = rawError ?: stderr.takeLast(4000)
        val type = RULES.firstOrNull { (_, regex) -> regex.containsMatchIn(haystack) }?.first
            // An "ERROR:" we can't categorise is an extractor problem; anything else is unknown
            ?: if (detail != null) fallback else ErrorType.UNKNOWN
        return AppException(type, detail?.let(Redactor::redact))
    }

    /** "ERROR: [youtube] abc: Video unavailable" → "Video unavailable" style text. */
    fun lastErrorLine(stderr: String): String? = rawLastErrorLine(stderr)?.let(::cleanErrorLine)

    private fun rawLastErrorLine(stderr: String): String? = stderr.lineSequence()
        .map { it.trim() }
        .lastOrNull { it.startsWith("ERROR:") }

    private fun cleanErrorLine(line: String): String? = line
        .removePrefix("ERROR:")
        .trim()
        .replace(Regex("""^\[[^\]]+]\s*"""), "")
        .replace(Regex("""^[\w-]{4,}:\s+"""), "") // drop the media id prefix
        .take(300)
        .takeIf { it.isNotBlank() }
}
