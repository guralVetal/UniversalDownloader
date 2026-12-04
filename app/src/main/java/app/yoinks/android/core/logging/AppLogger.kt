package app.yoinks.android.core.logging

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only diagnostic log (logcat + a small rotating file in app storage).
 * Everything goes through [Redactor] first so cookies, auth headers and
 * token-like query parameters never reach disk or logcat.
 */
@Singleton
class AppLogger @Inject constructor(@ApplicationContext context: Context) {

    private val dir = File(context.filesDir, "logs")
    private val file = File(dir, "yoinks.log")
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "yoinks-log").apply { isDaemon = true } }
    private val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun d(tag: String, message: String) = log(Log.DEBUG, tag, message, null)
    fun i(tag: String, message: String) = log(Log.INFO, tag, message, null)
    fun w(tag: String, message: String, t: Throwable? = null) = log(Log.WARN, tag, message, t)
    fun e(tag: String, message: String, t: Throwable? = null) = log(Log.ERROR, tag, message, t)

    val logFile: File get() = file

    fun clear() {
        writer.execute { file.delete(); File(dir, "yoinks.log.1").delete() }
    }

    private fun log(priority: Int, tag: String, message: String, t: Throwable?) {
        val safe = Redactor.redact(message)
        val throwable = t?.let { Redactor.redact("${it::class.java.simpleName}: ${it.message}") }
        Log.println(priority, "UniDown/$tag", if (throwable != null) "$safe | $throwable" else safe)
        val level = when (priority) {
            Log.ERROR -> "E"; Log.WARN -> "W"; Log.INFO -> "I"; else -> "D"
        }
        val line = buildString {
            append(timestamp.format(Date())).append(' ').append(level).append('/').append(tag).append(": ").append(safe)
            if (throwable != null) append(" | ").append(throwable)
            append('\n')
        }
        writer.execute {
            try {
                dir.mkdirs()
                if (file.length() > MAX_BYTES) {
                    val old = File(dir, "yoinks.log.1")
                    old.delete()
                    file.renameTo(old)
                }
                file.appendText(line)
            } catch (_: Exception) {
                // logging must never crash the app; logcat already has the line
            }
        }
    }

    private companion object {
        const val MAX_BYTES = 512 * 1024L
    }
}

object Redactor {
    private val HEADER = Regex("""(?i)\b(cookie|set-cookie|authorization|proxy-authorization|x-csrf-token)\s*[:=]\s*[^\n|]+""")
    private val QUERY = Regex("""(?i)([?&](?:[a-z_]*token|key|sig|signature|auth|session|sessionid|password|pass|pwd|secret|cookie)=)[^&\s"']+""")
    private val COOKIE_ARG = Regex("""(?i)(--cookies(?:-from-browser)?\s+)\S+""")
    private val PASSWORD_ARG = Regex("""(?i)(--(?:video-)?password\s+|-p\s+)\S+""")

    fun redact(text: String): String = text
        .replace(HEADER) { "${it.groupValues[1]}: [redacted]" }
        .replace(QUERY) { "${it.groupValues[1]}[redacted]" }
        .replace(COOKIE_ARG) { "${it.groupValues[1]}[redacted]" }
        .replace(PASSWORD_ARG) { "${it.groupValues[1]}[redacted]" }
}
