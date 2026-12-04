package app.yoinks.android.core.util

import java.net.URI

/**
 * Finds and validates http(s) links in free text. Share intents from apps
 * such as TikTok send "Check this out! https://vm.tiktok.com/xyz/", so we
 * extract the first URL rather than requiring the text to be a bare link.
 */
object UrlParser {

    private val URL_IN_TEXT = Regex("""(?i)\bhttps?://[^\s<>"'`]+""")
    private val SCHEMELESS = Regex("""(?i)^(?:www\.)?[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)*\.[a-z]{2,}(?:[/?#]\S*)?$""")
    private const val TRAILING_PUNCTUATION = ".,;:!?)]}'\"»”’"

    /** Returns a normalized URL, or null if [input] contains no usable web link. */
    fun extract(input: String?): String? {
        val text = input?.trim().orEmpty()
        if (text.isEmpty()) return null

        URL_IN_TEXT.find(text)?.let { match ->
            return normalize(trimTrailingPunctuation(match.value))
        }
        // "youtu.be/abc" or "www.instagram.com/reel/x" pasted without a scheme
        if (!text.contains(' ') && SCHEMELESS.matches(text)) {
            return normalize("https://$text")
        }
        return null
    }

    fun isValid(input: String?): Boolean = extract(input) != null

    private fun trimTrailingPunctuation(url: String): String {
        var end = url.length
        while (end > 0 && url[end - 1] in TRAILING_PUNCTUATION) {
            // keep a closing bracket that is balanced inside the URL (e.g. Wikipedia links)
            val c = url[end - 1]
            if (c == ')' && url.count { it == '(' } >= url.substring(0, end).count { it == ')' }) break
            end--
        }
        return url.substring(0, end)
    }

    private fun normalize(candidate: String): String? {
        val uri = try {
            URI(candidate.replace(" ", "%20"))
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase() ?: return null
        if (!host.contains('.') && host != "localhost") return null
        if (host.startsWith('.') || host.endsWith('.')) return null
        return candidate
    }

    fun hostOf(url: String): String? = try {
        URI(url).host?.lowercase()?.removePrefix("www.")
    } catch (_: Exception) {
        null
    }
}
