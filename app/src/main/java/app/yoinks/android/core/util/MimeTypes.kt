package app.yoinks.android.core.util

object MimeTypes {
    private val BY_EXTENSION = mapOf(
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "3gp" to "video/3gpp",
        "flv" to "video/x-flv",
        "ts" to "video/mp2t",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "opus" to "audio/ogg",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "flac" to "audio/flac",
        "wav" to "audio/wav",
        "jpg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
    )

    fun forExtension(ext: String?): String =
        BY_EXTENSION[ext?.lowercase()?.trim('.')] ?: "application/octet-stream"

    fun forFileName(name: String): String = forExtension(name.substringAfterLast('.', ""))

    fun isVideo(mime: String?) = mime?.startsWith("video/") == true
    fun isAudio(mime: String?) = mime?.startsWith("audio/") == true
}
