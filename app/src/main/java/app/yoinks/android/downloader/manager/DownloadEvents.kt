package app.yoinks.android.downloader.manager

import app.yoinks.android.domain.model.DownloadTask

/** Side effects of the download lifecycle (foreground service, notifications). */
interface DownloadEvents {
    /** Called right before work starts; keeps the process alive in the background. */
    fun ensureForegroundService()

    suspend fun onCompleted(task: DownloadTask)

    suspend fun onFailed(task: DownloadTask)
}
