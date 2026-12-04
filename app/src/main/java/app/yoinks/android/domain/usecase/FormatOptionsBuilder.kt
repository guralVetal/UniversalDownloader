package app.yoinks.android.domain.usecase

import app.yoinks.android.domain.model.AudioOption
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.FormatOptions
import app.yoinks.android.domain.model.MediaFormat
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoOption
import app.yoinks.android.domain.model.VideoQuality
import kotlin.math.roundToInt

/**
 * Turns the formats a source actually offers into a short list of choices.
 * Only resolutions present in the source are listed; nothing is invented.
 *
 * The stream picked here for size/codec display follows the same preference
 * order as [app.yoinks.android.downloader.ytdlp.YtDlpCommandBuilder.videoSelector],
 * so what the user sees is what yt-dlp will download.
 */
object FormatOptionsBuilder {

    const val MAX_VIDEO_OPTIONS = 10
    private val MP3_BITRATES = listOf(AudioQuality.K320, AudioQuality.K256, AudioQuality.K192, AudioQuality.K128)

    fun build(info: MediaInfo, container: VideoContainer): FormatOptions {
        val duration = info.durationSeconds
        val formats = info.formats
        val audioOnly = formats.filter { it.isAudioOnly }
        val videos = formats.filter { it.hasVideo }

        val videoOptions = mutableListOf<VideoOption>()
        val heights = videos.mapNotNull { it.height }.filter { it > 0 }.distinct().sortedDescending()

        heights.forEachIndexed { index, height ->
            val pick = pickVideo(videos.filter { it.height == height }, container) ?: return@forEachIndexed
            val audio = if (pick.isVideoOnly) pickAudio(audioOnly, pick, container) else null
            val videoSize = pick.sizeBytes(duration)
            val audioSize = audio?.sizeBytes(duration)
            val total = when {
                videoSize == null -> null
                pick.isVideoOnly && audioOnly.isNotEmpty() && audioSize == null -> null
                else -> videoSize + (audioSize ?: 0)
            }
            videoOptions += VideoOption(
                height = height,
                resolution = pick.shortSide ?: height,
                isBest = index == 0,
                estimatedBytes = total,
                videoCodec = pick.vcodec,
                audioCodec = audio?.acodec ?: pick.acodec?.takeIf { it != "none" },
                fps = pick.fps?.roundToInt()?.takeIf { it > 0 },
                ext = pick.ext,
                needsMerge = pick.isVideoOnly && audio != null,
                isHdr = pick.dynamicRange?.startsWith("HDR", ignoreCase = true) == true,
            )
        }

        // Several raw heights can map to one short-side resolution; keep the first (largest).
        val deduped = videoOptions.distinctBy { it.resolution }.take(MAX_VIDEO_OPTIONS)

        val finalVideo = when {
            deduped.isNotEmpty() -> deduped
            videos.isNotEmpty() -> listOf(
                VideoOption(
                    height = null, resolution = null, isBest = true,
                    estimatedBytes = null, videoCodec = null, audioCodec = null, fps = null,
                    ext = null, needsMerge = false, isHdr = false,
                ),
            )
            else -> emptyList()
        }

        val audioSources = audioOnly.ifEmpty { formats.filter { it.hasAudio && it.acodec != null } }
        val sourceKbps = audioSources.mapNotNull { it.abr ?: it.tbr.takeIf { _ -> it.isAudioOnly } }
            .maxOrNull()?.roundToInt()?.takeIf { it > 0 }
        val hasAnyAudio = formats.any { it.hasAudio }

        val audioOptions = if (!hasAnyAudio) emptyList() else buildList {
            add(AudioOption(AudioQuality.BEST, estimateMp3(duration, 245)))
            MP3_BITRATES.filter { allowedBitrate(it, sourceKbps) }.forEach { q ->
                add(AudioOption(q, estimateMp3(duration, q.kbps!!)))
            }
        }

        return FormatOptions(video = finalVideo, audio = audioOptions, sourceAudioKbps = sourceKbps)
    }

    /**
     * A fixed MP3 bitrate is offered only when the source has enough quality
     * for it to mean something: upsampling a 128 kbps stream to 320 just makes
     * a bigger file. Unknown source bitrate → offer everything.
     */
    fun allowedBitrate(quality: AudioQuality, sourceKbps: Int?): Boolean {
        val kbps = quality.kbps ?: return true
        if (sourceKbps == null) return true
        if (kbps <= 128) return true
        // Opus/AAC at ~160 kbps is roughly transparent at 192 kbps MP3.
        return kbps <= (sourceKbps * 1.25).roundToInt()
    }

    /** Picks the default option for [quality]: exact match, else the closest lower, else the lowest. */
    fun defaultVideo(options: List<VideoOption>, quality: VideoQuality): VideoOption? {
        if (options.isEmpty()) return null
        val target = quality.height ?: return options.first()
        return options.firstOrNull { it.resolution == target }
            ?: options.filter { (it.resolution ?: 0) <= target }.maxByOrNull { it.resolution ?: 0 }
            ?: options.last()
    }

    fun defaultAudio(options: List<AudioOption>, quality: AudioQuality): AudioOption? =
        options.firstOrNull { it.quality == quality }
            ?: options.filter { it.quality.kbps != null && it.quality.kbps <= (quality.kbps ?: Int.MAX_VALUE) }
                .maxByOrNull { it.quality.kbps ?: 0 }
            ?: options.firstOrNull()

    internal fun pickVideo(candidates: List<MediaFormat>, container: VideoContainer): MediaFormat? {
        if (candidates.isEmpty()) return null
        val byQuality = compareBy<MediaFormat>({ it.fps ?: 0.0 }, { it.tbr ?: 0.0 })
        return when (container) {
            VideoContainer.MP4 ->
                candidates.filter { isH264(it.vcodec) }.maxWithOrNull(byQuality)
                    ?: candidates.filter { it.ext == "mp4" }.maxWithOrNull(byQuality)
                    ?: candidates.maxWithOrNull(byQuality)
            VideoContainer.WEBM ->
                candidates.filter { it.ext == "webm" }.maxWithOrNull(byQuality)
                    ?: candidates.maxWithOrNull(byQuality)
            VideoContainer.MKV -> candidates.maxWithOrNull(byQuality)
        }
    }

    internal fun pickAudio(audioOnly: List<MediaFormat>, video: MediaFormat, container: VideoContainer): MediaFormat? {
        if (audioOnly.isEmpty()) return null
        val byBitrate = compareBy<MediaFormat> { it.abr ?: it.tbr ?: 0.0 }
        val preferM4a = container == VideoContainer.MP4 && (isH264(video.vcodec) || video.ext == "mp4")
        val preferWebm = container == VideoContainer.WEBM && video.ext == "webm"
        return when {
            preferM4a -> audioOnly.filter { it.ext == "m4a" }.maxWithOrNull(byBitrate)
            preferWebm -> audioOnly.filter { it.ext == "webm" }.maxWithOrNull(byBitrate)
            else -> null
        } ?: audioOnly.maxWithOrNull(byBitrate)
    }

    fun isH264(vcodec: String?): Boolean =
        vcodec != null && (vcodec.startsWith("avc", ignoreCase = true) || vcodec.startsWith("h264", ignoreCase = true))

    private fun estimateMp3(duration: Double?, kbps: Int): Long? =
        duration?.takeIf { it > 0 }?.let { (it * kbps * 1000 / 8).toLong() }
}
