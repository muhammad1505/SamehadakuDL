package app.samehadaku.dl.presentation.player

import app.samehadaku.dl.data.playback.PlaybackProgress
import app.samehadaku.dl.data.anilist.AniListAccount
import app.samehadaku.dl.data.skip.SkipInterval
import app.samehadaku.dl.data.skip.AniSkipRepository
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.smartstorage.SmartStorageManager
import app.samehadaku.dl.data.stream.StreamLinkPicker
import app.samehadaku.dl.domain.model.StreamHostLink
import app.samehadaku.dl.domain.repository.SiteRepository
import app.samehadaku.dl.presentation.util.prettyName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** One episode of the streamed series, used by the streaming playlist. */
data class StreamEpisode(
    val number: Double,
    val url: String,
)

/** One playable episode inside the collection folder the player was opened from. */
data class PlayerEntry(
    val fileName: String,
    val title: String,
    val uri: Uri,
    val size: Long,
    val resumeMs: Long,
)

enum class StreamServerStatus { READY, RESOLVING, FAILED }

/** One download host that can play the streamed episode, with its live status. */
data class StreamServerOption(
    val link: StreamHostLink,
    val status: StreamServerStatus = StreamServerStatus.READY,
)

data class PlayerUiState(
    val loading: Boolean = true,
    val folderLabel: String = "",
    val entries: List<PlayerEntry> = emptyList(),
    val index: Int = 0,
    val error: String? = null,
    /** True while an episode is streamed from a download host instead of a file. */
    val isStream: Boolean = false,
    val streamHeaders: Map<String, String> = emptyMap(),
    /** Episode page used to reload the servers and to open the browser fallback. */
    val streamEpisodeUrl: String = "",
    val streamPageUrl: String? = null,
    val streamEmbedded: Boolean = false,
    val streamServers: List<StreamServerOption> = emptyList(),
    /** Host label of the server currently playing, shown as the active row. */
    val streamHostLabel: String? = null,
    val streamResolution: String? = null,
    val streamBusy: Boolean = false,
    /**
     * Bumped for every loaded stream. The player screen keys its media setup on this
     * value, so picking the same host twice (or two links that resolve to the same
     * URL) still rebuilds the media item instead of silently keeping the old video.
     */
    val playbackId: Int = 0,
    /** Episode list of the streamed series; empty when it is unknown or still loading. */
    val streamEpisodes: List<StreamEpisode> = emptyList(),
    val streamIndex: Int = -1,
) {
    val current: PlayerEntry? get() = entries.getOrNull(index)
    val uri: Uri? get() = current?.uri
    val title: String get() = current?.title ?: folderLabel
    val resumeMs: Long get() = current?.resumeMs ?: 0L
    val size: Long get() = current?.size ?: 0L

    /**
     * Identity of the media currently selected. Player events carry the identity
     * they were loaded for, so a late event from the previous episode can never
     * save its position under, or mark watched, the episode that replaced it.
     */
    val mediaIdentity: String?
        get() = current?.let { entry ->
            "${entry.fileName}\u0000${entry.uri}\u0000$playbackId"
        }
    val hasPrevious: Boolean
        get() = if (isStream && streamEpisodes.isNotEmpty()) streamIndex > 0 else index > 0
    val hasNext: Boolean
        get() = if (isStream && streamEpisodes.isNotEmpty()) {
            streamIndex >= 0 && streamIndex < streamEpisodes.lastIndex
        } else {
            index < entries.lastIndex
        }
    /** Number of episodes the Episode panel lists. */
    val episodeCount: Int
        get() = if (isStream && streamEpisodes.isNotEmpty()) streamEpisodes.size else entries.size
}

