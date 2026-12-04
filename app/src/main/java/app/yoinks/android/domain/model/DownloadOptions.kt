package app.yoinks.android.domain.model

enum class VideoContainer(val extension: String, val label: String) {
    MP4("mp4", "MP4"),
    MKV("mkv", "MKV"),
    WEBM("webm", "WebM"),
}

/** Preferred video quality from settings. [height] is compared against the short side of the frame. */
enum class VideoQuality(val height: Int?, val label: String) {
    BEST(null, "Best available"),
    P2160(2160, "2160p (4K)"),
    P1440(1440, "1440p (2K)"),
    P1080(1080, "1080p"),
    P720(720, "720p"),
    P480(480, "480p"),
    P360(360, "360p"),
}

/** MP3 quality. [kbps] null means best variable bitrate (LAME V0). */
enum class AudioQuality(val kbps: Int?, val label: String) {
    BEST(null, "Best (VBR ~245 kbps)"),
    K320(320, "320 kbps"),
    K256(256, "256 kbps"),
    K192(192, "192 kbps"),
    K128(128, "128 kbps"),
}

/** What the engine is asked to produce. */
sealed interface DownloadPreset {
    /** [maxHeight] is the raw frame height to target; null means best available. */
    data class Video(val maxHeight: Int?, val container: VideoContainer) : DownloadPreset

    data class Audio(val quality: AudioQuality) : DownloadPreset
}

/** A selectable video option derived from formats the source actually offers. */
data class VideoOption(
    /** Raw frame height used in the format filter, null if the source reports none. */
    val height: Int?,
    /** Short-side resolution used for the label ("1080p" for a vertical 1080x1920 video). */
    val resolution: Int?,
    val isBest: Boolean,
    val estimatedBytes: Long?,
    val videoCodec: String?,
    val audioCodec: String?,
    val fps: Int?,
    val ext: String?,
    /** True when separate video and audio streams will be merged by FFmpeg. */
    val needsMerge: Boolean,
    val isHdr: Boolean,
) {
    val label: String
        get() = when {
            resolution == null -> "Best available"
            isBest -> "Best · ${resolution}p"
            else -> "${resolution}p"
        }

    val qualityBadge: String?
        get() = when {
            resolution == null -> null
            resolution >= 4320 -> "8K"
            resolution >= 2160 -> "4K"
            resolution >= 1440 -> "2K"
            resolution >= 1080 -> "Full HD"
            resolution >= 720 -> "HD"
            else -> null
        }
}

data class AudioOption(
    val quality: AudioQuality,
    val estimatedBytes: Long?,
)

data class FormatOptions(
    val video: List<VideoOption>,
    val audio: List<AudioOption>,
    /** Best audio bitrate the source offers in kbit/s, if known. */
    val sourceAudioKbps: Int?,
) {
    val hasVideo: Boolean get() = video.isNotEmpty()
    val hasAudio: Boolean get() = audio.isNotEmpty()
}
