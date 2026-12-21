package app.samehadaku.dl.presentation.continuewatching

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.playback.PlaybackProgress
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.domain.repository.SiteRepository
import app.samehadaku.dl.domain.usecase.ContinueWatchingPlayTarget
import app.samehadaku.dl.domain.usecase.ResolveContinueWatchingPlayUseCase
import app.samehadaku.dl.presentation.util.loadContinueCover
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContinueWatchingUiState(
    val loading: Boolean = true,
    val items: List<ContinueWatchingItem> = emptyList(),
    val hasStoredHistory: Boolean = false,
    val covers: Map<String, Bitmap?> = emptyMap(),
    /** Anime whose next episode is being looked up right now. */
    val busyKey: String? = null,
) {
    val count: Int get() = items.size
}

sealed interface ContinueWatchingEvent {
    data class PlayFile(val folderName: String, val fileName: String) : ContinueWatchingEvent
    data class PlayStream(val episodeUrl: String) : ContinueWatchingEvent
}

@HiltViewModel
class ContinueWatchingViewModel @Inject constructor(
    private val positions: PlaybackPositionStore,
    private val resolveContinueWatchingPlay: ResolveContinueWatchingPlayUseCase,
    private val coverRepository: AnimeCoverRepository,
    private val siteRepository: SiteRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ContinueWatchingUiState())
    val state: StateFlow<ContinueWatchingUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val _events = Channel<ContinueWatchingEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val coverRequests = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            positions.recent().collect { history ->
                val repaired = history.map { progress ->
                    if (progress.isStream) {
                        progress.copy(title = StreamTitles.of(progress.episodeUrl, progress.title))
                    } else {
                        progress
                    }
                }
                val items = ContinueWatchingPolicy.items(
                    repaired,
                    limit = PAGE_LIMIT,
                    maxAgeMs = ContinueWatchingPolicy.MAX_HISTORY_AGE_MS,
                )
                val keys = items.map { it.key }.toSet()
                _state.update { current ->
                    current.copy(
                        loading = false,
                        items = items,
                        hasStoredHistory = history.isNotEmpty(),
                        covers = current.covers.filterKeys { it in keys },
                    )
                }
                items.forEach { item ->
                    if (item.key in _state.value.covers || !coverRequests.add(item.key)) {
                        return@forEach
                    }
                    viewModelScope.launch {
                        val cover = runCatching {
                            coverRepository.loadContinueCover(item.progress)
                        }.getOrNull()
                        _state.update { current ->
                            if (current.items.none { it.key == item.key }) {
                                current
                            } else {
                                current.copy(covers = current.covers + (item.key to cover))
                            }
                        }
                        coverRequests.remove(item.key)
                    }
                }
            }
        }
    }

    /**
     * Cleans up rows whose downloaded episode is gone and has no next episode.
     * Runs whenever the page becomes visible, so stale cards vanish without a tap.
     */
    fun pruneStale() {
        viewModelScope.launch {
            runCatching { resolveContinueWatchingPlay.pruneStale() }
        }
    }

    /**
     * Opens an entry from "Lanjut Nonton". If the downloaded file was already
     * removed, the next episode is played when one exists; otherwise the stale
     * entry is deleted.
     */
    fun open(item: ContinueWatchingItem) {
        if (item.isStream) {
            _events.trySend(ContinueWatchingEvent.PlayStream(item.progress.episodeUrl))
            return
        }
        if (_state.value.busyKey != null) return
        _state.update { it.copy(busyKey = item.key) }
        viewModelScope.launch {
            val target = runCatching { resolveContinueWatchingPlay(item.progress) }.getOrNull()
            _state.update { it.copy(busyKey = null) }
            when (target) {
                is ContinueWatchingPlayTarget.Play -> _events.send(
                    ContinueWatchingEvent.PlayFile(target.folderName, target.fileName),
                )

                is ContinueWatchingPlayTarget.Removed -> _messages.send(
                    "${target.title} dihapus dari Lanjut Nonton karena tidak ada episode berikutnya.",
                )

                null -> _events.send(
                    ContinueWatchingEvent.PlayFile(
                        item.progress.folderName,
                        item.progress.fileName,
                    ),
                )
            }
        }
    }

    /**
     * Finds and opens the next episode of the same anime. Downloads are looked up
     * in the anime folder; streams ask the site for the series episode list. If
     * the current download is gone and there is no next episode, its stale
     * history entry is removed.
     */
    fun playNext(item: ContinueWatchingItem) {
        if (_state.value.busyKey != null) return
        _state.update { it.copy(busyKey = item.key) }
        viewModelScope.launch {
            if (item.isStream) {
                val nextUrl = runCatching { nextStream(item.progress) }.getOrNull()
                _state.update { it.copy(busyKey = null) }
                if (nextUrl != null) {
                    _events.send(ContinueWatchingEvent.PlayStream(nextUrl))
                } else {
                    _messages.send("Episode berikutnya belum tersedia di daftar episode.")
                }
                return@launch
            }
            val target = runCatching { resolveContinueWatchingPlay.next(item.progress) }
                .getOrNull()
            _state.update { it.copy(busyKey = null) }
            when (target) {
                is ContinueWatchingPlayTarget.Play -> _events.send(
                    ContinueWatchingEvent.PlayFile(target.folderName, target.fileName),
                )

                is ContinueWatchingPlayTarget.Removed -> _messages.send(
                    "${target.title} dihapus dari Lanjut Nonton karena tidak ada episode berikutnya.",
                )

                null -> _messages.send(
                    "Episode berikutnya tidak ditemukan di folder ${item.title}.",
                )
            }
        }
    }

    private suspend fun nextStream(progress: PlaybackProgress): String? {
        val playlist = siteRepository.loadStreamPlaylist(progress.episodeUrl)
        return ContinueWatchingPolicy.nextStreamUrl(playlist, progress.episodeUrl)
    }

    /** Drops the anime's whole watch history; episode files stay on disk. */
    fun remove(item: ContinueWatchingItem) {
        viewModelScope.launch {
            runCatching { positions.clearAnime(item.key) }
            _messages.send("${item.title} dihapus dari Lanjut Nonton.")
        }
    }

    /** Drops all visible and hidden watch history; episode files stay on disk. */
    fun clearAll() {
        if (!_state.value.hasStoredHistory) return
        viewModelScope.launch {
            runCatching { positions.clearAll() }
            _messages.send("Semua riwayat Lanjut Nonton dihapus.")
        }
    }

    private companion object {
        const val PAGE_LIMIT = 50
    }
}
