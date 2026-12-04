package app.yoinks.android.ui.common

import androidx.annotation.StringRes
import app.yoinks.android.R
import app.yoinks.android.domain.model.ErrorType

@StringRes
fun errorMessageRes(type: ErrorType?): Int = when (type) {
    ErrorType.INVALID_URL -> R.string.error_invalid_url
    ErrorType.UNSUPPORTED_SITE -> R.string.error_unsupported_site
    ErrorType.UNAVAILABLE -> R.string.error_unavailable
    ErrorType.PRIVATE -> R.string.error_private
    ErrorType.AUTH_REQUIRED -> R.string.error_auth_required
    ErrorType.DRM_PROTECTED -> R.string.error_drm
    ErrorType.GEO_RESTRICTED -> R.string.error_geo
    ErrorType.LIVE_NOT_SUPPORTED -> R.string.error_live
    ErrorType.NETWORK -> R.string.error_network
    ErrorType.RATE_LIMITED -> R.string.error_rate_limited
    ErrorType.EXTRACTION_FAILED -> R.string.error_extraction
    ErrorType.FORMAT_UNAVAILABLE -> R.string.error_format_unavailable
    ErrorType.INSUFFICIENT_STORAGE -> R.string.error_storage
    ErrorType.STORAGE_WRITE_FAILED -> R.string.error_storage_write
    ErrorType.FFMPEG_FAILED -> R.string.error_ffmpeg
    ErrorType.ENGINE_NOT_READY -> R.string.error_engine
    ErrorType.ENGINE_UPDATE_FAILED -> R.string.error_engine_update
    ErrorType.CANCELLED -> R.string.error_cancelled
    ErrorType.INTERRUPTED -> R.string.error_interrupted
    ErrorType.UNKNOWN, null -> R.string.error_unknown
}
