package app.yoinks.android.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** What happens after formats are fetched. */
enum class DownloadBehavior {
    /** Show the quality picker (default). */
    ASK,
    /** Start the default video quality right away. */
    AUTO_VIDEO,
    /** Start the default MP3 quality right away. */
    AUTO_AUDIO,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val defaultVideoQuality: VideoQuality = VideoQuality.BEST,
    val defaultAudioQuality: AudioQuality = AudioQuality.BEST,
    val container: VideoContainer = VideoContainer.MP4,
    val behavior: DownloadBehavior = DownloadBehavior.ASK,
    val maxConcurrentDownloads: Int = 2,
    val notificationsEnabled: Boolean = true,
    val autoUpdateEngine: Boolean = true,
    val lastEngineUpdateCheck: Long = 0L,
) {
    companion object {
        const val MIN_CONCURRENT = 1
        const val MAX_CONCURRENT = 4
    }
}

/** Versions and state of the bundled tools. */
data class EngineVersions(
    val ytDlp: String?,
    val ffmpeg: String?,
    val python: String?,
    val extractorCount: Int?,
)

sealed interface EngineState {
    data object NotInitialized : EngineState
    data object Initializing : EngineState
    data class Updating(val fromVersion: String?) : EngineState
    data class Ready(val ytDlpVersion: String?) : EngineState
    data class Failed(val error: ErrorType, val detail: String?) : EngineState
}

sealed interface EngineUpdateResult {
    data class Updated(val version: String?) : EngineUpdateResult
    data class AlreadyUpToDate(val version: String?) : EngineUpdateResult
    data object SkippedDownloadsActive : EngineUpdateResult
}
