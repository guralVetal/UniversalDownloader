package app.yoinks.android.data.storage

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import app.yoinks.android.core.common.IoDispatcher
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.repository.FileDeleteResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Saves finished files into the public Downloads folder.
 *
 * Android 10+: MediaStore.Downloads, no permission needed, files are owned by
 * the app and appear in file managers, galleries and music players.
 * Android 8–9: direct write to Downloads with the legacy storage permission
 * (requested only on those versions) followed by a media scan.
 */
@Singleton
class MediaStoreStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val logger: AppLogger,
) : MediaStorage {

    private val resolver get() = context.contentResolver

    override fun canWrite(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    override fun workDirFor(taskId: Long): File = File(context.noBackupFilesDir, "work/$taskId")

    override fun workFreeBytes(): Long = freeBytes(context.noBackupFilesDir)

    @Suppress("DEPRECATION")
    override fun sharedFreeBytes(): Long = freeBytes(Environment.getExternalStorageDirectory())

    private fun freeBytes(dir: File): Long = try {
        StatFs(dir.absolutePath).availableBytes
    } catch (_: Exception) {
        Long.MAX_VALUE // unknown: don't block the download on a failed probe
    }

    override suspend fun publish(file: File, mimeType: String): SavedMedia = withContext(io) {
        if (!file.isFile) throw AppException(ErrorType.STORAGE_WRITE_FAILED, "Downloaded file is missing")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) publishMediaStore(file, mimeType) else publishLegacy(file, mimeType)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun publishMediaStore(file: File, mimeType: String): SavedMedia {
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw AppException(ErrorType.STORAGE_WRITE_FAILED, "MediaStore refused the file")
        try {
            val out = resolver.openOutputStream(uri, "w")
                ?: throw IOException("Cannot open output stream")
            out.use { o -> file.inputStream().use { it.copyTo(o, COPY_BUFFER) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw storageError(e)
        }
        var name = file.name
        var size = file.length()
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0) ?: name
                    size = c.getLong(1).takeIf { it > 0 } ?: size
                }
            }
        logger.i(TAG, "saved to Downloads as $name ($size B)")
        return SavedMedia(uri.toString(), name, "${Environment.DIRECTORY_DOWNLOADS}/$name", size)
    }

    @Suppress("DEPRECATION")
    private suspend fun publishLegacy(file: File, mimeType: String): SavedMedia {
        if (!canWrite()) throw AppException(ErrorType.STORAGE_WRITE_FAILED, "Storage permission not granted")
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
        val target = uniqueFile(dir, file.name)
        try {
            file.inputStream().use { input -> target.outputStream().use { input.copyTo(it, COPY_BUFFER) } }
        } catch (e: Exception) {
            target.delete()
            throw storageError(e)
        }
        scan(target, mimeType)
        return SavedMedia(Uri.fromFile(target).toString(), target.name, "${Environment.DIRECTORY_DOWNLOADS}/${target.name}", target.length())
    }

    private suspend fun scan(file: File, mimeType: String) = suspendCancellableCoroutine { cont ->
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType)) { _, _ ->
            if (cont.isActive) cont.resume(Unit)
        }
    }

    override suspend fun exists(uri: String): Boolean = withContext(io) {
        val parsed = Uri.parse(uri)
        when (parsed.scheme) {
            "file" -> parsed.path?.let { File(it).exists() } ?: false
            "content" -> try {
                resolver.query(parsed, arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                    ?.use { it.moveToFirst() } ?: false
            } catch (_: SecurityException) {
                true // not ours anymore (e.g. after reinstall) but still there
            } catch (_: Exception) {
                false
            }
            else -> false
        }
    }

    override suspend fun delete(uri: String): FileDeleteResult = withContext(io) {
        val parsed = Uri.parse(uri)
        try {
            when (parsed.scheme) {
                "file" -> {
                    val f = File(parsed.path ?: return@withContext FileDeleteResult.AlreadyGone)
                    if (!f.exists()) FileDeleteResult.AlreadyGone
                    else if (f.delete()) {
                        scan(f, "*/*"); FileDeleteResult.Deleted
                    } else FileDeleteResult.Failed("Could not delete file")
                }
                "content" -> {
                    val rows = resolver.delete(parsed, null, null)
                    if (rows > 0) FileDeleteResult.Deleted else FileDeleteResult.AlreadyGone
                }
                else -> FileDeleteResult.Failed("Unknown location")
            }
        } catch (e: SecurityException) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    FileDeleteResult.NeedsConsent(MediaStore.createDeleteRequest(resolver, listOf(parsed)).intentSender)
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException ->
                    FileDeleteResult.NeedsConsent(e.userAction.actionIntent.intentSender)
                else -> FileDeleteResult.Failed(e.message)
            }
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (candidate.exists()) candidate = File(dir, "$base (${i++})$ext")
        return candidate
    }

    private fun storageError(e: Exception): AppException {
        val msg = e.message.orEmpty()
        val type = if (msg.contains("ENOSPC") || msg.contains("No space", true)) ErrorType.INSUFFICIENT_STORAGE
        else ErrorType.STORAGE_WRITE_FAILED
        logger.e(TAG, "saving to Downloads failed", e)
        return AppException(type, msg.take(200), e)
    }

    private companion object {
        const val TAG = "Storage"
        const val COPY_BUFFER = 1 shl 20
    }
}
