package app.samehadaku.dl.presentation.continuewatching

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.repository.AnimeCoverRepository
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
) {
    val count: Int get() = items.size
}

@HiltViewModel
class ContinueWatchingViewModel @Inject constructor(
    private val positions: PlaybackPositionStore,
    private val coverRepository: AnimeCoverRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ContinueWatchingUiState())
    val state: StateFlow<ContinueWatchingUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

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
