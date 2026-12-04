package app.yoinks.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.repository.DownloadRepository
import app.yoinks.android.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    downloads: DownloadRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val activeDownloads: StateFlow<Int> = downloads.activeCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
