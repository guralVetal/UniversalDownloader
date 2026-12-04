package app.yoinks.android.downloader.ffmpeg

import android.content.Context
import app.yoinks.android.core.common.IoDispatcher
import app.yoinks.android.core.logging.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The FFmpeg shipped by youtubedl-android (Termux build). yt-dlp invokes it
 * itself via --ffmpeg-location for merging, MP3 conversion, thumbnail and
 * metadata embedding; we only need to locate it and report its version.
 */
@Singleton
class FfmpegRuntime @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val logger: AppLogger,
) {
    val binary: File get() = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
    private val libDir: File get() = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
    private val pythonLibDir: File get() = File(context.noBackupFilesDir, "youtubedl-android/packages/python/usr/lib")

    /**
     * The bundled FFmpeg's libwebp libraries are 4 KB-aligned, which makes
     * FFmpeg unloadable on 16 KB-page devices. We ship 16 KB-aligned builds
     * of the same libraries (tools/build-libwebp-16k.sh) as `libyk_*.so` and
     * copy them over the extracted originals. Runs after every FFmpeg.init(),
     * which re-extracts the package when the app is updated.
     */
    fun applyLibraryOverrides() {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        for (name in OVERRIDDEN_LIBS) {
            val source = File(nativeDir, "libyk_$name.so")
            val target = File(libDir, "lib$name.so")
            if (!source.isFile || !libDir.isDirectory) continue
            // Compare contents, not sizes: a rebuilt library can have exactly the same size.
            if (target.isFile && target.length() == source.length() && target.readBytes().contentEquals(source.readBytes())) continue
            try {
                val tmp = File(libDir, "lib$name.so.tmp")
                source.copyTo(tmp, overwrite = true)
                if (!tmp.renameTo(target)) throw java.io.IOException("rename failed")
                logger.i("Ffmpeg", "installed 16 KB-aligned lib$name.so")
            } catch (e: Exception) {
                logger.e("Ffmpeg", "could not replace lib$name.so", e)
            }
        }
    }

    /** e.g. "7.1.1"; null if FFmpeg cannot be started. */
    suspend fun version(): String? = withContext(io) {
        try {
            val process = ProcessBuilder(binary.absolutePath, "-hide_banner", "-version")
                .redirectErrorStream(true)
                // libc++_shared.so lives in the Python package, as when yt-dlp runs FFmpeg
                .apply { environment()["LD_LIBRARY_PATH"] = "${pythonLibDir.absolutePath}:${libDir.absolutePath}" }
                .start()
            val firstLine = process.inputStream.bufferedReader().use { it.readLine() }
            if (!process.waitFor(10, TimeUnit.SECONDS)) process.destroy()
            parseVersion(firstLine)
        } catch (e: Exception) {
            logger.w("Ffmpeg", "version probe failed", e)
            null
        }
    }

    companion object {
        private val OVERRIDDEN_LIBS = listOf("sharpyuv", "webp", "webpmux", "webpdemux", "webpdecoder")

        /** "ffmpeg version 7.1.1 Copyright (c) ..." → "7.1.1" */
        fun parseVersion(line: String?): String? =
            line?.let { Regex("""ffmpeg version (\S+)""").find(it)?.groupValues?.get(1) }
    }
}
