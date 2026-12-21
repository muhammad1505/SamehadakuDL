package app.samehadaku.dl.presentation.home

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.ReleaseSchedulePolicy
import app.samehadaku.dl.core.SessionStore
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.calendar.ReleaseScheduleCache
import app.samehadaku.dl.data.download.DownloadQueue
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.network.CloudflareSession
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.notifications.NotificationRepository
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.data.repository.CatalogRepository
import app.samehadaku.dl.data.repository.KuramanimeRepository
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.SourceSite
import app.samehadaku.dl.domain.repository.SiteRepository
import app.samehadaku.dl.domain.usecase.ContinueWatchingPlayTarget
import app.samehadaku.dl.domain.usecase.DetectEpisodesUseCase
import app.samehadaku.dl.domain.usecase.ResolveContinueWatchingPlayUseCase
import app.samehadaku.dl.presentation.util.loadContinueCover
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val url: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val recentUrls: List<String> = emptyList(),
    val needsVerification: Boolean = false,
    val unreadNotifications: Int = 0,
    val announcement: String? = null,
    val catalog: List<AnimeSearchResult> = emptyList(),
    val catalogCovers: Map<String, Bitmap?> = emptyMap(),
    val catalogLoading: Boolean = true,
    val catalogError: String? = null,
    val activeDownload: DownloadTask? = null,
    /** One row per anime, newest stopped episode first; not the newest download. */
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val continueCovers: Map<String, Bitmap?> = emptyMap(),
    /** Anime airing today in the weekly schedule; empty when none or not loaded. */
    val todayReleases: List<ReleaseScheduleItem> = emptyList(),
)

sealed interface HomeEvent {
    data object OpenEpisodes : HomeEvent
    data object OpenQuality : HomeEvent
    data object OpenDetail : HomeEvent
    data class PlayFile(val folderName: String, val fileName: String) : HomeEvent
    data class PlayStream(val episodeUrl: String) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val detectEpisodes: DetectEpisodesUseCase,
    private val settings: SettingsRepository,
    private val sessionStore: SessionStore,
    private val cloudflareSession: CloudflareSession,
    private val notifications: NotificationRepository,
    private val siteRepository: SiteRepository,
    private val catalogRepository: CatalogRepository,
    private val coverRepository: AnimeCoverRepository,
    private val queue: DownloadQueue,
    private val positions: PlaybackPositionStore,
    private val resolveContinueWatchingPlay: ResolveContinueWatchingPlayUseCase,
    private val scheduleCache: ReleaseScheduleCache,
    private val kuramanimeRepository: KuramanimeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var catalogGeneration = 0
    private var continueOpenBusy = false
    private val continueCoverRequests = mutableSetOf<String>()
    private val scheduleBySite = mutableMapOf<SourceSite, List<ReleaseScheduleItem>>()

