package app.samehadaku.dl.presentation.stream

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.domain.model.StreamSource
import app.samehadaku.dl.domain.repository.SiteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StreamUiState(
    val episodeUrl: String = "",
    val source: StreamSource? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val needsVerification: Boolean = false,
)

/**
 * Resolves the player of one episode. The URL arrives as the `url` navigation
 * argument, so the screen never has to touch the session store.
 */
@HiltViewModel
class StreamViewModel @Inject constructor(
    private val repository: SiteRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val episodeUrl = savedStateHandle.get<String>("url").orEmpty()

    private val _state = MutableStateFlow(StreamUiState(episodeUrl = episodeUrl))
    val state: StateFlow<StreamUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(loading = true, error = null, needsVerification = false)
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
                _state.update { it.copy(loading = false, source = source, error = null) }
            }
        }
    }

    /** The host actually being streamed, or the episode page host as a fallback. */
    val subtitle: String
        get() = _state.value.source?.hostLabel?.let { "Server $it" }
            ?: episodeUrl.takeIf { it.isNotBlank() }?.let { UrlUtils.hostOf(it) }
            ?: "Tanpa unduhan"
}
