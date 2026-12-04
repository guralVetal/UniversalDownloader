package app.yoinks.android.di

import app.yoinks.android.data.preferences.SettingsDataStore
import app.yoinks.android.data.repository.DownloadRepositoryImpl
import app.yoinks.android.data.repository.EngineRepositoryImpl
import app.yoinks.android.data.repository.MediaRepositoryImpl
import app.yoinks.android.data.storage.MediaStorage
import app.yoinks.android.data.storage.MediaStoreStorage
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.repository.EngineRepository
import app.yoinks.android.domain.repository.MediaRepository
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.downloader.engine.MediaEngine
import app.yoinks.android.downloader.manager.ConnectivityNetworkMonitor
import app.yoinks.android.downloader.manager.DownloadEvents
import app.yoinks.android.downloader.manager.NetworkMonitor
import app.yoinks.android.downloader.ytdlp.YtDlpEngine
import app.yoinks.android.service.AndroidDownloadEvents
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    /** Swap this binding to replace the download engine without touching UI or business logic. */
    @Binds abstract fun engine(impl: YtDlpEngine): MediaEngine
    @Binds abstract fun storage(impl: MediaStoreStorage): MediaStorage
    @Binds abstract fun settings(impl: SettingsDataStore): SettingsRepository
    @Binds abstract fun downloads(impl: DownloadRepositoryImpl): DownloadRepository
    @Binds abstract fun media(impl: MediaRepositoryImpl): MediaRepository
    @Binds abstract fun engineRepo(impl: EngineRepositoryImpl): EngineRepository
    @Binds abstract fun network(impl: ConnectivityNetworkMonitor): NetworkMonitor
    @Binds abstract fun events(impl: AndroidDownloadEvents): DownloadEvents
}