    init {
        viewModelScope.launch {
            settings.recentUrls.collect { urls ->
                _state.update { it.copy(recentUrls = urls) }
            }
        }
        viewModelScope.launch {
            notifications.unreadCount.collect { count ->
                _state.update { it.copy(unreadNotifications = count) }
            }
        }
        viewModelScope.launch {
            queue.tasks.collect { tasks ->
                val active = tasks.firstOrNull { it.state == DownloadState.DOWNLOADING }
                    ?: tasks.firstOrNull { it.state.isActive }
                    ?: tasks.firstOrNull { it.state == DownloadState.PAUSED }
                _state.update { current -> current.copy(activeDownload = active) }
            }
        }
        // "Lanjut Nonton" follows the real watch history collected by the player, so a
        // freshly downloaded episode never replaces the one being watched. Episodes
        // are grouped per anime title, newest first.
        viewModelScope.launch {
            positions.recent().collect { history ->
                // Older builds could only read the last URL segment, so a
                // Kuramanime episode was stored as "24". Deriving the title
                // again from the page URL repairs the row without a rewatch.
                val repaired = history.map { progress ->
                    if (progress.isStream) {
                        progress.copy(title = StreamTitles.of(progress.episodeUrl, progress.title))
                    } else {
                        progress
                    }
                }
                val items = ContinueWatchingPolicy.items(
                    repaired,
                    maxAgeMs = ContinueWatchingPolicy.MAX_HISTORY_AGE_MS,
                )
                val keys = items.map { it.key }.toSet()
                _state.update { current ->
                    current.copy(
                        continueWatching = items,
                        continueCovers = current.continueCovers.filterKeys { it in keys },
                    )
                }
                items.forEach { item ->
                    if (item.key in _state.value.continueCovers ||
                        !continueCoverRequests.add(item.key)
                    ) {
                        return@forEach
                    }
                    viewModelScope.launch {
                        runCatching { coverRepository.loadContinueCover(item.progress) }
                            .onSuccess { cover ->
                                _state.update { current ->
                                    if (current.continueWatching.none { it.key == item.key }) {
                                        current
                                    } else {
                                        current.copy(
                                            continueCovers = current.continueCovers +
                                                (item.key to cover),
                                        )
                                    }
                                }
                            }
                            .onFailure {
                                _state.update { current ->
                                    if (current.continueWatching.none { it.key == item.key }) {
                                        current
                                    } else {
                                        current.copy(
                                            continueCovers = current.continueCovers +
                                                (item.key to null),
                                        )
                                    }
                                }
                            }
                        continueCoverRequests.remove(item.key)
                    }
                }
            }
        }
        refreshAnnouncement()
        loadTodayReleases()
        loadCatalog()
    }

    /**
     * Cleans up "Lanjut Nonton" rows whose downloaded episode is gone and has no
     * next episode. Runs whenever Beranda becomes visible, so stale cards vanish
     * without a tap.
     */
    fun pruneStale() {
        viewModelScope.launch {
            runCatching { resolveContinueWatchingPlay.pruneStale() }
        }
    }

    /**
     * Opens a "Lanjut Nonton" card. If the downloaded episode was removed, plays
     * the next episode in the same folder; if there is none, clears the stale
     * history so the card disappears.
     */
    fun openContinueWatching(item: ContinueWatchingItem) {
        if (item.isStream) {
            _events.trySend(HomeEvent.PlayStream(item.progress.episodeUrl))
            return
        }
        if (continueOpenBusy) return
        continueOpenBusy = true
        viewModelScope.launch {
            val target = runCatching { resolveContinueWatchingPlay(item.progress) }
                .getOrNull()
            continueOpenBusy = false
            when (target) {
                is ContinueWatchingPlayTarget.Play -> _events.send(
                    HomeEvent.PlayFile(target.folderName, target.fileName),
                )

                is ContinueWatchingPlayTarget.Removed -> _messages.send(
                    "${target.title} dihapus dari Lanjut Nonton karena tidak ada episode berikutnya.",
                )

                null -> _events.send(
                    HomeEvent.PlayFile(
                        item.progress.folderName,
                        item.progress.fileName,
                    ),
                )
            }
        }
    }

    /**
     * "Rilis hari ini" combines both sites and starts from the schedule cache,
     * so Beranda stays fast and offline-friendly.
     */
    private fun loadTodayReleases() {
        viewModelScope.launch {
            var missing = false
            SourceSite.entries.forEach { site ->
                val cached = runCatching { scheduleCache.read(site) }
                    .getOrDefault(emptyList())
                if (cached.isNotEmpty()) {
                    scheduleBySite[site] = cached
                } else {
                    missing = true
                }
            }
            if (scheduleBySite.isNotEmpty()) publishTodayReleases()
            if (missing) fetchTodayReleases()
        }
    }

    /** Pull-to-refresh asks both sites for a fresh schedule. */
    fun refreshTodayReleases() {
        fetchTodayReleases()
    }

