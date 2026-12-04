package app.yoinks.android.core.util

import java.util.Locale
import kotlin.math.roundToLong

object Formatters {

    fun bytes(bytes: Long?): String {
        if (bytes == null || bytes <= 0) return ""
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return if (unit == 0 || value >= 100) "${value.roundToLong()} ${units[unit]}"
        else String.format(Locale.US, "%.1f %s", value, units[unit])
    }

    fun speed(bytesPerSecond: Double?): String {
        if (bytesPerSecond == null || !bytesPerSecond.isFinite() || bytesPerSecond <= 0) return ""
        return "${bytes(bytesPerSecond.roundToLong())}/s"
    }

    fun duration(seconds: Double?): String {
        if (seconds == null || !seconds.isFinite() || seconds <= 0) return ""
        val total = seconds.roundToLong()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun eta(seconds: Long?): String {
        if (seconds == null || seconds <= 0) return ""
        return duration(seconds.toDouble())
    }

    fun codecName(codec: String?): String? {
        val c = codec?.lowercase() ?: return null
        return when {
            c == "none" -> null
            c.startsWith("avc") || c.startsWith("h264") -> "H.264"
            c.startsWith("hev") || c.startsWith("hvc") || c.startsWith("h265") -> "H.265"
            c.startsWith("vp09") || c.startsWith("vp9") -> "VP9"
            c.startsWith("vp8") -> "VP8"
            c.startsWith("av01") || c == "av1" -> "AV1"
            c.startsWith("mp4a") || c == "aac" -> "AAC"
            c.startsWith("opus") -> "Opus"
            c.startsWith("vorbis") -> "Vorbis"
            c.startsWith("mp3") -> "MP3"
            c.startsWith("flac") -> "FLAC"
            c.startsWith("ac-3") || c == "ac3" -> "AC-3"
            c.startsWith("ec-3") || c == "eac3" -> "E-AC-3"
            else -> codec.substringBefore('.').uppercase(Locale.US)
        }
    }
}
