package app.yoinks.android.downloader.ytdlp

import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.VideoContainer
import java.io.File

/** Builds yt-dlp argument lists. Pure, so every flag is covered by unit tests. */
object YtDlpCommandBuilder {

    const val PROGRESS_PREFIX = "YOINKS|"
    const val RESULT_FILE_NAME = ".yoinks-result"

    /** Extractors report H.264 as "avc1.xxx" (YouTube) or "h264" (TikTok, Twitter). */
    const val H264_REGEX = "^(avc|h264)"

    /** Fields are separated by '|'; yt-dlp prints "NA" for unknown values. */
    const val PROGRESS_TEMPLATE = "download:$PROGRESS_PREFIX" +
        "%(progress.status)s|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|" +
        "%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s|" +
        "%(progress.fragment_index)s|%(progress.fragment_count)s"

    /** Keeps names readable but safe on every filesystem; 150 bytes leaves room for " (1)" + extension. */
    const val OUTPUT_TEMPLATE = "%(title).150B.%(ext)s"

    /** Options shared by metadata extraction and downloads. */
    fun commonArgs(): List<String> = listOf(
        "--no-playlist",
        // a multi-item post (thread, carousel) resolves to its first item
        "--playlist-items", "1",
        "--socket-timeout", "30",
        "--retries", "10",
        "--extractor-retries", "3",
    )

    fun infoArgs(): List<String> = commonArgs() + listOf(
        "--dump-single-json",
        "--no-warnings",
    )

    fun downloadArgs(preset: DownloadPreset, workDir: File, infoJsonPath: String?): List<String> = buildList {
        addAll(commonArgs())
        if (infoJsonPath != null) {
            add("--load-info-json"); add(infoJsonPath)
        }
        addAll(selectionArgs(preset))
        add("--embed-metadata")
        addAll(
            listOf(
                "--fragment-retries", "10",
                "--concurrent-fragments", "4",
                "--continue",
                "--no-mtime",
                "--windows-filenames",
                "--newline",
                "--no-quiet",
                "--no-simulate",
                "--progress",
                "--progress-template", PROGRESS_TEMPLATE,
                "--print-to-file", "after_move:filepath", File(workDir, RESULT_FILE_NAME).absolutePath,
                "-P", workDir.absolutePath,
                "-o", OUTPUT_TEMPLATE,
            ),
        )
    }

    fun selectionArgs(preset: DownloadPreset): List<String> = when (preset) {
        is DownloadPreset.Video -> listOf(
            "-f", videoSelector(preset.maxHeight, preset.container),
            "--merge-output-format", mergeFormat(preset.container),
        )
        is DownloadPreset.Audio -> listOf(
            "-f", "ba/b",
            "-x",
            "--audio-format", "mp3",
            "--audio-quality", audioQualityArg(preset.quality),
            "--embed-thumbnail",
            "--convert-thumbnails", "jpg",
        )
    }

    /**
     * Format selector with graceful fallbacks. For MP4 we prefer H.264 + AAC
     * (plays everywhere) at the requested height, then any MP4 video, then any
     * codec at that height (stream-copied into MP4), then lower heights.
     * Streams are never re-encoded.
     */
    fun videoSelector(maxHeight: Int?, container: VideoContainer): String {
        if (maxHeight == null) {
            // The source reports no resolutions: take the best it has.
            return when (container) {
                VideoContainer.WEBM -> "bv*[ext=webm]+ba[ext=webm]/bv*+ba/b"
                VideoContainer.MP4, VideoContainer.MKV -> "bv*+ba/b"
            }
        }
        val h = maxHeight
        val exact = when (container) {
            VideoContainer.MP4 -> listOf(
                "bv*[height=$h][vcodec~='$H264_REGEX']+ba[ext=m4a]",
                "bv*[height=$h][ext=mp4]+ba[ext=m4a]",
                "bv*[height=$h]+ba",
                "b[height=$h]",
            )
            VideoContainer.WEBM -> listOf(
                "bv*[height=$h][ext=webm]+ba[ext=webm]",
                "bv*[height=$h]+ba",
                "b[height=$h]",
            )
            VideoContainer.MKV -> listOf("bv*[height=$h]+ba", "b[height=$h]")
        }
        val fallback = listOf("bv*[height<=$h]+ba", "b[height<=$h]", "bv*+ba", "b")
        return (exact + fallback).joinToString("/")
    }

    fun mergeFormat(container: VideoContainer): String = when (container) {
        VideoContainer.MP4 -> "mp4"
        VideoContainer.MKV -> "mkv"
        // WebM only holds VP8/VP9/AV1 + Opus/Vorbis; fall back to MKV for anything else.
        VideoContainer.WEBM -> "webm/mkv"
    }

    fun audioQualityArg(quality: AudioQuality): String = quality.kbps?.let { "${it}K" } ?: "0"
}