/**
 * Internal playback with real progress. Unlike the external-player heuristic,
 * the player itself reports the position, so an episode is marked watched only
 * after 90% of the video was actually played and the position is persisted for
 * "continue watching".
 *
 * The whole collection folder is loaded as a playlist, so the player can move to
 * the previous or next episode without leaving the screen and the user can jump
 * to any episode from the list.
 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val storage: StorageWriter,
    private val smartStorage: SmartStorageManager,
    private val positions: PlaybackPositionStore,
    private val repository: SiteRepository,
    private val picker: StreamLinkPicker,
    private val aniListAccount: AniListAccount,
    private val aniSkip: AniSkipRepository,
) : ViewModel() {

    /** Opening and ending ranges of the current episode; empty when unknown. */
    suspend fun skipIntervals(durationMs: Long): List<SkipInterval> =
        aniSkip.find(_state.value.title, _state.value.folderLabel, durationMs)

    private val folderName: String = savedStateHandle.get<String>("folder").orEmpty()
    private val fileName: String = savedStateHandle.get<String>("file").orEmpty()

    /** Set when the player was opened from another app through "Buka dengan". */
    private val sourceUri: String = savedStateHandle.get<String>("uri").orEmpty()

    private val externalSource: Boolean get() = sourceUri.isNotBlank()

    /**
     * Episode page this player streams from. The servers are loaded here, so the
     * player owns the host picker instead of a separate screen before playback.
     */
    private var streamUrl: String = savedStateHandle.get<String>("url").orEmpty()

    private val streamSource: Boolean get() = streamUrl.isNotBlank()

    private val _state = MutableStateFlow(
        PlayerUiState(folderLabel = prettyName(folderName)),
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var lastSavedPosition = 0L
    private var completed = false

    /** Last identity that reported a real position; guards end events without playback. */
    private var observedPositionIdentity: String? = null

    /** Current stream attempt; a new pick cancels the previous resolve. */
    private var streamJob: Job? = null

    /** Latest position per episode, so jumping back within one session resumes correctly. */
    private val knownPositions = mutableMapOf<String, Long>()

    init {
        viewModelScope.launch { prepare() }
    }

    private suspend fun prepare() {
        if (streamSource) {
            loadStream()
            return
        }
        if (externalSource) {
            prepareExternal(sourceUri)
            return
        }
        if (folderName.isBlank() || fileName.isBlank()) {
            _state.update { it.copy(loading = false, error = "Episode tidak dikenal.") }
            return
        }
        val entries = loadFolderEntries()
        if (entries.isEmpty()) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "File tidak ditemukan. Mungkin sudah dipindahkan atau dihapus.",
                )
            }
            return
        }
        var startIndex = entries.indexOfFirst { it.fileName.equals(fileName, true) }
        if (startIndex < 0) {
            // Smart Storage can delete the episode that "Lanjut Nonton" points to after
            // it was marked watched. Play the next available episode instead of stopping
            // on a missing-file error.
            val wanted = episodeNumber(fileName)
            val nextIndex = entries.indexOfFirst { episodeNumber(it.fileName) > wanted }
            if (nextIndex >= 0) {
                startIndex = nextIndex
                runCatching { positions.clear(folderName, fileName) }
                Timber.i("Lanjut Nonton: %s sudah dihapus, lanjut ke %s", fileName, entries[nextIndex].fileName)
            } else {
                // No next episode exists in an otherwise readable folder, so this
                // "Lanjut Nonton" entry is stale and must be removed.
                runCatching {
                    positions.clearAnime(ContinueWatchingPolicy.animeKeyForFolder(folderName))
                }
                _state.update {
                    it.copy(
                        loading = false,
                        error = "File episode ini sudah dihapus Smart Storage dan tidak ada " +
                            "episode berikutnya di folder.",
                    )
                }
                return
            }
        }
        entries.forEach { knownPositions[it.fileName.lowercase()] = it.resumeMs }
        _state.update {
            it.copy(loading = false, entries = entries, index = startIndex)
        }
    }

    /**
     * Plays a single video handed over by another app. There is no folder playlist
     * and no Smart Storage ownership, but the resume position still works so an
     * interrupted external video continues where it stopped.
     */
    private suspend fun prepareExternal(rawUri: String) {
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull()
        if (uri == null) {
            _state.update { it.copy(loading = false, error = "Video tidak bisa dibuka.") }
            return
        }
        val entry = withContext(Dispatchers.IO) {
            val name = displayName(uri).orEmpty().ifBlank { "Video" }
            PlayerEntry(
                fileName = name,
                title = episodeTitle(name),
                uri = uri,
                size = resolveSize(uri),
                resumeMs = resumeFor(name),
            )
        }
        knownPositions[entry.fileName.lowercase()] = entry.resumeMs
        _state.update {
            it.copy(
                loading = false,
                folderLabel = "Dibuka dari aplikasi lain",
                entries = listOf(entry),
                index = 0,
            )
        }
    }

    /**
     * Streams one episode from a download host.
     *
     * The episode page is read here instead of on a separate screen: the player
     * starts the best server by itself and keeps every other server in its own
     * server tab, so switching host or resolution never leaves the player. The UI,
     * controls and service are the same as for a downloaded episode; only the media
     * item carries the host headers and no position is written to the local history.
     */
    private suspend fun loadStream() {
        _state.update {
            it.copy(
                loading = true,
                isStream = true,
                streamEpisodeUrl = streamUrl,
                folderLabel = "Streaming",
                error = null,
            )
        }
        val source = try {
            repository.loadStreamSource(streamUrl)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "Situs meminta verifikasi Cloudflare. Buka Pengaturan › " +
                        "Verifikasi Cloudflare, lalu coba lagi.",
                )
            }
            return
        } catch (error: Exception) {
            _state.update {
                it.copy(
                    loading = false,
                    error = error.message ?: "Halaman episode tidak bisa dibaca.",
                )
            }
            return
        }
        if (source == null) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "Halaman episode tidak bisa dibaca. Periksa koneksi internet " +
                        "atau buka tautannya di browser.",
                )
            }
            return
        }
        val servers = source.hosts.map { link -> StreamServerOption(link) }
        val existingPlaylist = _state.value.streamEpisodes
        val playlistKnown = existingPlaylist.any { episode -> episode.url == streamUrl }
        _state.update {
            it.copy(
                streamIndex = if (playlistKnown) {
                    existingPlaylist.indexOfFirst { episode -> episode.url == streamUrl }
                } else {
                    it.streamIndex
                },
                streamPageUrl = source.pageUrl,
                streamEmbedded = source.embedded,
                streamServers = servers,
                loading = servers.isNotEmpty(),
                error = if (servers.isEmpty()) {
                    if (source.embedded) {
                        // Samehadaku's current domain often lists no download host for
                        // an episode and only keeps the site's own player. Saying so
                        // beats a dead end without a server list.
                        "Episode ini tidak menyertakan server unduhan. Putar lewat " +
                            "player situs yang sudah tersedia."
                    } else {
                        "Episode ini tidak menyertakan server yang bisa diputar. Coba " +
                            "player situs atau buka di browser."
                    }
                } else {
                    null
                },
            )
        }
        // "Lanjut Nonton" can also resume a streamed episode: the page URL is the
        // key, so the position survives leaving the player and reopening it later.
        val resume = runCatching { positions.streamPosition(streamUrl) }.getOrDefault(0L)
        if (servers.isNotEmpty()) {
            streamJob?.cancel()
            streamJob = viewModelScope.launch { autoPlayStream(resume) }
        }
        if (!playlistKnown) loadStreamPlaylist()
    }

    /** Loads the series episode list in the background; playback never waits for it. */
    private fun loadStreamPlaylist() {
        val forUrl = streamUrl
        viewModelScope.launch {
            val episodes = runCatching { repository.loadStreamPlaylist(forUrl) }
                .getOrNull()
                .orEmpty()
                .map { StreamEpisode(number = it.number, url = it.url) }
            if (episodes.isEmpty()) return@launch
            _state.update { current ->
                // Ignore a late answer after the user already switched episode.
                if (streamUrl != forUrl) return@update current
                current.copy(
                    streamEpisodes = episodes,
                    streamIndex = episodes.indexOfFirst { it.url == streamUrl },
                )
            }
        }
    }

    /** Moves the stream to another episode of the same series. */
    fun playStreamEpisode(index: Int, positionMs: Long) {
        val current = _state.value
        val target = current.streamEpisodes.getOrNull(index) ?: return
        if (index == current.streamIndex) return
        if (positionMs > 0L) {
            positions.saveStreamInBackground(streamUrl, StreamTitles.of(streamUrl), positionMs, 0L)
        }
        streamJob?.cancel()
        completed = false
        lastSavedPosition = 0L
        streamUrl = target.url
        viewModelScope.launch { loadStream() }
    }

    /** Plays the first server that resolves, trying the preferred ones in order. */
    private suspend fun autoPlayStream(positionMs: Long = 0L) {
        _state.update { it.copy(streamBusy = true, error = null) }
        for (option in _state.value.streamServers.take(AUTO_ATTEMPTS)) {
            markServer(option.link, StreamServerStatus.RESOLVING)
            val playback = resolve(option.link)
            markServer(
                option.link,
                if (playback == null) StreamServerStatus.FAILED else StreamServerStatus.READY,
            )
            if (playback != null) {
                startStream(playback, positionMs)
                _state.update { it.copy(streamBusy = false) }
                return
            }
        }
        _state.update {
            it.copy(
                loading = false,
                streamBusy = false,
                error = "Belum ada server yang bisa diputar. Pilih server lain di tab " +
                    "Server atau buka di browser.",
            )
        }
    }

    /** Switches the media item to another host, keeping the current position. */
    fun playServer(link: StreamHostLink, positionMs: Long) {
        switchStream(listOf(link), positionMs)
    }

    /**
     * Switches to another quality from the resolution chips. Every server that
     * publishes that quality is tried in turn (the playing host first), so one host
     * that cannot be resolved no longer makes the quality look stuck at the old
     * video. The same quality can also be picked again to retry a failed switch.
     */
    fun playResolution(resolution: String, positionMs: Long) {
        val current = _state.value
        val options = current.streamServers.filter { it.link.resolution == resolution }
        if (options.isEmpty()) {
            _state.update {
                it.copy(error = "Situs tidak menyediakan resolusi $resolution untuk episode ini.")
            }
            return
        }
        val ordered = options
            .sortedBy { option -> if (option.link.host.label == current.streamHostLabel) 0 else 1 }
            .map { it.link }
        switchStream(ordered, positionMs)
    }

    /**
     * Tries [links] in order until one of them plays. A tap while another attempt is
     * still running replaces it instead of being ignored, and a single unreachable
     * host can no longer keep the player on the previous video (or leave the server
     * rows disabled) because every resolve has its own timeout.
     */
    private fun switchStream(links: List<StreamHostLink>, positionMs: Long) {
        if (links.isEmpty()) return
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            _state.update { current ->
                current.copy(
                    streamBusy = true,
                    error = null,
                    // Leave no row stuck on "Menyiapkan tautan…" after a cancelled pick.
                    streamServers = current.streamServers.map { option ->
                        if (option.status == StreamServerStatus.RESOLVING) {
                            option.copy(status = StreamServerStatus.READY)
                        } else {
                            option
                        }
                    },
                )
            }
            for (link in links) {
                markServer(link, StreamServerStatus.RESOLVING)
                val playback = resolve(link)
                if (playback != null) {
                    markServer(link, StreamServerStatus.READY)
                    startStream(playback, positionMs)
                    _state.update { it.copy(streamBusy = false) }
                    return@launch
                }
                markServer(link, StreamServerStatus.FAILED)
            }
            val target = links.first()
            _state.update {
                it.copy(
                    streamBusy = false,
                    error = if (links.size == 1) {
                        "${target.host.label} ${target.resolution} ${target.format.label} " +
                            "tidak bisa diputar. Pilih server lain atau buka di browser."
                    } else {
                        "Semua server ${target.resolution} tidak bisa diputar. " +
                            "Coba resolusi lain atau buka di browser."
                    },
                )
            }
        }
    }

    /** Retries the whole list after the servers that were tried all failed. */
    fun retryStream() {
        streamJob?.cancel()
        streamJob = viewModelScope.launch { autoPlayStream() }
    }

    private fun startStream(playback: StreamLinkPicker.Playback, positionMs: Long) {
        val uri = runCatching { Uri.parse(playback.url) }.getOrNull()
        if (uri == null) {
            _state.update {
                it.copy(loading = false, error = "Tautan streaming tidak valid.")
            }
            return
        }
        val entry = PlayerEntry(
            fileName = streamUrl,
            title = StreamTitles.of(streamUrl),
            uri = uri,
            size = 0L,
            resumeMs = positionMs.coerceAtLeast(0L),
        )
        _state.update {
            it.copy(
                loading = false,
                folderLabel = "Streaming • ${playback.host.label} • ${playback.resolution}",
                entries = listOf(entry),
                index = 0,
                isStream = true,
                streamHeaders = playback.headers,
                streamHostLabel = playback.host.label,
                streamResolution = playback.resolution,
                playbackId = it.playbackId + 1,
                error = null,
            )
        }
    }

    private fun markServer(link: StreamHostLink, status: StreamServerStatus) {
        _state.update { current ->
            current.copy(
                streamServers = current.streamServers.map { option ->
                    if (option.link.url == link.url) option.copy(status = status) else option
                },
            )
        }
    }

    private suspend fun resolve(link: StreamHostLink): StreamLinkPicker.Playback? = try {
        // A host that never answers must not keep the switch spinning forever: the
        // attempt is dropped and the next server is tried.
        withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { picker.resolve(link) }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Timber.d(error, "Stream: %s tidak bisa di-resolve", link.host.label)
        null
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && !cursor.isNull(index)) cursor.getString(index) else null
        }
    }.getOrNull()

    /**
     * Plays every video file in the same folder, ordered by episode number. The
     * scan also covers files from an earlier install and custom SAF folders, so
     * the playlist matches what Koleksi shows.
     */
    private suspend fun loadFolderEntries(): List<PlayerEntry> = withContext(Dispatchers.IO) {
        val folder = runCatching { storage.scanCollections() }
            .getOrNull()
            ?.firstOrNull { it.name.equals(folderName, true) }
        val videos = folder?.files
            ?.filter { it.isVideo }
            ?.sortedWith(compareBy({ episodeNumber(it.name) }, { it.name.lowercase() }))
            .orEmpty()
        if (videos.isEmpty()) {
            // The folder scan can miss a file whose provider is momentarily
            // unavailable; the single-file lookup is the last resort.
            val uri = runCatching { storage.findDownloadUri(folderName, fileName) }.getOrNull()
                ?: return@withContext emptyList()
            return@withContext listOf(
                PlayerEntry(
                    fileName = fileName,
                    title = episodeTitle(fileName),
                    uri = uri,
                    size = resolveSize(uri),
                    resumeMs = resumeFor(fileName),
                ),
            )
        }
        videos.mapNotNull { file ->
            val uri = file.uri
                ?: runCatching { storage.findDownloadUri(folderName, file.name) }.getOrNull()
                ?: return@mapNotNull null
            PlayerEntry(
                fileName = file.name,
                title = episodeTitle(file.name),
                uri = uri,
                size = file.size,
                resumeMs = resumeFor(file.name),
            )
        }
            // Location scans are merged by name and size, so the same episode
            // stored in two places could otherwise appear twice in the playlist.
            .distinctBy { it.fileName.lowercase() }
    }

    /**
     * Switches to another episode, saving where the current one stopped first.
     * [positionMs] comes from the player screen because only it knows the live
     * position.
     */
    fun playIndex(index: Int, positionMs: Long) {
        val current = _state.value
        val entry = current.current ?: return
        if (index == current.index || index !in current.entries.indices) return
        if (positionMs > 0L && !completed && !streamSource) {
            positions.saveInBackground(folderName, entry.fileName, positionMs)
            knownPositions[entry.fileName.lowercase()] = positionMs
        }
        completed = false
        lastSavedPosition = 0L
        _state.update { current ->
            val target = current.entries[index]
            val entries = current.entries.map { item ->
                when (item.fileName) {
                    entry.fileName -> item.copy(resumeMs = positionMs.coerceAtLeast(0L))
                    target.fileName -> item.copy(
                        resumeMs = knownPositions[item.fileName.lowercase()] ?: item.resumeMs,
                    )
                    else -> item
                }
            }
            current.copy(entries = entries, index = index)
        }
    }

    /** Called by the player every few seconds while playing. */
    fun onPosition(positionMs: Long, durationMs: Long, mediaIdentity: String?) {
        if (positionMs <= 0L || !isCurrentMedia(mediaIdentity)) return
        val entry = _state.value.current ?: return
        observedPositionIdentity = mediaIdentity
        knownPositions[entry.fileName.lowercase()] = positionMs
        val firstPosition = lastSavedPosition == 0L
        if (firstPosition || abs(positionMs - lastSavedPosition) >= POSITION_SAVE_INTERVAL_MS) {
            lastSavedPosition = positionMs
            if (streamSource) {
                positions.saveStreamInBackground(
                    entry.fileName,
                    StreamTitles.of(entry.fileName),
                    positionMs,
                    durationMs,
                )
            } else {
                positions.saveInBackground(folderName, entry.fileName, positionMs, durationMs)
            }
        }
        if (!completed && SmartStoragePolicy.countsAsInternalWatched(positionMs, durationMs)) {
            markCompleted(mediaIdentity)
        }
    }

    /** Playback reached the end of the file. */
    fun onPlaybackEnded(mediaIdentity: String?) {
        // A state change can deliver ENDED from the previous media item. Only an
        // end event for the loaded episode that already reported a position may
        // create a watched marker; an immediate end from a stale resume may not.
        if (!isCurrentMedia(mediaIdentity) || observedPositionIdentity != mediaIdentity) return
        markCompleted(mediaIdentity)
    }

    /** Saves the current position when the app stops or the screen closes. */
    fun onStop(positionMs: Long, durationMs: Long = 0L, mediaIdentity: String?) {
        if (positionMs <= 0L || completed || !isCurrentMedia(mediaIdentity)) return
        val entry = _state.value.current ?: return
        knownPositions[entry.fileName.lowercase()] = positionMs
        if (streamSource) {
            positions.saveStreamInBackground(
                entry.fileName,
                StreamTitles.of(entry.fileName),
                positionMs,
                durationMs,
            )
        } else {
            positions.saveInBackground(folderName, entry.fileName, positionMs, durationMs)
        }
    }

    /** True only when an event belongs to the episode the state currently shows. */
    private fun isCurrentMedia(mediaIdentity: String?): Boolean =
        mediaIdentity != null && mediaIdentity == _state.value.mediaIdentity

    private fun markCompleted(mediaIdentity: String?) {
        if (completed || !isCurrentMedia(mediaIdentity)) return
        val entry = _state.value.current ?: return
        completed = true
        if (!externalSource && aniListAccount.connected.value) {
            val progress = PlaybackProgress(
                folderName, entry.fileName, 0, 0, 0, entry.title,
                episodeUrl = if (streamSource) entry.fileName else "",
            )
            aniListAccount.completed(ContinueWatchingPolicy.animeTitle(progress), ContinueWatchingPolicy.episodeNumber(progress))
        }
        knownPositions[entry.fileName.lowercase()] = 0L
        if (streamSource) {
            // A finished stream leaves "Lanjut Nonton" instead of resuming at the end.
            positions.clearStreamInBackground(entry.fileName)
            Timber.d("Streaming: %s selesai diputar", entry.title)
            return
        }
        positions.clearInBackground(folderName, entry.fileName)
        // Smart Storage only owns files this app downloaded into a collection
        // folder; a video opened from another app must never enter that registry.
        if (!externalSource) {
            // App-lifetime write: the user can leave the screen the moment the video
            // ends, so this must not depend on viewModelScope staying alive.
            smartStorage.markWatchedInBackground(folderName, entry.fileName, entry.size)
        }
        Timber.d("Smart Storage: %s selesai diputar di pemutar internal", entry.fileName)
    }

    private suspend fun resumeFor(fileName: String): Long =
        runCatching { positions.positionFor(folderName, fileName) }.getOrDefault(0L)

    private fun resolveSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use 0L
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private companion object {
        const val POSITION_SAVE_INTERVAL_MS = 10_000L
        const val AUTO_ATTEMPTS = 3
        const val RESOLVE_TIMEOUT_MS = 15_000L

        /** Downloads are named `<episode-slug>_<format>_<resolution>.ext`. */
        val EPISODE_PATTERN = Regex("(?i)(?:episode|eps?)[-_ ]?(\\d{1,4}(?:[.,]\\d+)?)")

        fun episodeNumber(fileName: String): Double =
            EPISODE_PATTERN.find(fileName)?.groupValues?.get(1)?.let(EpisodeNumbers::parse)
                ?: Double.MAX_VALUE

        fun episodeTitle(fileName: String): String {
            val base = fileName.substringBeforeLast('.')
            val parts = base.split('_')
            val withoutFormat = if (parts.size >= 3) parts.dropLast(2).joinToString("_") else base
            return prettyName(withoutFormat.ifBlank { base })
        }
    }
}
