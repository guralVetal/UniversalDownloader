package app.yoinks.android.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.yoinks.android.MainActivity
import app.yoinks.android.R
import app.yoinks.android.core.util.FileIntents
import app.yoinks.android.core.util.Formatters
import app.yoinks.android.domain.model.DownloadStatus
import app.yoinks.android.domain.model.DownloadTask
import app.yoinks.android.domain.model.LiveProgress
import app.yoinks.android.ui.common.errorMessageRes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ACTIVE, context.getString(R.string.channel_active), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.channel_active_desc)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_FINISHED, context.getString(R.string.channel_finished), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_finished_desc)
            },
        )
    }

    private fun openDownloadsIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_SHOW_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Ongoing notification for the foreground service. Shows real progress only. */
    fun progress(active: List<DownloadTask>, live: Map<Long, LiveProgress>): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ACTIVE)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openDownloadsIntent())

        val running = active.filter { it.status.isRunning }
        val first = running.firstOrNull() ?: active.firstOrNull()
        if (first == null) {
            return builder.setContentTitle(context.getString(R.string.notif_preparing)).setProgress(0, 0, true).build()
        }
        val p = live[first.id]
        val title = if (active.size > 1) context.getString(R.string.notif_n_downloads, active.size) else first.title
        val text = when {
            first.status == DownloadStatus.WAITING_FOR_NETWORK -> context.getString(R.string.status_waiting_network)
            first.status == DownloadStatus.QUEUED -> context.getString(R.string.status_queued)
            p?.stage != null || first.status == DownloadStatus.PROCESSING -> context.getString(R.string.status_processing)
            p != null -> listOfNotNull(
                p.fraction?.let { "${(it * 100).toInt()}%" },
                Formatters.speed(p.speedBytesPerSec).ifEmpty { null },
                Formatters.eta(p.etaSeconds).ifEmpty { null }?.let { context.getString(R.string.eta_left, it) },
            ).joinToString(" · ").ifEmpty { context.getString(R.string.status_downloading) }
            else -> context.getString(R.string.status_downloading)
        }
        builder.setContentTitle(title).setContentText(if (active.size > 1) "${first.title} · $text" else text)
        val fraction = p?.fraction
        if (first.status.isRunning && p?.stage == null && fraction != null) {
            builder.setProgress(1000, (fraction * 1000).toInt(), false)
        } else if (first.status.isRunning) {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    fun completed(task: DownloadTask) {
        val uri = task.fileUri ?: return
        val open = PendingIntent.getActivity(
            context, task.id.toInt(),
            FileIntents.open(context, uri, task.mimeType),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notify(
            task.id,
            NotificationCompat.Builder(context, CHANNEL_FINISHED)
                .setSmallIcon(R.drawable.ic_stat_done)
                .setContentTitle(context.getString(R.string.notif_completed))
                .setContentText(task.fileName ?: task.title)
                .setSubText(task.fileLocation)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }

    fun failed(task: DownloadTask) {
        notify(
            task.id,
            NotificationCompat.Builder(context, CHANNEL_FINISHED)
                .setSmallIcon(R.drawable.ic_stat_error)
                .setContentTitle(context.getString(R.string.notif_failed))
                .setContentText(task.title)
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "${task.title}\n" + context.getString(errorMessageRes(task.errorType)),
                    ),
                )
                .setAutoCancel(true)
                .setContentIntent(openDownloadsIntent())
                .build(),
        )
    }

    private fun notify(id: Long, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        manager.notify(NOTIFICATION_TAG_RESULT, id.toInt(), notification)
    }

    companion object {
        const val CHANNEL_ACTIVE = "downloads_active"
        const val CHANNEL_FINISHED = "downloads_finished"
        const val FOREGROUND_ID = 1001
        private const val NOTIFICATION_TAG_RESULT = "result"
    }
}