    private fun fetchTodayReleases() {
        viewModelScope.launch {
            val fetched = coroutineScope {
                val samehadaku = async {
                    runCatching { siteRepository.loadReleaseSchedule() }.getOrNull()
                }
                val kuramanime = async {
                    runCatching { kuramanimeRepository.loadReleaseSchedule() }.getOrNull()
                }
                listOf(
                    SourceSite.SAMEHADAKU to samehadaku.await(),
                    SourceSite.KURAMANIME to kuramanime.await(),
                )
            }
            var changed = false
            fetched.forEach { (site, items) ->
                if (items.isNullOrEmpty()) return@forEach
                scheduleBySite[site] = items
                changed = true
                runCatching { scheduleCache.write(site, items) }
            }
            if (changed) publishTodayReleases()
        }
    }

    private fun publishTodayReleases() {
        val today = ReleaseSchedulePolicy.today(scheduleBySite.values.flatten())
        _state.update { it.copy(todayReleases = today) }
    }

    fun refreshAnnouncement() {
        viewModelScope.launch {
            val announcement = runCatching { siteRepository.loadSiteAnnouncements() }
                .getOrDefault(emptyList())
                .joinToString("  •  ")
                .ifBlank { null }
            _state.update { it.copy(announcement = announcement) }
        }
    }

    fun refreshCatalog() = loadCatalog()

    private fun loadCatalog() {
        catalogGeneration++
        val generation = catalogGeneration
        _state.update { it.copy(catalogLoading = true, catalogError = null) }
        viewModelScope.launch {
            runCatching { catalogRepository.load(CatalogMode.LATEST, page = 1) }
                .onSuccess { results ->
                    if (generation != catalogGeneration) return@onSuccess
                    val visible = results.take(HOME_CATALOG_SIZE)
                    _state.update {
                        it.copy(catalog = visible, catalogLoading = false, catalogError = null)
                    }
                    loadCovers(visible, generation)
                }
                .onFailure { error ->
                    if (generation != catalogGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            catalogLoading = false,
                            catalogError = error.message ?: "Daftar anime belum bisa dimuat.",
                        )
                    }
                }
        }
    }

    private fun loadCovers(items: List<AnimeSearchResult>, generation: Int) {
        items.forEach { item ->
            if (_state.value.catalogCovers.containsKey(item.slug)) return@forEach
            viewModelScope.launch {
                val cover = item.imageUrl
                    ?.let { url ->
                        coverRepository.loadImage(url, referer = item.url, slug = item.slug)
                    }
                    ?: coverRepository.load(item.slug)
                if (generation != catalogGeneration) return@launch
                _state.update { current ->
                    current.copy(catalogCovers = current.catalogCovers + (item.slug to cover))
                }
            }
        }
    }

    fun openAnime(item: AnimeSearchResult) {
        sessionStore.selectedSearchResult = item
        _events.trySend(HomeEvent.OpenDetail)
    }

    fun onUrlChange(value: String) {
        _state.update {
            it.copy(url = value, needsVerification = false, error = null)
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun detect() {
        val raw = _state.value.url.trim()
        if (raw.isBlank()) {
            _state.update {
                it.copy(error = "Tempel URL Samehadaku atau Kuramanime terlebih dahulu.")
            }
            return
        }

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
                // Detection succeeded and the app moves on to episode/quality picking,
                // so the link field starts empty again when the user comes back.
                _state.update { it.copy(loading = false, needsVerification = false, url = "") }
                _events.send(
                    if (result.isListPage) HomeEvent.OpenEpisodes else HomeEvent.OpenQuality,
                )
            } catch (verification: NeedsVerificationException) {
                sessionStore.pendingVerificationUrl =
                    verification.pageUrl.ifBlank { UrlUtils.normalizeInput(raw) }
                _state.update {
                    it.copy(
                        loading = false,
                        needsVerification = true,
                        error = null,
                    )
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
        // Verification can be opened from a notification too; only retry detection
        // when the composer actually holds a link, so returning does not show an error.
        if (_state.value.url.isNotBlank()) detect()
    }

    fun removeRecentUrl(url: String) {
        viewModelScope.launch {
            runCatching { settings.removeRecentUrl(url) }
        }
    }

    fun clearRecentUrls() {
        viewModelScope.launch {
            runCatching { settings.clearRecentUrls() }
        }
    }

    private companion object {
        const val HOME_CATALOG_SIZE = 10
    }
}
