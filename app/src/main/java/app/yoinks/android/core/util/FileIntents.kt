package app.yoinks.android.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Intents for opening/sharing finished downloads with other apps. */
object FileIntents {

    /** MediaStore URIs are shareable as-is; legacy file:// paths go through our FileProvider. */
    fun shareableUri(context: Context, stored: String): Uri {
        val uri = Uri.parse(stored)
        return if (uri.scheme == "file") {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(requireNotNull(uri.path)))
        } else uri
    }

    fun open(context: Context, stored: String, mime: String?): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareableUri(context, stored), mime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun share(context: Context, stored: String, mime: String?, title: String?): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, shareableUri(context, stored))
            title?.let { putExtra(Intent.EXTRA_TITLE, it) }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** The system "Downloads" view, where the file lives. */
    fun showDownloadsFolder(): Intent =
        Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
