package app.yoinks.android.data.repository

import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.repository.EngineRepository
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.downloader.engine.MediaEngine
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EngineRepositoryImpl @Inject constructor(
    private val engine: MediaEngine,
    private val settings: SettingsRepository,
    private val logger: AppLogger,
) : EngineRepository {

    override val state: StateFlow<EngineState> get() = engine.state

    override suspend fun ensureReady() = engine.ensureReady()

    override suspend fun versions(refresh: Boolean): EngineVersions = engine.versions(refresh)

    override suspend fun update(): EngineUpdateResult {
        val result = engine.update()
        if (result !is EngineUpdateResult.SkippedDownloadsActive) {
            settings.update { it.copy(lastEngineUpdateCheck = System.currentTimeMillis()) }
        }
        return result
    }

    /**
     * Sites change constantly and yt-dlp keeps up with them; an old build fails
     * on links a fresh one handles. Checks at most once a day, only if enabled.
     */
    override suspend fun autoUpdateIfDue() {
        val s = settings.current()
        if (!s.autoUpdateEngine) return
        if (System.currentTimeMillis() - s.lastEngineUpdateCheck < UPDATE_INTERVAL_MS) return
        try {
            val result = update()
            logger.i("Engine", "auto update: $result")
        } catch (e: Exception) {
            // Offline etc.: an old yt-dlp beats none. Try again next launch.
            logger.w("Engine", "auto update failed", e)
        }
    }

    private companion object {
        const val UPDATE_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}
