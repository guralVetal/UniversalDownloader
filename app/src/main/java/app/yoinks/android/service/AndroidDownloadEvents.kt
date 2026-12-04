package app.yoinks.android.service

import android.content.Context
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.downloader.manager.DownloadEvents
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidDownloadEvents @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notifications: DownloadNotifications,
    private val settings: SettingsRepository,
    private val logger: AppLogger,
) : DownloadEvents {

    override fun ensureForegroundService() {
        DownloadForegroundService.start(context, logger)
    }

    override suspend fun onCompleted(task: DownloadTask) {
        if (settings.current().notificationsEnabled) notifications.completed(task)
    }

    override suspend fun onFailed(task: DownloadTask) {
        if (settings.current().notificationsEnabled) notifications.failed(task)
    }
}
