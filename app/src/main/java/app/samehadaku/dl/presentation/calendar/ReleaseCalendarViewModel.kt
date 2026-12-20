package app.samehadaku.dl.presentation.calendar

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SessionStore
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.calendar.ReleaseScheduleCache
import app.samehadaku.dl.data.network.CloudflareSession
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.data.repository.KuramanimeRepository
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.SourceSite
import app.samehadaku.dl.domain.repository.SiteRepository
import app.samehadaku.dl.domain.usecase.AddSubscriptionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One site's weekly schedule, kept apart so switching tabs never mixes the lists. */
data class ScheduleFeed(
    val items: List<ReleaseScheduleItem> = emptyList(),
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
    val needsVerification: Boolean = false,
)

data class ReleaseCalendarUiState(
    val site: SourceSite = SourceSite.SAMEHADAKU,
    val feeds: Map<SourceSite, ScheduleFeed> = SourceSite.entries.associateWith { ScheduleFeed() },
    val covers: Map<String, Bitmap?> = emptyMap(),
    val ratings: Map<String, String> = emptyMap(),
    val subscribedSlugs: Set<String> = emptySet(),
    val favoriteBusyUrl: String? = null,
    val actionNeedsVerification: Boolean = false,
    val message: String? = null,
) {
    val feed: ScheduleFeed get() = feeds[site] ?: ScheduleFeed()

    val items: List<ReleaseScheduleItem> get() = feed.items
    val loading: Boolean get() = feed.loading
    val error: String? get() = feed.error
    val needsVerification: Boolean get() = feed.needsVerification
}

sealed interface ReleaseCalendarEvent {
    data object OpenDetail : ReleaseCalendarEvent
}

/** Stable key for per-anime cover state, including cards without a URL. */
internal fun releaseScheduleKey(item: ReleaseScheduleItem): String =
    item.url?.takeIf(String::isNotBlank) ?: "${item.day}|${item.title}"

