package app.yoinks.android.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.DownloadBehavior
import app.yoinks.android.domain.model.ThemeMode
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoQuality
import app.yoinks.android.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsRepository {

    private val store = context.settingsDataStore

    override val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[THEME] = next.themeMode.name
            prefs[DYNAMIC_COLOR] = next.dynamicColor
            prefs[VIDEO_QUALITY] = next.defaultVideoQuality.name
            prefs[AUDIO_QUALITY] = next.defaultAudioQuality.name
            prefs[CONTAINER] = next.container.name
            prefs[BEHAVIOR] = next.behavior.name
            prefs[MAX_CONCURRENT] = next.maxConcurrentDownloads
                .coerceIn(AppSettings.MIN_CONCURRENT, AppSettings.MAX_CONCURRENT)
            prefs[NOTIFICATIONS] = next.notificationsEnabled
            prefs[AUTO_UPDATE] = next.autoUpdateEngine
            prefs[LAST_UPDATE_CHECK] = next.lastEngineUpdateCheck
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = enumOr(this[THEME], d.themeMode),
            dynamicColor = this[DYNAMIC_COLOR] ?: d.dynamicColor,
            defaultVideoQuality = enumOr(this[VIDEO_QUALITY], d.defaultVideoQuality),
            defaultAudioQuality = enumOr(this[AUDIO_QUALITY], d.defaultAudioQuality),
            container = enumOr(this[CONTAINER], d.container),
            behavior = enumOr(this[BEHAVIOR], d.behavior),
            maxConcurrentDownloads = (this[MAX_CONCURRENT] ?: d.maxConcurrentDownloads)
                .coerceIn(AppSettings.MIN_CONCURRENT, AppSettings.MAX_CONCURRENT),
            notificationsEnabled = this[NOTIFICATIONS] ?: d.notificationsEnabled,
            autoUpdateEngine = this[AUTO_UPDATE] ?: d.autoUpdateEngine,
            lastEngineUpdateCheck = this[LAST_UPDATE_CHECK] ?: d.lastEngineUpdateCheck,
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(value: String?, default: E): E =
        value?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: default

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val CONTAINER = stringPreferencesKey("container")
        val BEHAVIOR = stringPreferencesKey("behavior")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val AUTO_UPDATE = booleanPreferencesKey("auto_update_engine")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_engine_update_check")
    }
}
