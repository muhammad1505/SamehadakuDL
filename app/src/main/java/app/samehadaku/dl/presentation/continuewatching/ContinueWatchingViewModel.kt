package app.samehadaku.dl.presentation.continuewatching

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.playback.ContinueWatchingAvailability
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
    private val continueAvailability: ContinueWatchingAvailability,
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
    private var continueHistory: List<PlaybackProgress> = emptyList()
    private val missingContinueFiles = mutableSetOf<String>()
    private val checkedContinueFiles = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            positions.recent().collect { history ->
                continueHistory = history.map { progress ->
                    if (progress.isStream) {
                        progress.copy(title = StreamTitles.of(progress.episodeUrl, progress.title))
                    } else {
                        progress
                    }
                }
                publishContinueWatching()
            }
        }
    }

    /**
     * Rebuilds the list from the latest history and hides downloads whose file
     * was removed, so a deleted episode is not offered for playback.
     */
    private fun publishContinueWatching() {
        val available = continueHistory.filterNot { progress ->
            !progress.isStream &&
                SmartStoragePolicy.key(progress.folderName, progress.fileName) in
                    missingContinueFiles
        }
        val items = ContinueWatchingPolicy.items(
            available,
            limit = PAGE_LIMIT,
            maxAgeMs = ContinueWatchingPolicy.MAX_HISTORY_AGE_MS,
        )
        val keys = items.map { it.key }.toSet()
        _state.update { current ->
            current.copy(
                loading = false,
                items = items,
                hasStoredHistory = available.isNotEmpty(),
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
        checkContinueWatchingFiles(items)
    }

    /**
     * Checks the visible downloads only. A missing file is hidden in memory
     * without erasing the stored position, so a temporarily unavailable folder
     * does not destroy the watch history.
     */
    private fun checkContinueWatchingFiles(items: List<ContinueWatchingItem>) {
        val targets = items.asSequence()
            .filterNot { it.isStream }
            .map { it.progress }
            .filter { progress ->
                SmartStoragePolicy.key(progress.folderName, progress.fileName) !in
                    checkedContinueFiles
            }
            .toList()
        if (targets.isEmpty()) return
        targets.forEach { progress ->
            checkedContinueFiles += SmartStoragePolicy.key(progress.folderName, progress.fileName)
        }
        viewModelScope.launch {
            val missing = runCatching { continueAvailability.missingKeys(targets) }
                .getOrDefault(emptySet())
            if (missing.isNotEmpty() && missingContinueFiles.addAll(missing)) {
                publishContinueWatching()
            }
        }
    }

    /** Rechecks files when the screen returns to the foreground. */
    fun refreshAvailability() {
        checkedContinueFiles.clear()
        missingContinueFiles.clear()
        publishContinueWatching()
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
