package app.yoinks.android.domain.usecase

import app.yoinks.android.core.util.UrlParser
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.AudioOption
import app.yoinks.android.domain.model.DownloadPreset
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.FormatOptions
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoOption
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.repository.MediaRepository
import javax.inject.Inject

/** Validates the link and extracts metadata. Never downloads media. */
class GetMediaInfoUseCase @Inject constructor(
    private val media: MediaRepository,
) {
    suspend operator fun invoke(input: String): MediaInfo {
        val url = UrlParser.extract(input) ?: throw AppException(ErrorType.INVALID_URL)
        val info = media.fetchInfo(url)
        if (info.isLive) throw AppException(ErrorType.LIVE_NOT_SUPPORTED, "Live streams can't be downloaded while they are live")
        return info
    }
}

class BuildFormatOptionsUseCase @Inject constructor() {
    operator fun invoke(info: MediaInfo, container: VideoContainer): FormatOptions =
        FormatOptionsBuilder.build(info, container)
}

/** Converts the user's choice into an engine preset and queues it. */
class StartDownloadUseCase @Inject constructor(
    private val downloads: DownloadRepository,
) {
    suspend fun video(info: MediaInfo, option: VideoOption, container: VideoContainer): Long {
        val preset = DownloadPreset.Video(option.height, container)
        val label = buildString {
            append(option.resolution?.let { "${it}p" } ?: "Best")
            append(" · ")
            append(container.label)
        }
        return downloads.enqueue(info, preset, label, option.estimatedBytes)
    }

    suspend fun audio(info: MediaInfo, option: AudioOption): Long {
        val preset = DownloadPreset.Audio(option.quality)
        val label = "MP3 · " + (option.quality.kbps?.let { "$it kbps" } ?: "best VBR")
        return downloads.enqueue(info, preset, label, option.estimatedBytes)
    }
}
