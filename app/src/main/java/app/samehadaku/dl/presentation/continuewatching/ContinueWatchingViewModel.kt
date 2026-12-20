package app.samehadaku.dl.presentation.continuewatching

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.playback.PlaybackProgress
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.domain.repository.SiteRepository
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
    private val coverRepository: AnimeCoverRepository,
    private val storage: StorageWriter,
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
                val items = ContinueWatchingPolicy.items(repaired, limit = PAGE_LIMIT)
                val keys = items.map { it.key }.toSet()
                _state.update { current ->
                    current.copy(
                        loading = false,
                        items = items,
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
     * Finds and opens the next episode of the same anime. Downloads are looked up
     * in the anime folder; streams ask the site for the series episode list.
     */
    fun playNext(item: ContinueWatchingItem) {
        if (_state.value.busyKey != null) return
        _state.update { it.copy(busyKey = item.key) }
        viewModelScope.launch {
            val event = runCatching {
                if (item.isStream) {
                    nextStream(item.progress)
                } else {
                    nextDownload(item.progress)
                }
            }.getOrNull()
            _state.update { it.copy(busyKey = null) }
            if (event != null) {
                _events.send(event)
            } else {
                _messages.send(
                    if (item.isStream) {
                        "Episode berikutnya belum tersedia di daftar episode."
                    } else {
                        "Episode berikutnya tidak ditemukan di folder ${item.title}."
                    },
                )
            }
        }
    }

    private suspend fun nextStream(progress: PlaybackProgress): ContinueWatchingEvent? {
        val playlist = siteRepository.loadStreamPlaylist(progress.episodeUrl)
        val nextUrl = ContinueWatchingPolicy.nextStreamUrl(playlist, progress.episodeUrl)
            ?: return null
        return ContinueWatchingEvent.PlayStream(nextUrl)
    }

    private suspend fun nextDownload(progress: PlaybackProgress): ContinueWatchingEvent? {
        val folders = storage.scanCollections()
        val folder = folders.firstOrNull { it.name == progress.folderName }
            ?: folders.firstOrNull {
                Names.normalizedAnimeKey(it.name) == Names.normalizedAnimeKey(progress.folderName)
            }
            ?: return null
        val nextFile = ContinueWatchingPolicy.nextDownloadFile(
            folder.files.map { file -> file.name },
            progress.fileName,
        ) ?: return null
        return ContinueWatchingEvent.PlayFile(folder.name, nextFile)
    }

    /** Drops one anime row from the watch history; episode files stay on disk. */
    fun remove(item: ContinueWatchingItem) {
        viewModelScope.launch {
            runCatching { clear(item) }
            _messages.send("${item.title} dihapus dari Lanjut Nonton.")
        }
    }

    /** Drops every row from the watch history; episode files stay on disk. */
    fun clearAll() {
        val items = _state.value.items
        if (items.isEmpty()) return
        viewModelScope.launch {
            runCatching { items.forEach { item -> clear(item) } }
            _messages.send("Semua riwayat Lanjut Nonton dihapus.")
        }
    }

    private suspend fun clear(item: ContinueWatchingItem) {
        if (item.isStream) {
            positions.clear(PlaybackPositionStore.STREAM_FOLDER, item.progress.episodeUrl)
        } else {
            positions.clear(item.progress.folderName, item.progress.fileName)
        }
    }

    private companion object {
        const val PAGE_LIMIT = 50
    }
}
