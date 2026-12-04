package app.yoinks.android.downloader.ytdlp

import app.yoinks.android.domain.model.ProcessingStage

/** Classifies single lines of yt-dlp stdout. Pure. */
object YtDlpOutputParser {

    sealed interface Line {
        data class Progress(
            val status: String?,
            val downloadedBytes: Long?,
            val totalBytes: Long?,
            val totalBytesEstimate: Long?,
            val speed: Double?,
            val eta: Long?,
            val fragmentIndex: Int?,
            val fragmentCount: Int?,
        ) : Line

        /** "[info] id: Downloading 1 format(s): 137+140" */
        data class FormatsSelected(val formatIds: List<String>) : Line

        /** A new file is being downloaded. */
        data class Destination(val path: String) : Line

        data class AlreadyDownloaded(val path: String) : Line

        data class PostProcessing(val stage: ProcessingStage) : Line

        data object Other : Line
    }

    private val FORMATS = Regex("""Downloading \d+ format\(s\):\s*(\S+)""")
    private val DESTINATION = Regex("""^\[download] Destination:\s*(.+)$""")
    private val ALREADY = Regex("""^\[download]\s+(.+) has already been downloaded""")

    fun parse(rawLine: String): Line {
        val line = rawLine.trim()
        if (line.isEmpty()) return Line.Other
        if (line.startsWith(YtDlpCommandBuilder.PROGRESS_PREFIX)) return parseProgress(line)

        FORMATS.find(line)?.let { m ->
            return Line.FormatsSelected(m.groupValues[1].split('+').filter { it.isNotBlank() })
        }
        DESTINATION.find(line)?.let { return Line.Destination(it.groupValues[1].trim()) }
        ALREADY.find(line)?.let { return Line.AlreadyDownloaded(it.groupValues[1].trim()) }

        val stage = when {
            line.startsWith("[Merger]") -> ProcessingStage.MERGING
            line.startsWith("[ExtractAudio]") -> ProcessingStage.EXTRACTING_AUDIO
            line.startsWith("[EmbedThumbnail]") || line.startsWith("[Metadata]") ||
                line.startsWith("[ThumbnailsConvertor]") -> ProcessingStage.EMBEDDING
            line.startsWith("[Fixup") || line.startsWith("[VideoRemuxer]") ||
                line.startsWith("[VideoConvertor]") -> ProcessingStage.FIXING
            else -> null
        }
        return stage?.let { Line.PostProcessing(it) } ?: Line.Other
    }

    private fun parseProgress(line: String): Line {
        val f = line.removePrefix(YtDlpCommandBuilder.PROGRESS_PREFIX).split('|')
        fun at(i: Int): String? = f.getOrNull(i)?.trim()?.takeUnless { it.isEmpty() || it == "NA" || it == "None" }
        return Line.Progress(
            status = at(0),
            downloadedBytes = at(1)?.toDoubleOrNull()?.toLong(),
            totalBytes = at(2)?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 },
            totalBytesEstimate = at(3)?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 },
            speed = at(4)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 },
            eta = at(5)?.toDoubleOrNull()?.toLong()?.takeIf { it >= 0 },
            fragmentIndex = at(6)?.toDoubleOrNull()?.toInt(),
            fragmentCount = at(7)?.toDoubleOrNull()?.toInt(),
        )
    }
}