@HiltViewModel
class ReleaseCalendarViewModel @Inject constructor(
    private val repository: SiteRepository,
    private val kuramanime: KuramanimeRepository,
    private val coverRepository: AnimeCoverRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val addSubscription: AddSubscriptionUseCase,
    private val sessionStore: SessionStore,
    private val cloudflareSession: CloudflareSession,
    private val scheduleCache: ReleaseScheduleCache,
) : ViewModel() {

    private val _state = MutableStateFlow(ReleaseCalendarUiState())
    val state: StateFlow<ReleaseCalendarUiState> = _state.asStateFlow()

    private val _events = Channel<ReleaseCalendarEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** Covers already being fetched, so a recomposition cannot start duplicates. */
    private val coverRequests = ConcurrentHashMap.newKeySet<String>()
    private val ratingAttempts = ConcurrentHashMap.newKeySet<String>()

    /** Main-thread bookkeeping that stops double taps from refreshing twice. */
    private val loadingSites = mutableSetOf<SourceSite>()

    init {
        loadWithCache(SourceSite.SAMEHADAKU)
        viewModelScope.launch {
            subscriptionRepository.subscriptions.collect { subscriptions ->
                _state.update {
                    it.copy(subscribedSlugs = subscriptions.map { sub -> sub.slug }.toSet())
                }
            }
        }
    }

    /** Switches tab; the other site is fetched the first time it is opened. */
    fun selectSite(site: SourceSite) {
        val feed = _state.value.feeds[site]
        _state.update { it.copy(site = site, actionNeedsVerification = false) }
        if (feed?.loaded != true) loadWithCache(site)
    }

    /**
     * Paints the last saved schedule first, then refreshes it. Opening Jadwal
     * therefore does not wait for Kuramanime's paginated schedule every time.
     */
    private fun loadWithCache(site: SourceSite) {
        if (_state.value.feeds[site]?.items.isNullOrEmpty()) {
            updateFeed(site) {
                it.copy(loading = true, error = null, needsVerification = false)
            }
        }
        viewModelScope.launch {
            if (_state.value.feeds[site]?.items.isNullOrEmpty()) {
                val cached = scheduleCache.read(site)
                if (cached.isNotEmpty() && _state.value.feeds[site]?.items.isNullOrEmpty()) {
                    updateFeed(site) {
                        it.copy(items = cached, loaded = true, error = null)
                    }
                }
            }
            load(site)
        }
    }

    fun load(site: SourceSite = _state.value.site) {
        if (!loadingSites.add(site)) return
        if (site == SourceSite.KURAMANIME) ratingAttempts.clear()
        updateFeed(site) {
            it.copy(loading = true, error = null, needsVerification = false)
        }
        _state.update { it.copy(actionNeedsVerification = false) }
        viewModelScope.launch {
            try {
                val items = when (site) {
                    SourceSite.SAMEHADAKU -> repository.loadReleaseSchedule()
                    SourceSite.KURAMANIME -> kuramanime.loadReleaseSchedule()
                }
                updateFeed(site) {
                    it.copy(items = items, loading = false, loaded = true, error = null)
                }
                if (items.isNotEmpty()) scheduleCache.write(site, items)
            } catch (verification: NeedsVerificationException) {
                updateFeed(site) {
                    it.copy(loading = false, needsVerification = true)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                updateFeed(site) {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Jadwal anime belum bisa dimuat.",
                    )
                }
            } finally {
                loadingSites.remove(site)
            }
        }
    }

    /** Opens the same detail screen used by search results. */
    fun openDetail(item: ReleaseScheduleItem) {
        val url = item.url?.takeIf(String::isNotBlank) ?: return
        val slug = scheduleSlug(item) ?: return
        sessionStore.selectedSearchResult = AnimeSearchResult(
            title = item.title,
            url = url,
            slug = slug,
            episodeLabel = item.episode,
        )
        viewModelScope.launch { _events.send(ReleaseCalendarEvent.OpenDetail) }
    }

    fun toggleFavorite(item: ReleaseScheduleItem) {
        val url = item.url?.takeIf(String::isNotBlank) ?: return
        val slug = scheduleSlug(item) ?: return
        if (_state.value.favoriteBusyUrl != null) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    favoriteBusyUrl = url,
                    message = null,
                    actionNeedsVerification = false,
                )
            }
            runCatching { cloudflareSession.restore() }
            try {
                if (slug in _state.value.subscribedSlugs) {
                    subscriptionRepository.remove(slug)
                    _state.update {
                        it.copy(
                            favoriteBusyUrl = null,
                            message = "${item.title} dihapus dari Langganan.",
                        )
                    }
                } else {
                    val subscription = addSubscription(url, name = item.title)
                    _state.update {
                        it.copy(
                            favoriteBusyUrl = null,
                            message = "${subscription.name} masuk ke Langganan.",
                        )
                    }
                }
            } catch (verification: NeedsVerificationException) {
                sessionStore.pendingVerificationUrl = verification.pageUrl.ifBlank { url }
                _state.update {
                    it.copy(
                        favoriteBusyUrl = null,
                        actionNeedsVerification = true,
                        message = "Selesaikan verifikasi Cloudflare lalu coba lagi.",
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        favoriteBusyUrl = null,
                        message = error.message ?: "Gagal memperbarui langganan.",
                    )
                }
            }
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    /** Loads Kuramanime scores only as their rows enter the visible calendar list. */
    fun loadRating(item: ReleaseScheduleItem) {
        val url = item.url?.takeIf(String::isNotBlank) ?: return
        if (item.rating?.isNotBlank() == true) return
        if (SourceSite.fromUrl(url) != SourceSite.KURAMANIME) return
        val key = releaseScheduleKey(item)
        if (!ratingAttempts.add(key)) return

        viewModelScope.launch {
            val rating = kuramanime.loadAnimeDetail(url)
                ?.rating
                ?.takeIf(String::isNotBlank)
                ?: return@launch
            _state.update { current ->
                current.copy(ratings = current.ratings + (key to rating))
            }
        }
    }

    private fun updateFeed(site: SourceSite, transform: (ScheduleFeed) -> ScheduleFeed) {
        _state.update { current ->
            val feed = transform(current.feeds[site] ?: ScheduleFeed())
            current.copy(feeds = current.feeds + (site to feed))
        }
    }

    /**
     * Loads posters only for cards that are actually visible. Loading every
     * schedule card at once kept the network busy for a long time, especially
     * on Kuramanime where one week has more than a hundred entries.
     */
    fun loadCovers(items: List<ReleaseScheduleItem>) {
        items.forEach { item ->
            val key = releaseScheduleKey(item)
            if (_state.value.covers[key] != null) return@forEach
            val slug = if (SourceSite.fromUrl(item.url) == SourceSite.SAMEHADAKU) {
                scheduleSlug(item)
            } else {
                null
            }
            if (item.coverUrl.isNullOrBlank() && slug == null) return@forEach
            if (!coverRequests.add(key)) return@forEach
            viewModelScope.launch {
                try {
                    // Some cards point at a dead thumbnail or omit it. The anime
                    // page still has the poster, so fall back to the slug.
                    val fromCard = item.coverUrl?.takeIf(String::isNotBlank)?.let { url ->
                        coverRepository.loadImage(url, item.url, slug = slug)
                    }
                    val cover = fromCard ?: slug?.let { coverRepository.load(it) }
                    _state.update { current ->
                        current.copy(covers = current.covers + (key to cover))
                    }
                } finally {
                    coverRequests.remove(key)
                }
            }
        }
    }

    private fun scheduleSlug(item: ReleaseScheduleItem): String? =
        item.url?.let { UrlUtils.lastPathSegment(it) }?.takeIf(String::isNotBlank)
}
