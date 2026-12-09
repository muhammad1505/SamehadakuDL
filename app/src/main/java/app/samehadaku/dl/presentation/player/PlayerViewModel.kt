package app.samehadaku.dl.presentation.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.smartstorage.SmartStorageManager
import app.samehadaku.dl.data.stream.StreamPlaybackStore
import app.samehadaku.dl.presentation.util.prettyName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** One playable episode inside the collection folder the player was opened from. */
data class PlayerEntry(
    val fileName: String,
    val title: String,
    val uri: Uri,
    val size: Long,
    val resumeMs: Long,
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
) {
    val current: PlayerEntry? get() = entries.getOrNull(index)
    val uri: Uri? get() = current?.uri
    val title: String get() = current?.title ?: folderLabel
    val resumeMs: Long get() = current?.resumeMs ?: 0L
    val size: Long get() = current?.size ?: 0L
    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index < entries.lastIndex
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
    private val streamStore: StreamPlaybackStore,
) : ViewModel() {

    private val folderName: String = savedStateHandle.get<String>("folder").orEmpty()
    private val fileName: String = savedStateHandle.get<String>("file").orEmpty()

    /** Set when the player was opened from another app through "Buka dengan". */
    private val sourceUri: String = savedStateHandle.get<String>("uri").orEmpty()

    private val externalSource: Boolean get() = sourceUri.isNotBlank()

    /**
     * Set when the server picker handed over a resolved streaming link. A local or
     * external route never consumes a leftover session, so opening a downloaded
     * episode after streaming still plays the file.
     */
    private val streamSession: StreamPlaybackStore.Session? = streamStore.current()
        ?.takeIf { folderName.isBlank() && sourceUri.isBlank() }

    private val streamSource: Boolean get() = streamSession != null

    private val _state = MutableStateFlow(
        PlayerUiState(folderLabel = prettyName(folderName)),
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var lastSavedPosition = 0L
    private var completed = false

    /** Latest position per episode, so jumping back within one session resumes correctly. */
    private val knownPositions = mutableMapOf<String, Long>()

    init {
        viewModelScope.launch { prepare() }
    }

    private suspend fun prepare() {
        streamSession?.let { session ->
            prepareStream(session)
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
        val startIndex = entries.indexOfFirst { it.fileName.equals(fileName, true) }
        if (startIndex < 0) {
            _state.update {
                it.copy(
                    loading = false,
                    error = "File tidak ditemukan. Mungkin sudah dipindahkan atau dihapus.",
                )
            }
            return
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
     * Streams one episode from a resolved host link. The UI, controls and service are
     * the same as a downloaded episode; only the media item carries the host headers
     * and no position is written to the local history.
     */
    private fun prepareStream(session: StreamPlaybackStore.Session) {
        val uri = runCatching { Uri.parse(session.mediaUrl) }.getOrNull()
        if (uri == null) {
            _state.update {
                it.copy(loading = false, error = "Tautan streaming tidak valid.", isStream = true)
            }
            return
        }
        val entry = PlayerEntry(
            fileName = session.episodeUrl,
            title = session.title,
            uri = uri,
            size = 0L,
            resumeMs = 0L,
        )
        _state.update {
            it.copy(
                loading = false,
                folderLabel = "Streaming • ${session.hostLabel}",
                entries = listOf(entry),
                index = 0,
                isStream = true,
                streamHeaders = session.headers,
            )
        }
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
    fun onPosition(positionMs: Long, durationMs: Long) {
        if (positionMs <= 0L) return
        val entry = _state.value.current ?: return
        knownPositions[entry.fileName.lowercase()] = positionMs
        val firstPosition = lastSavedPosition == 0L
        if (!streamSource &&
            (firstPosition || abs(positionMs - lastSavedPosition) >= POSITION_SAVE_INTERVAL_MS)
        ) {
            lastSavedPosition = positionMs
            positions.saveInBackground(folderName, entry.fileName, positionMs, durationMs)
        }
        if (!completed && durationMs > 0L && positionMs >= durationMs * WATCHED_RATIO) {
            markCompleted()
        }
    }

    /** Playback reached the end of the file. */
    fun onPlaybackEnded() {
        markCompleted()
    }

    /** Saves the current position when the app stops or the screen closes. */
    fun onStop(positionMs: Long, durationMs: Long = 0L) {
        if (positionMs <= 0L || completed) return
        val entry = _state.value.current ?: return
        knownPositions[entry.fileName.lowercase()] = positionMs
        if (!streamSource) {
            positions.saveInBackground(folderName, entry.fileName, positionMs, durationMs)
        }
    }

    private fun markCompleted() {
        if (completed) return
        val entry = _state.value.current ?: return
        completed = true
        knownPositions[entry.fileName.lowercase()] = 0L
        if (streamSource) {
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
        const val WATCHED_RATIO = 0.9

        /** Downloads are named `<episode-slug>_<format>_<resolution>.ext`. */
        val EPISODE_PATTERN = Regex("(?i)(?:episode|eps?)[-_ ]?(\\d{1,4})")

        fun episodeNumber(fileName: String): Int =
            EPISODE_PATTERN.find(fileName)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE

        fun episodeTitle(fileName: String): String {
            val base = fileName.substringBeforeLast('.')
            val parts = base.split('_')
            val withoutFormat = if (parts.size >= 3) parts.dropLast(2).joinToString("_") else base
            return prettyName(withoutFormat.ifBlank { base })
        }
    }
}
