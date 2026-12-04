package app.yoinks.android.downloader.ytdlp

import app.yoinks.android.core.util.PlatformDetector
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.DetectedSource
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.MediaFormat
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.Platform
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** Parses `yt-dlp -J` output into domain models. Pure and unit-tested. */
object YtDlpInfoParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Parsed(
        val info: MediaInfo,
        /** The JSON object of the selected item, suitable for `--load-info-json`. */
        val itemJson: String,
    )

    fun parse(raw: String, originalUrl: String): Parsed {
        val root = try {
            json.parseToJsonElement(raw.trim()).jsonObject
        } catch (e: Exception) {
            throw AppException(ErrorType.EXTRACTION_FAILED, "Could not read media information", e)
        }

        var item = root
        var playlistCount: Int? = null
        if (root.str("_type") == "playlist" || root["entries"] is JsonArray) {
            val entries = (root["entries"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            playlistCount = root.int("playlist_count") ?: entries.size
            item = entries.firstOrNull { it["formats"] is JsonArray || it.str("url") != null }
                ?: throw AppException(ErrorType.UNAVAILABLE, "The link contains no downloadable media")
        }

        val formats = (item["formats"] as? JsonArray)?.mapNotNull { parseFormat(it) }.orEmpty()
            .ifEmpty { listOfNotNull(singleFormatFromItem(item)) }
        if (formats.isEmpty()) {
            throw AppException(ErrorType.FORMAT_UNAVAILABLE, "No downloadable formats were found")
        }

        val webpageUrl = item.str("webpage_url") ?: item.str("original_url") ?: originalUrl
        val detected = PlatformDetector.detect(originalUrl)
            ?: PlatformDetector.detect(webpageUrl)
            ?: DetectedSource(Platform.OTHER, item.str("extractor_key") ?: "web")

        val liveStatus = item.str("live_status")
        val info = MediaInfo(
            id = item.str("id") ?: webpageUrl,
            originalUrl = originalUrl,
            webpageUrl = webpageUrl,
            title = item.str("title")?.takeIf { it.isNotBlank() }
                ?: item.str("fulltitle")
                ?: item.str("id")
                ?: "Untitled",
            uploader = item.str("uploader") ?: item.str("channel") ?: item.str("artist") ?: item.str("creator"),
            durationSeconds = item.double("duration"),
            thumbnailUrl = item.str("thumbnail") ?: bestThumbnail(item),
            extractor = item.str("extractor_key") ?: item.str("extractor"),
            source = detected,
            isLive = item.bool("is_live") == true || liveStatus == "is_live",
            formats = formats,
            playlistCount = playlistCount?.takeIf { it > 1 },
        )
        return Parsed(info, item.toString())
    }

    private fun parseFormat(element: JsonElement): MediaFormat? {
        val o = element as? JsonObject ?: return null
        val id = o.str("format_id") ?: return null
        // storyboards and other image-only "formats" are not media
        val ext = o.str("ext")
        if (ext == "mhtml" || o.str("format_note")?.contains("storyboard", true) == true) return null
        return MediaFormat(
            formatId = id,
            ext = ext,
            vcodec = o.str("vcodec"),
            acodec = o.str("acodec"),
            width = o.int("width"),
            height = o.int("height"),
            fps = o.double("fps"),
            tbr = o.double("tbr"),
            abr = o.double("abr"),
            filesize = o.long("filesize"),
            filesizeApprox = o.long("filesize_approx"),
            protocol = o.str("protocol"),
            formatNote = o.str("format_note"),
            dynamicRange = o.str("dynamic_range"),
        )
    }

    /** Some extractors return a single media URL without a `formats` list. */
    private fun singleFormatFromItem(o: JsonObject): MediaFormat? {
        if (o.str("url") == null) return null
        return parseFormat(JsonObject(o + ("format_id" to (o["format_id"] ?: JsonPrimitive("0")))))
    }

    private fun bestThumbnail(o: JsonObject): String? =
        (o["thumbnails"] as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?.maxByOrNull { (it.int("width") ?: 0) * (it.int("height") ?: 0) + (it.int("preference") ?: 0) }
            ?.str("url")

    private fun JsonObject.prim(key: String): JsonPrimitive? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }
    private fun JsonObject.str(key: String): String? = prim(key)?.contentOrNull
    private fun JsonObject.double(key: String): Double? = prim(key)?.doubleOrNull?.takeIf { it.isFinite() }
    private fun JsonObject.long(key: String): Long? = prim(key)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }?.takeIf { it > 0 }
    private fun JsonObject.int(key: String): Int? = long(key)?.toInt()
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.booleanOrNull
}
