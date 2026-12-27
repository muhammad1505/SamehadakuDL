package app.samehadaku.dl.presentation.quality

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SessionStore
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.parser.HostSelector
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.EnqueueResult
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.SourceSite
import app.samehadaku.dl.domain.model.VideoFormat
import app.samehadaku.dl.domain.usecase.EnqueueDownloadsUseCase
import app.samehadaku.dl.domain.usecase.LoadQualityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import app.samehadaku.dl.core.EpisodeNumbers

data class QualityUiState(
    val animeSlug: String = "",
    val site: SourceSite = SourceSite.SAMEHADAKU,
    val episodes: List<Episode> = emptyList(),
    val selectedCount: Int = 0,
    val loading: Boolean = true,
    val starting: Boolean = false,
    val error: String? = null,
    val needsVerification: Boolean = false,
    val needsVerificationUrl: String? = null,
    val formats: List<VideoFormat> = emptyList(),
    val resolutions: List<String> = emptyList(),
    val hosts: List<Host> = emptyList(),
    /** Hosts the site lists but strikes out for the chosen quality. */
    val unavailableHosts: List<Host> = emptyList(),
    val selectedFormat: VideoFormat? = null,
    val selectedResolution: String? = null,
    val selectedHost: Host? = null,
    val sampleEpisodeUrl: String? = null,
)

sealed interface QualityEvent {
    data object OpenQueue : QualityEvent
}

