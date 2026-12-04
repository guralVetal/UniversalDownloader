package app.yoinks.android.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yoinks.android.BuildConfig
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.AppSettings
import app.yoinks.android.domain.model.EngineUpdateResult
import app.yoinks.android.domain.model.EngineVersions
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.repository.EngineRepository
import app.yoinks.android.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface SettingsEvent {
    data class UpdateResult(val result: EngineUpdateResult) : SettingsEvent
    data class Error(val type: ErrorType) : SettingsEvent
    data object LogCleared : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val engine: EngineRepository,
    private val logger: AppLogger,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _versions = MutableStateFlow<EngineVersions?>(null)
    val versions: StateFlow<EngineVersions?> = _versions.asStateFlow()

    private val _updating = MutableStateFlow(false)
    val updating: StateFlow<Boolean> = _updating.asStateFlow()

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    init {
        loadVersions(refresh = false)
    }

    private fun loadVersions(refresh: Boolean) = viewModelScope.launch {
        runCatching { engine.versions(refresh) }
            .onSuccess { _versions.value = it }
            .onFailure { logger.w(TAG, "could not read versions", it) }
    }

    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        settingsRepository.update(transform)
    }

    fun checkForEngineUpdate() = viewModelScope.launch {
        if (_updating.value) return@launch
        _updating.value = true
        try {
            val result = engine.update()
            _events.send(SettingsEvent.UpdateResult(result))
            loadVersions(refresh = true)
        } catch (e: AppException) {
            _events.send(SettingsEvent.Error(e.type))
        } finally {
            _updating.value = false
        }
    }

    fun logFile(): File = logger.logFile

    fun clearLog() = viewModelScope.launch {
        logger.clear()
        _events.send(SettingsEvent.LogCleared)
    }

    private companion object {
        const val TAG = "Settings"
    }
}
