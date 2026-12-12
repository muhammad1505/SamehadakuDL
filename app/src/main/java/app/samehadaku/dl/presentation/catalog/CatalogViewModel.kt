package app.samehadaku.dl.presentation.catalog

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SessionStore
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.data.repository.CatalogRepository
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val mode: CatalogMode = CatalogMode.LATEST,
    val items: List<AnimeSearchResult> = emptyList(),
    val covers: Map<String, Bitmap?> = emptyMap(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val page: Int = 0,
    val endReached: Boolean = false,
    /** null shows both sites; a site name filters the merged list. */
    val source: String? = null,
)

sealed interface CatalogEvent {
    data object OpenDetail : CatalogEvent
}

@HiltViewModel
class CatalogViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogRepository,
    private val coverRepository: AnimeCoverRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    private val initialMode = CatalogMode.entries
        .firstOrNull { it.name == savedStateHandle.get<String>("mode") }
        ?: CatalogMode.LATEST

    private val _state = MutableStateFlow(CatalogUiState(mode = initialMode))
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    private val _events = Channel<CatalogEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var generation = 0

    init {
        load(initialMode)
    }

    fun selectMode(mode: CatalogMode) {
        if (mode == _state.value.mode && _state.value.items.isNotEmpty()) return
        load(mode)
    }

    fun retry() = load(_state.value.mode)

    fun selectSource(source: String?) {
        _state.update { it.copy(source = source) }
    }

    private fun load(mode: CatalogMode) {
        loadJob?.cancel()
        generation++
        val current = generation
        _state.value = CatalogUiState(mode = mode, source = _state.value.source)
        loadJob = viewModelScope.launch {
            runCatching { repository.load(mode, page = 1) }
                .onSuccess { items ->
                    if (current != generation) return@onSuccess
                    _state.update {
                        it.copy(
                            items = items,
                            loading = false,
                            page = 1,
                            endReached = items.isEmpty(),
                            error = null,
                        )
                    }
                    loadCovers(items, current)
                }
                .onFailure { error ->
                    if (current != generation) return@onFailure
                    _state.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Katalog belum bisa dimuat.",
                        )
                    }
                }
        }
    }

    fun loadMore() {
        val snapshot = _state.value
        if (snapshot.loading || snapshot.loadingMore || snapshot.endReached) return
        val nextPage = snapshot.page + 1
        val current = generation
        _state.update { it.copy(loadingMore = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.load(snapshot.mode, page = nextPage) }
                .onSuccess { items ->
                    if (current != generation) return@onSuccess
                    val merged = (_state.value.items + items).distinctBy { it.slug }
                    _state.update {
                        it.copy(
                            items = merged,
                            loadingMore = false,
                            page = nextPage,
                            endReached = items.isEmpty(),
                        )
                    }
                    loadCovers(items, current)
                }
                .onFailure { error ->
                    if (current != generation) return@onFailure
                    _state.update {
                        it.copy(
                            loadingMore = false,
                            error = error.message ?: "Halaman berikutnya gagal dimuat.",
                        )
                    }
                }
        }
    }

    fun open(item: AnimeSearchResult) {
        sessionStore.selectedSearchResult = item
        _events.trySend(CatalogEvent.OpenDetail)
    }

    private fun loadCovers(items: List<AnimeSearchResult>, current: Int) {
        items.forEach { item ->
            if (_state.value.covers.containsKey(item.slug)) return@forEach
            viewModelScope.launch {
                val cover = item.imageUrl
                    ?.let { url ->
                        coverRepository.loadImage(url, referer = item.url, slug = item.slug)
                    }
                    ?: coverRepository.load(item.slug)
                if (current != generation) return@launch
                _state.update { state ->
                    state.copy(covers = state.covers + (item.slug to cover))
                }
            }
        }
    }

}
