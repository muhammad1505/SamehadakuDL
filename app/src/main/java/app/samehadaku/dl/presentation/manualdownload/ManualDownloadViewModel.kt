package app.samehadaku.dl.presentation.manualdownload

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SessionStore
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.CloudflareSession
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.usecase.DetectEpisodesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ManualDownloadUiState(
    val url: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val needsVerification: Boolean = false,
    val recentUrls: List<String> = emptyList(),
)

sealed interface ManualDownloadEvent {
    data object OpenEpisodes : ManualDownloadEvent
    data object OpenQuality : ManualDownloadEvent
}

/**
 * Link composer that used to sit at the bottom of Beranda. Keeping it on its own
 * screen leaves the home feed clean while still accepting a single link, a list
 * page, or a link shared from another app.
 */
@HiltViewModel
class ManualDownloadViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val detectEpisodes: DetectEpisodesUseCase,
    private val settings: SettingsRepository,
    private val sessionStore: SessionStore,
    private val cloudflareSession: CloudflareSession,
) : ViewModel() {

    private val _state = MutableStateFlow(ManualDownloadUiState())
    val state: StateFlow<ManualDownloadUiState> = _state.asStateFlow()

    private val _events = Channel<ManualDownloadEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            settings.recentUrls.collect { urls ->
                _state.update { it.copy(recentUrls = urls) }
            }
        }
        val shared = savedStateHandle.get<String>("url")?.trim().orEmpty()
        if (shared.isNotBlank()) {
            _state.update { it.copy(url = shared) }
            detect()
        }
    }

    fun onUrlChange(value: String) {
        _state.update { it.copy(url = value, error = null, needsVerification = false) }
    }

    fun useRecent(url: String) {
        _state.update { it.copy(url = url, error = null, needsVerification = false) }
        detect()
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun detect() {
        val raw = _state.value.url.trim()
        if (raw.isBlank()) {
            _state.update { it.copy(error = "Tempel URL Samehadaku atau Kuramanime dulu, ya.") }
            return
        }
        if (_state.value.loading) return

        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { cloudflareSession.restore() }
            try {
                val result = detectEpisodes(raw)
                if (result.episodes.isEmpty()) {
                    throw IllegalStateException("Tidak ada episode yang terdeteksi.")
                }
                sessionStore.saveDetection(result)
                settings.addRecentUrl(result.sourceUrl)
                _state.update {
                    it.copy(
                        loading = false,
                        needsVerification = false,
                        url = "",
                    )
                }
                _events.send(
                    if (result.isListPage) {
                        ManualDownloadEvent.OpenEpisodes
                    } else {
                        ManualDownloadEvent.OpenQuality
                    },
                )
            } catch (verification: NeedsVerificationException) {
                sessionStore.pendingVerificationUrl =
                    verification.pageUrl.ifBlank { UrlUtils.normalizeInput(raw) }
                _state.update {
                    it.copy(loading = false, needsVerification = true, error = null)
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Gagal mendeteksi episode.",
                    )
                }
            }
        }
    }

    fun prepareVerification() {
        val raw = _state.value.url.trim()
        if (raw.isNotBlank()) {
            sessionStore.pendingVerificationUrl = UrlUtils.normalizeInput(raw)
        }
    }

    fun onVerifiedReturned() {
        _state.update { it.copy(needsVerification = false) }
        if (_state.value.url.isNotBlank()) detect()
    }

    fun removeRecentUrl(url: String) {
        viewModelScope.launch { runCatching { settings.removeRecentUrl(url) } }
    }

    fun clearRecentUrls() {
        viewModelScope.launch { runCatching { settings.clearRecentUrls() } }
    }
}
