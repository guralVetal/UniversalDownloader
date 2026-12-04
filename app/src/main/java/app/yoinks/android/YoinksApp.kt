package app.yoinks.android

import android.app.Application
import app.yoinks.android.core.common.ApplicationScope
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.repository.EngineRepository
import app.yoinks.android.downloader.manager.DownloadManager
import app.yoinks.android.service.DownloadNotifications
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class YoinksApp : Application(), SingletonImageLoader.Factory {

    @Inject lateinit var engine: EngineRepository
    @Inject lateinit var notifications: DownloadNotifications
    @Inject lateinit var downloadManager: DownloadManager
    @Inject lateinit var logger: AppLogger
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        notifications.createChannels()
        // Marks downloads cut off by process death as interrupted and resumes the queue.
        downloadManager.start()
        // Unpack Python/FFmpeg (first launch only) and refresh yt-dlp if due, off the main thread.
        appScope.launch {
            runCatching { engine.ensureReady() }.onFailure { logger.e("App", "engine init failed", it) }
            engine.autoUpdateIfDue()
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context).crossfade(true).build()
}
