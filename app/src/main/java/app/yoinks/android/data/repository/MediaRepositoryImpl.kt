package app.yoinks.android.data.repository

import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.repository.MediaRepository
import app.yoinks.android.downloader.engine.MediaEngine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepositoryImpl @Inject constructor(
    private val engine: MediaEngine,
) : MediaRepository {
    override suspend fun fetchInfo(url: String): MediaInfo = engine.fetchInfo(url)
}
