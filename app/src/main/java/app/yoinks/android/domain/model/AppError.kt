package app.yoinks.android.domain.model

/** User-facing error categories. Messages live in string resources, keyed by type. */
enum class ErrorType {
    INVALID_URL,
    UNSUPPORTED_SITE,
    UNAVAILABLE,
    PRIVATE,
    AUTH_REQUIRED,
    DRM_PROTECTED,
    GEO_RESTRICTED,
    LIVE_NOT_SUPPORTED,
    NETWORK,
    RATE_LIMITED,
    EXTRACTION_FAILED,
    FORMAT_UNAVAILABLE,
    INSUFFICIENT_STORAGE,
    STORAGE_WRITE_FAILED,
    FFMPEG_FAILED,
    ENGINE_NOT_READY,
    ENGINE_UPDATE_FAILED,
    CANCELLED,
    INTERRUPTED,
    UNKNOWN,
}

/**
 * Typed failure crossing layer boundaries. [detail] is a short, sanitized
 * technical line (e.g. the last yt-dlp "ERROR:" message) – never a stack trace.
 */
class AppException(
    val type: ErrorType,
    val detail: String? = null,
    cause: Throwable? = null,
) : Exception(detail ?: type.name, cause)