@HiltViewModel
class QualityViewModel @Inject constructor(
    private val loadQuality: LoadQualityUseCase,
    private val enqueueDownloads: EnqueueDownloadsUseCase,
    private val sessionStore: SessionStore,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val detection = sessionStore.detection
    private val episodes: List<Episode> =
        sessionStore.selectedEpisodes.ifEmpty { detection?.episodes.orEmpty() }

    private var links: DownloadLinks = DownloadLinks.EMPTY
    private var autoStartRequested = false

    private val _state = MutableStateFlow(
        QualityUiState(
            animeSlug = detection?.animeSlug.orEmpty(),
            site = SourceSite.fromUrl(detection?.finalUrl ?: detection?.sourceUrl),
            episodes = episodes,
            selectedCount = episodes.size,
        ),
    )
    val state: StateFlow<QualityUiState> = _state.asStateFlow()

    private val _events = Channel<QualityEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    needsVerification = false,
                    needsVerificationUrl = null,
                )
            }
            try {
                val preview = loadQuality(episodes)
                links = preview.links
                // Prefer the quality used last time when it is still available. Without
                // a saved quality the best automatic one is preselected instead of the
                // first row on the page, which used to be 360p.
                val saved = runCatching { settings.currentQualityPreference() }.getOrNull()
                val best = if (saved == null) {
                    HostSelector.bestAvailable(preview.links, Host.PIXELDRAIN)
                } else {
                    null
                }
                val formats = preview.links.formats()
                val firstFormat = saved?.format?.takeIf { it in formats }
                    ?: best?.format?.takeIf { it in formats }
                    ?: formats.firstOrNull()
                val resolutions = firstFormat?.let { preview.links.resolutions(it) }.orEmpty()
                val firstResolution = saved?.resolution?.takeIf { it in resolutions }
                    ?: best?.resolution?.takeIf { it in resolutions }
                    ?: resolutions.firstOrNull()
                val (hosts, unavailableHosts) = if (firstFormat != null && firstResolution != null) {
                    hostChoices(firstFormat, firstResolution)
                } else {
                    emptyList<Host>() to emptyList<Host>()
                }
                val firstHost = saved?.host?.takeIf { it in hosts }
                    ?: best?.targets?.firstOrNull()?.host?.takeIf { it in hosts }
                    ?: hosts.firstOrNull()
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        formats = formats,
                        resolutions = resolutions,
                        hosts = hosts,
                        unavailableHosts = unavailableHosts,
                        selectedFormat = firstFormat,
                        selectedResolution = firstResolution,
                        selectedHost = firstHost,
                        sampleEpisodeUrl = preview.episodeUrl,
                    )
                }
                // Pengaturan adalah sumber kualitas untuk semua jalur unduhan. Antrekan
                // dengan preferensi tersimpan apa adanya; Downloader yang memeriksa
                // ketersediaan host lalu fallback format pada resolusi yang sama. Jangan
                // mengganti task ke kualitas lain hanya karena pilihan pertama di layar.
                //
                // Kuramanime tidak punya X265 dan sering tidak punya 1080p. Preferensi
                // tetap dipakai apa adanya; Downloader menurunkan format ke MKV pada
                // resolusi yang sama, lalu memakai resolusi lain bila perlu.
                if (saved != null && !autoStartRequested) {
                    autoStartRequested = true
                    startDownload(saved)
                }
            } catch (verification: NeedsVerificationException) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        needsVerification = true,
                        needsVerificationUrl = verification.pageUrl,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Gagal memuat kualitas.",
                    )
                }
            }
        }
    }

    fun selectFormat(format: VideoFormat) {
        val resolutions = links.resolutions(format)
        if (resolutions.isEmpty()) return
        val resolution = resolutions.first()
        val (hosts, unavailable) = hostChoices(format, resolution)
        _state.update {
            it.copy(
                selectedFormat = format,
                selectedResolution = resolution,
                resolutions = resolutions,
                hosts = hosts,
                unavailableHosts = unavailable,
                selectedHost = hosts.firstOrNull(),
            )
        }
    }

    fun selectResolution(resolution: String) {
        val format = _state.value.selectedFormat ?: return
        val (hosts, unavailable) = hostChoices(format, resolution)
        if (hosts.isEmpty()) return
        _state.update {
            it.copy(
                selectedResolution = resolution,
                hosts = hosts,
                unavailableHosts = unavailable,
                selectedHost = hosts.firstOrNull(),
            )
        }
    }

    /**
     * Hosts the parity table lists for one quality, split between the ones this app
     * can download and the ones it only recognizes. Kuramanime puts an unsupported
     * mirror in the same table (PikPak, Transfer.it); those stay visible as
     * "tidak tersedia" instead of being selectable and then failing.
     */
    private fun hostChoices(format: VideoFormat, resolution: String): Pair<List<Host>, List<Host>> {
        val listed = links.hosts(format, resolution)
        val usable = listed.filter { it.isDownloadable }
        val unsupported = listed.filterNot { it.isDownloadable }
        val unavailable = (links.unavailableHosts(format, resolution) + unsupported)
            .filterNot { it in usable }
            .distinct()
        return usable to unavailable
    }

    fun selectHost(host: Host) {
        _state.update { it.copy(selectedHost = host) }
    }

    private fun deadLinkNotice(result: EnqueueResult): String? {
        if (result.deadEpisodes.isEmpty()) return null
        val listed = result.deadEpisodes.take(6)
            .joinToString(", ") { "Ep ${EpisodeNumbers.format(it)}" }
        val extra = if (result.deadEpisodes.size > 6) {
            " +${result.deadEpisodes.size - 6} lain"
        } else {
            ""
        }
        return "${result.queued} dari ${result.total} episode diantrekan. " +
            "${result.deadCount} link mati ($listed$extra) dan akan dicoba ulang otomatis."
    }

    fun prepareVerification() {
        val target = _state.value.needsVerificationUrl
            ?: _state.value.sampleEpisodeUrl
            ?: detection?.sourceUrl
        sessionStore.pendingVerificationUrl = target
    }

    fun onVerifiedReturned() {
        _state.update { it.copy(needsVerification = false) }
        load()
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun startDownload() {
        startDownload(null)
    }

    private fun startDownload(preferred: app.samehadaku.dl.domain.model.QualityPreference?) {
        val current = _state.value
        val format = preferred?.format ?: current.selectedFormat
        val resolution = preferred?.resolution ?: current.selectedResolution
        val host = preferred?.host ?: current.selectedHost
        if (format == null || resolution == null || host == null) {
            _state.update { it.copy(error = "Pilih format, resolusi, dan server terlebih dahulu.") }
            return
        }
        if (current.episodes.isEmpty()) {
            _state.update { it.copy(error = "Tidak ada episode yang dipilih.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(starting = true, error = null) }
            try {
                sessionStore.saveSelection(format, resolution, host)
                // Deliberately not saved as the quality preference: only the manual
                // switch in Settings owns that value. Saving here made "Otomatis"
                // turn itself off after every download and app restart.
                Timber.i(
                    "Enqueue %d episode(s): %s %s via %s",
                    current.episodes.size,
                    format.label,
                    resolution,
                    host.label,
                )
                val result = enqueueDownloads(
                    episodes = current.episodes,
                    animeSlug = current.animeSlug.ifBlank { detection?.animeSlug.orEmpty() },
                    format = format,
                    resolution = resolution,
                    preferredHost = host,
                )
                sessionStore.queueNotice = deadLinkNotice(result)
                _state.update { it.copy(starting = false) }
                _events.send(QualityEvent.OpenQueue)
            } catch (verification: NeedsVerificationException) {
                _state.update {
                    it.copy(
                        starting = false,
                        needsVerification = true,
                        needsVerificationUrl = verification.pageUrl.ifBlank {
                            current.sampleEpisodeUrl ?: detection?.sourceUrl.orEmpty()
                        },
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        starting = false,
                        error = error.message ?: "Gagal memulai unduhan.",
                    )
                }
            }
        }
    }
}
