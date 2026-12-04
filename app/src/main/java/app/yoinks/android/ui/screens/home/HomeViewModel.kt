package app.yoinks.android.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yoinks.android.core.common.SharedLinkBus
import app.yoinks.android.core.logging.AppLogger
import app.yoinks.android.core.util.PlatformDetector
import app.yoinks.android.core.util.UrlParser
import app.yoinks.android.domain.model.AppException
import app.yoinks.android.domain.model.AudioOption
import app.yoinks.android.domain.model.DetectedSource
import app.yoinks.android.domain.model.DownloadBehavior
import app.yoinks.android.domain.model.EngineState
import app.yoinks.android.domain.model.ErrorType
import app.yoinks.android.domain.model.FormatOptions
import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoOption
import app.yoinks.android.domain.repository.EngineRepository
import app.yoinks.android.domain.repository.SettingsRepository
import app.yoinks.android.domain.usecase.BuildFormatOptionsUseCase
import app.yoinks.android.domain.usecase.FormatOptionsBuilder
import app.yoinks.android.domain.usecase.GetMediaInfoUseCase
import app.yoinks.android.domain.usecase.StartDownloadUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PickerTab { VIDEO, AUDIO }

data class UiError(val type: ErrorType, val detail: String? = null)

data class HomeUiState(
    val url: String = "",
    val detected: DetectedSource? = null,
    val isLinkValid: Boolean = false,
    val loading: Boolean = false,
    val error: UiError? = null,
    val info: MediaInfo? = null,
    val options: FormatOptions? = null,
    val tab: PickerTab = PickerTab.VIDEO,
    val selectedVideo: VideoOption? = null,
    val selectedAudio: AudioOption? = null,
    val container: VideoContainer = VideoContainer.MP4,
    val engine: EngineState = EngineState.NotInitialized,
    val ytDlpVersion: String? = null,
    val extractorCount: Int? = null,
    val starting: Boolean = false,
) {
    val showPicker: Boolean get() = info != null && options != null
}

sealed interface HomeEvent {
    data class Queued(val id: Long) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getMediaInfo: GetMediaInfoUseCase,
    private val buildOptions: BuildFormatOptionsUseCase,
    private val startDownload: StartDownloadUseCase,
    private val settings: SettingsRepository,
    private val engine: EngineRepository,
    private val sharedLinks: SharedLinkBus,
    private val logger: AppLogger,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch {
            engine.state.collect { s ->
                _state.update {
                    it.copy(engine = s, ytDlpVersion = (s as? EngineState.Ready)?.ytDlpVersion ?: it.ytDlpVersion)
                }
            }
        }
        viewModelScope.launch {
            // Shared from another app: fill in the link and fetch formats right away.
            sharedLinks.pending.filterNotNull().collect {
                sharedLinks.consume()?.let { text ->
                    onUrlChange(UrlParser.extract(text) ?: text)
                    fetch()
                }
            }
        }
        viewModelScope.launch {
            // Exact extractor count of the installed yt-dlp, for the "supported sites" note.
            // Recomputed whenever the installed yt-dlp changes (e.g. after an auto-update).
            engine.state.filterIsInstance<EngineState.Ready>().map { it.ytDlpVersion }.distinctUntilChanged()
                .collectLatest {
                    runCatching { engine.versions() }.onSuccess { v ->
                        _state.update { it.copy(extractorCount = v.extractorCount ?: it.extractorCount) }
                    }
                }
        }
    }

    fun onUrlChange(value: String) {
        val url = UrlParser.extract(value)
        _state.update {
            it.copy(
                url = value,
                isLinkValid = url != null,
                detected = url?.let(PlatformDetector::detect),
                error = null,
            )
        }
    }

    fun onPaste(clipboardText: String?) {
        if (clipboardText.isNullOrBlank()) return
        onUrlChange(UrlParser.extract(clipboardText) ?: clipboardText.trim())
    }

    fun clear() {
        fetchJob?.cancel()
        _state.update { HomeUiState(engine = it.engine, ytDlpVersion = it.ytDlpVersion, extractorCount = it.extractorCount) }
    }

    fun fetch() {
        val input = _state.value.url
        if (UrlParser.extract(input) == null) {
            _state.update { it.copy(error = UiError(ErrorType.INVALID_URL)) }
            return
        }
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, info = null, options = null) }
            try {
                val info = getMediaInfo(input)
                val s = settings.current()
                val options = buildOptions(info, s.container)
                val video = FormatOptionsBuilder.defaultVideo(options.video, s.defaultVideoQuality)
                val audio = FormatOptionsBuilder.defaultAudio(options.audio, s.defaultAudioQuality)
                _state.update {
                    it.copy(
                        loading = false,
                        info = info,
                        options = options,
                        container = s.container,
                        selectedVideo = video,
                        selectedAudio = audio,
                        tab = if (options.hasVideo) PickerTab.VIDEO else PickerTab.AUDIO,
                    )
                }
                when (s.behavior) {
                    DownloadBehavior.AUTO_VIDEO -> if (video != null) download() else if (audio != null) selectTab(PickerTab.AUDIO)
                    DownloadBehavior.AUTO_AUDIO -> if (audio != null) { selectTab(PickerTab.AUDIO); download() }
                    DownloadBehavior.ASK -> Unit
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(loading = false) }
                throw e
            } catch (e: AppException) {
                _state.update { it.copy(loading = false, error = UiError(e.type, e.detail)) }
            } catch (e: Exception) {
                logger.e(TAG, "unexpected fetch failure", e)
                _state.update { it.copy(loading = false, error = UiError(ErrorType.UNKNOWN, e.message)) }
            }
        }
    }

    fun cancelFetch() {
        fetchJob?.cancel()
        _state.update { it.copy(loading = false) }
    }

    fun dismissPicker() = _state.update { it.copy(info = null, options = null) }

    fun selectTab(tab: PickerTab) = _state.update { it.copy(tab = tab) }
    fun selectVideo(option: VideoOption) = _state.update { it.copy(selectedVideo = option) }
    fun selectAudio(option: AudioOption) = _state.update { it.copy(selectedAudio = option) }

    fun download() {
        val s = _state.value
        val info = s.info ?: return
        if (s.starting) return
        viewModelScope.launch {
            _state.update { it.copy(starting = true) }
            try {
                val id = when (s.tab) {
                    PickerTab.VIDEO -> s.selectedVideo?.let { startDownload.video(info, it, s.container) }
                    PickerTab.AUDIO -> s.selectedAudio?.let { startDownload.audio(info, it) }
                } ?: return@launch
                _events.send(HomeEvent.Queued(id))
                // Ready for the next link.
                _state.update {
                    HomeUiState(engine = it.engine, ytDlpVersion = it.ytDlpVersion, extractorCount = it.extractorCount)
                }
            } catch (e: AppException) {
                _state.update { it.copy(error = UiError(e.type, e.detail)) }
            } finally {
                _state.update { it.copy(starting = false) }
            }
        }
    }

    fun retryEngine() {
        viewModelScope.launch { runCatching { engine.ensureReady() } }
    }

    private companion object {
        const val TAG = "Home"
    }
}
