package app.yoinks.android.core.common

import javax.inject.Qualifier

/** Long-lived scope tied to the application process (downloads, engine init). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
