package app.samehadaku.dl.presentation.stream

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.stream.StreamLinkPicker
import app.samehadaku.dl.data.stream.StreamPlaybackStore
import app.samehadaku.dl.domain.model.StreamHostLink
import app.samehadaku.dl.domain.model.StreamSource
import app.samehadaku.dl.domain.repository.SiteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StreamHostStatus { READY, RESOLVING, FAILED }

data class StreamHostOption(
    val link: StreamHostLink,
    val status: StreamHostStatus = StreamHostStatus.READY,
)

data class StreamUiState(
    val episodeUrl: String = "",
    val source: StreamSource? = null,
    val options: List<StreamHostOption> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val needsVerification: Boolean = false,
    val showEmbed: Boolean = false,
    val autoResolving: Boolean = false,
)

sealed interface StreamEvent {
    /** The session is in [StreamPlaybackStore]; open the player screen. */
    data object OpenPlayer : StreamEvent
}

/**
 * Loads the servers of one episode and resolves the one the user picks. The URL
 * arrives as the `url` navigation argument, so the screen never has to touch the
 * session store.
 */
@HiltViewModel
class StreamViewModel @Inject constructor(
    private val repository: SiteRepository,
    private val picker: StreamLinkPicker,
    private val playbackStore: StreamPlaybackStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val episodeUrl = savedStateHandle.get<String>("url").orEmpty()

    private val _state = MutableStateFlow(StreamUiState(episodeUrl = episodeUrl))
    val state: StateFlow<StreamUiState> = _state.asStateFlow()

    private val _events = Channel<StreamEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var resolvingLink: String? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(loading = true, error = null, needsVerification = false, showEmbed = false)
            }
            val source = try {
                repository.loadStreamSource(episodeUrl)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                _state.update {
                    it.copy(
                        loading = false,
                        needsVerification = true,
                        error = "Situs meminta verifikasi Cloudflare. Buka Pengaturan › " +
                            "Verifikasi Cloudflare, lalu coba lagi.",
                    )
                }
                return@launch
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Halaman episode tidak bisa dibaca.",
                    )
                }
                return@launch
            }

            if (source == null) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = "Halaman episode tidak bisa dibaca. Periksa koneksi " +
                            "internet atau buka tautannya di browser.",
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        loading = false,
                        source = source,
                        options = source.hosts.map { link -> StreamHostOption(link) },
                        error = null,
                    )
                }
            }
        }
    }

    /** Resolves one server and hands the result to the player. */
    fun play(link: StreamHostLink) {
        if (resolvingLink != null) return
        resolvingLink = link.url
        viewModelScope.launch {
            _state.update { current ->
                current.copy(options = current.options.map { option ->
                    if (option.link.url == link.url) {
                        option.copy(status = StreamHostStatus.RESOLVING)
                    } else {
                        option
                    }
                })
            }
            val playback = try {
                picker.resolve(link)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                null
            }
            resolvingLink = null
            if (playback == null) {
                _state.update { current ->
                    current.copy(
                        error = "${link.host.label} tidak bisa diputar. Pilih server lain.",
                        options = current.options.map { option ->
                            if (option.link.url == link.url) {
                                option.copy(status = StreamHostStatus.FAILED)
                            } else {
                                option
                            }
                        },
                    )
                }
                return@launch
            }
            playbackStore.open(
                StreamPlaybackStore.Session(
                    episodeUrl = episodeUrl,
                    mediaUrl = playback.url,
                    headers = playback.headers,
                    hostLabel = playback.host.label,
                    title = episodeTitle(),
                ),
            )
            _state.update { it.copy(error = null) }
            _events.send(StreamEvent.OpenPlayer)
        }
    }

    /** Plays the server the settings point at, falling back to the next one. */
    fun playBest() {
        val options = _state.value.options
        if (options.isEmpty() || resolvingLink != null) return
        val candidates = options.map { it.link }.take(AUTO_ATTEMPTS)
        resolvingLink = candidates.first().url
        _state.update { it.copy(autoResolving = true, error = null) }
        viewModelScope.launch {
            for (link in candidates) {
                val playback = try {
                    picker.resolve(link)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    null
                }
                if (playback != null) {
                    resolvingLink = null
                    _state.update { it.copy(autoResolving = false) }
                    playbackStore.open(
                        StreamPlaybackStore.Session(
                            episodeUrl = episodeUrl,
                            mediaUrl = playback.url,
                            headers = playback.headers,
                            hostLabel = playback.host.label,
                            title = episodeTitle(),
                        ),
                    )
                    _events.send(StreamEvent.OpenPlayer)
                    return@launch
                }
            }
            resolvingLink = null
            _state.update {
                it.copy(
                    autoResolving = false,
                    error = "Belum ada server yang bisa diputar. Coba server lain atau buka di browser.",
                )
            }
        }
    }

    fun showEmbed(on: Boolean) {
        _state.update { it.copy(showEmbed = on) }
    }

    /** `one-piece-episode-1100` -> `One Piece Episode 1100`. */
    private fun episodeTitle(): String {
        val segment = episodeUrl.substringBefore('?').trim('/').substringAfterLast('/')
        if (segment.isBlank()) return "Streaming"
        return Names.fromSlug(segment)
    }

    val subtitle: String
        get() = _state.value.options.size.takeIf { it > 0 }?.let { "$it server tersedia" }
            ?: episodeUrl.takeIf { it.isNotBlank() }?.let { UrlUtils.hostOf(it) }
            ?: "Streaming"

    private companion object {
        const val AUTO_ATTEMPTS = 3
    }
}
