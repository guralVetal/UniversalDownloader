package app.yoinks.android.domain.model

/** Metadata for one media item, as reported by the extraction engine. */
data class MediaInfo(
    val id: String,
    /** The URL the user submitted. */
    val originalUrl: String,
    /** Canonical page URL reported by the extractor (falls back to [originalUrl]). */
    val webpageUrl: String,
    val title: String,
    val uploader: String?,
    val durationSeconds: Double?,
    val thumbnailUrl: String?,
    val extractor: String?,
    val source: DetectedSource,
    val isLive: Boolean,
    val formats: List<MediaFormat>,
    /** Present when the link pointed to several items and only the first is offered. */
    val playlistCount: Int? = null,
    /** Raw engine metadata cached on disk so the download can skip re-extraction. */
    val infoJsonPath: String? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
)

/** One stream/format offered by the source. Unknown values are null, never guessed. */
data class MediaFormat(
    val formatId: String,
    val ext: String?,
    val vcodec: String?,
    val acodec: String?,
    val width: Int?,
    val height: Int?,
    val fps: Double?,
    /** Total bitrate in kbit/s. */
    val tbr: Double?,
    /** Audio bitrate in kbit/s. */
    val abr: Double?,
    val filesize: Long?,
    val filesizeApprox: Long?,
    val protocol: String?,
    val formatNote: String?,
    val dynamicRange: String? = null,
) {
    /** Mirrors yt-dlp: a codec is "absent" only when explicitly reported as "none". */
    val hasVideo: Boolean get() = vcodec != "none" && (vcodec != null || height != null || width != null)
    val hasAudio: Boolean get() = acodec != "none"
    val isAudioOnly: Boolean get() = vcodec == "none" && hasAudio
    val isVideoOnly: Boolean get() = hasVideo && acodec == "none"

    /** Short side of the frame: a vertical 1080x1920 video is "1080p". */
    val shortSide: Int?
        get() = when {
            height == null -> null
            width != null && width > 0 -> minOf(width, height)
            else -> height
        }

    fun sizeBytes(durationSeconds: Double?): Long? = filesize ?: filesizeApprox
        ?: if (tbr != null && durationSeconds != null && tbr > 0) (tbr * 1000 / 8 * durationSeconds).toLong() else null
}
