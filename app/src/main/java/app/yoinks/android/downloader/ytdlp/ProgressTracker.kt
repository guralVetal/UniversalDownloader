package app.yoinks.android.downloader.ytdlp

import app.yoinks.android.downloader.engine.EngineEvent

/**
 * Aggregates per-file progress into one honest figure for the whole task.
 *
 * A "1080p" YouTube download is really two files (video then audio). yt-dlp
 * reports progress per file, so a naive bar would hit 100 % twice. When the
 * sizes of all parts are known (from the progress lines or from the format
 * metadata) we report combined bytes; otherwise we report the current part's
 * fraction together with "part x of y" and never invent a total.
 */
class ProgressTracker(private val knownFormatSizes: Map<String, Long> = emptyMap()) {

    private data class Part(var downloaded: Long = 0, var total: Long? = null, var done: Boolean = false)

    private val parts = mutableListOf(Part())
    private var current = 0
    private var expectedParts = 1
    private var expectedSizes: List<Long?> = emptyList()
    private var sawDestination = false

    fun onFormatsSelected(ids: List<String>) {
        expectedParts = ids.size.coerceAtLeast(1)
        expectedSizes = ids.map { knownFormatSizes[it] }
    }

    fun onDestination() {
        if (sawDestination) {
            parts[current].done = true
            current++
            if (parts.size <= current) parts.add(Part())
            if (expectedParts <= current) expectedParts = current + 1
        }
        sawDestination = true
    }

    fun onProgress(p: YtDlpOutputParser.Line.Progress): EngineEvent.Progress {
        val part = parts[current]
        p.downloadedBytes?.let { part.downloaded = it }
        val total = p.totalBytes ?: p.totalBytesEstimate ?: expectedSizes.getOrNull(current)
        if (total != null && total > 0) part.total = total
        if (p.status == "finished") {
            part.done = true
            part.total?.let { part.downloaded = it } ?: run { part.total = part.downloaded }
        }

        val partTotals = (0 until expectedParts).map { i ->
            parts.getOrNull(i)?.total ?: expectedSizes.getOrNull(i)
        }
        val allKnown = partTotals.all { it != null && it > 0 }
        val downloaded = parts.sumOf { it.downloaded }

        val overallTotal = if (allKnown) partTotals.sumOf { it!! } else null
        val fraction: Float? = when {
            overallTotal != null -> (downloaded.toDouble() / overallTotal).toFloat()
            part.total != null -> (part.downloaded.toDouble() / part.total!!).toFloat()
            p.fragmentIndex != null && p.fragmentCount != null && p.fragmentCount > 0 ->
                p.fragmentIndex.toFloat() / p.fragmentCount
            else -> null
        }?.coerceIn(0f, 1f)

        val eta = if (overallTotal != null && p.speed != null && p.speed > 0) {
            ((overallTotal - downloaded).coerceAtLeast(0) / p.speed).toLong()
        } else if (expectedParts == 1) p.eta else null

        return EngineEvent.Progress(
            downloadedBytes = downloaded,
            totalBytes = overallTotal ?: if (expectedParts == 1) part.total else null,
            fraction = fraction,
            speedBytesPerSec = p.speed,
            etaSeconds = eta,
            part = current + 1,
            partCount = expectedParts,
        )
    }
}
