package app.yoinks.android.service

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.downloader.manager.DownloadManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the process alive while downloads run in the background and shows
 * their progress. The download work itself runs in [DownloadManager]; this
 * service only owns the foreground state and stops itself when idle.
 */
@AndroidEntryPoint
class DownloadForegroundService : LifecycleService() {

    @Inject lateinit var repository: DownloadRepository
    @Inject lateinit var manager: DownloadManager
    @Inject lateinit var notifications: DownloadNotifications
    @Inject lateinit var logger: AppLogger

    private var lastStartId = 0

    override fun onCreate() {
        super.onCreate()
        // startForeground() with a missing channel crashes the process; never rely on Application order.
        notifications.createChannels()
    }
    private var observing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        lastStartId = startId
        goForeground(notifications.progress(emptyList(), emptyMap()))
        manager.start()
        if (!observing) {
            observing = true
            observe()
        }
        return START_NOT_STICKY
    }

    private fun goForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, DownloadNotifications.FOREGROUND_ID, notification, type)
    }

    // Updating our own foreground notification; without POST_NOTIFICATIONS it is simply not shown.
    @SuppressLint("MissingPermission")
    @OptIn(FlowPreview::class)
    private fun observe() {
        lifecycleScope.launch {
            combine(repository.tasks, repository.liveProgress) { tasks, live ->
                tasks.filter { it.status.isActive } to live
            }.sample(1000).collect { (active, live) ->
                if (active.isNotEmpty()) {
                    androidx.core.app.NotificationManagerCompat.from(this@DownloadForegroundService)
                        .let { runCatching { it.notify(DownloadNotifications.FOREGROUND_ID, notifications.progress(active, live)) } }
                }
            }
        }
        lifecycleScope.launch {
            // Debounced so a task finishing just as the next one is queued doesn't flap the service.
            repository.activeCount.debounce(1500).collect { count ->
                if (count == 0 && manager.runningCount == 0) {
                    logger.i(TAG, "no active downloads, stopping service")
                    ServiceCompat.stopForeground(this@DownloadForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelfResult(lastStartId)
                }
            }
        }
    }

    /** Android 15+: the dataSync time budget is exhausted. Pause cleanly instead of being killed. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        logger.w(TAG, "foreground service timeout, pausing downloads")
        lifecycleScope.launch {
            manager.pauseAll(ErrorType.INTERRUPTED)
            ServiceCompat.stopForeground(this@DownloadForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        private const val TAG = "DownloadService"

        /** Returns false if Android refused to start a foreground service right now. */
        fun start(context: Context, logger: AppLogger? = null): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, DownloadForegroundService::class.java))
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) when started from the background
            logger?.w(TAG, "could not start foreground service", e)
            false
        }
    }
}

