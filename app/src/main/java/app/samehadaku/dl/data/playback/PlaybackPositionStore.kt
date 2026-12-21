package app.samehadaku.dl.data.playback

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SmartStoragePolicy
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** One episode the player stopped in, newest first. */
data class PlaybackProgress(
    val folderName: String,
    val fileName: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    /** Episode title for a streamed episode; empty for a downloaded file. */
    val title: String = "",
    /** Episode page of a streamed episode; empty for a downloaded file. */
    val episodeUrl: String = "",
) {
    /** True when this progress belongs to a stream, not a downloaded file. */
    val isStream: Boolean get() = episodeUrl.isNotBlank()

    /** 0..1 of the video already watched; 0 when the duration is not known yet. */
    val fraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Remembers where the internal player stopped for each downloaded episode.
 * Writes are small and happen every few seconds, so the store is separate from
 * Smart Storage settings and capped to avoid unbounded growth.
 */
@Singleton
class PlaybackPositionStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    /** App-lifetime scope: a position must survive the player screen closing. */
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Keeps a final clear behind the last periodic save, so finished episodes stay hidden. */
    private val backgroundWrites = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        writeScope.launch {
            for (write in backgroundWrites) {
                try {
                    write()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    // Playback history is best-effort and must not interrupt the player.
                }
            }
        }
    }

    /** Watch history, most recently played first; what "Lanjut Nonton" reads. */
    fun recent(): Flow<List<PlaybackProgress>> = dataStore.data.map { preferences ->
        parse(preferences[KEY_POSITIONS]).map { position ->
            PlaybackProgress(
                folderName = position.folderName,
                fileName = position.fileName,
                positionMs = position.positionMs,
                durationMs = position.durationMs,
                updatedAt = position.updatedAt,
                title = position.title,
                episodeUrl = position.episodeUrl,
            )
        }
    }

    suspend fun positionFor(folderName: String, fileName: String): Long {
        val key = SmartStoragePolicy.key(folderName, fileName)
        val raw = runCatching { dataStore.data.first()[KEY_POSITIONS] }.getOrNull()
        val saved = parse(raw).firstOrNull { it.key == key } ?: return 0L
        return SmartStoragePolicy.resumablePositionMs(saved.positionMs, saved.durationMs)
    }

    /** Where the streamed episode stopped, so "Lanjut Nonton" can resume it too. */
    suspend fun streamPosition(episodeUrl: String): Long {
        if (episodeUrl.isBlank()) return 0L
        val key = SmartStoragePolicy.key(STREAM_FOLDER, episodeUrl)
        val raw = runCatching { dataStore.data.first()[KEY_POSITIONS] }.getOrNull()
        val saved = parse(raw).firstOrNull { it.key == key } ?: return 0L
        return SmartStoragePolicy.resumablePositionMs(saved.positionMs, saved.durationMs)
    }

    /**
     * Records a streamed episode. It lives in the same history as downloaded files
     * under a reserved folder name, so "Lanjut Nonton" can offer either one.
     */
    suspend fun saveStream(
        episodeUrl: String,
        title: String,
        positionMs: Long,
        durationMs: Long = 0L,
    ) {
        if (episodeUrl.isBlank()) return
        val key = SmartStoragePolicy.key(STREAM_FOLDER, episodeUrl)
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            val knownDuration = durationMs.takeIf { it > 0L }
                ?: current.firstOrNull { it.key == key }?.durationMs
                ?: 0L
            val updated = (
                current.filterNot { it.key == key } +
                    Position(
                        folderName = STREAM_FOLDER,
                        fileName = episodeUrl,
                        positionMs = SmartStoragePolicy.resumablePositionMs(
                            positionMs,
                            knownDuration,
                        ),
                        durationMs = knownDuration.coerceAtLeast(0L),
                        updatedAt = System.currentTimeMillis(),
                        title = title,
                        episodeUrl = episodeUrl,
                    )
                )
                .sortedByDescending { it.updatedAt }
                .take(MAX_ENTRIES)
            preferences[KEY_POSITIONS] = toJson(updated)
        }
    }

    fun saveStreamInBackground(
        episodeUrl: String,
        title: String,
        positionMs: Long,
        durationMs: Long = 0L,
    ) {
        backgroundWrites.trySend { saveStream(episodeUrl, title, positionMs, durationMs) }
    }

    fun clearStreamInBackground(episodeUrl: String) {
        backgroundWrites.trySend { clear(STREAM_FOLDER, episodeUrl) }
    }

    suspend fun save(
        folderName: String,
        fileName: String,
        positionMs: Long,
        durationMs: Long = 0L,
    ) {
        if (folderName.isBlank() || fileName.isBlank()) return
        val key = SmartStoragePolicy.key(folderName, fileName)
        val normalized = SmartStoragePolicy.normalizeFolder(folderName)
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            // A stop save does not know the duration; keep the last known one.
            val knownDuration = durationMs.takeIf { it > 0L }
                ?: current.firstOrNull { it.key == key }?.durationMs
                ?: 0L
            val updated = (
                current.filterNot { it.key == key } +
                    Position(
                        folderName = normalized,
                        fileName = fileName,
                        positionMs = SmartStoragePolicy.resumablePositionMs(
                            positionMs,
                            knownDuration,
                        ),
                        durationMs = knownDuration.coerceAtLeast(0L),
                        updatedAt = System.currentTimeMillis(),
                    )
                )
                .sortedByDescending { it.updatedAt }
                .take(MAX_ENTRIES)
            preferences[KEY_POSITIONS] = toJson(updated)
        }
    }

    /** Raw watch history JSON for the full backup file. */
    suspend fun exportJson(): String {
        val raw = runCatching { dataStore.data.first()[KEY_POSITIONS] }.getOrNull()
        return raw?.takeIf { it.isNotBlank() } ?: "[]"
    }

    /**
     * Merges watch history from a backup. For the same episode the newer
     * timestamp wins, and the merged list stays capped. Returns how many backup
     * entries were applied.
     */
    suspend fun restoreJson(raw: String): Int {
        val incoming = parse(raw)
        if (incoming.isEmpty()) return 0
        var applied = 0
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            val byKey = LinkedHashMap<String, Position>()
            current.forEach { entry -> byKey[entry.key] = entry }
            incoming.forEach { entry ->
                val existing = byKey[entry.key]
                if (existing == null || entry.updatedAt >= existing.updatedAt) {
                    byKey[entry.key] = entry
                    applied++
                }
            }
            val merged = byKey.values
                .sortedByDescending { it.updatedAt }
                .take(MAX_ENTRIES)
            preferences[KEY_POSITIONS] = toJson(merged)
        }
        return applied
    }

    suspend fun clear(folderName: String, fileName: String) {
        val key = SmartStoragePolicy.key(folderName, fileName)
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            val updated = current.filterNot { it.key == key }
            if (updated.size == current.size) return@edit
            if (updated.isEmpty()) {
                preferences.remove(KEY_POSITIONS)
            } else {
                preferences[KEY_POSITIONS] = toJson(updated)
            }
        }
    }

    /** Clears every downloaded episode position inside one collection folder. */
    suspend fun clearFolder(folderName: String) {
        val normalized = SmartStoragePolicy.normalizeFolder(folderName)
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            val updated = current.filterNot { entry ->
                entry.episodeUrl.isBlank() &&
                    SmartStoragePolicy.normalizeFolder(entry.folderName) == normalized
            }
            if (updated.size == current.size) return@edit
            if (updated.isEmpty()) {
                preferences.remove(KEY_POSITIONS)
            } else {
                preferences[KEY_POSITIONS] = toJson(updated)
            }
        }
    }

    /** Clears every saved episode position for one anime, across downloads and streams. */
    suspend fun clearAnime(animeKey: String) {
        if (animeKey.isBlank()) return
        dataStore.edit { preferences ->
            val current = parse(preferences[KEY_POSITIONS])
            val updated = current.filterNot { entry ->
                val title = ContinueWatchingPolicy.animeTitle(entry.toProgress())
                Names.normalizedAnimeKey(title).ifBlank { Names.toSlug(title) } == animeKey
            }
            if (updated.size != current.size) {
                if (updated.isEmpty()) preferences.remove(KEY_POSITIONS)
                else preferences[KEY_POSITIONS] = toJson(updated)
            }
        }
    }

    /** Clears the entire visible and hidden resume history; downloaded videos stay untouched. */
    suspend fun clearAll() {
        dataStore.edit { preferences -> preferences.remove(KEY_POSITIONS) }
    }

    /** Fire-and-forget variant used when the player is closing or the app stops. */
    fun saveInBackground(
        folderName: String,
        fileName: String,
        positionMs: Long,
        durationMs: Long = 0L,
    ) {
        backgroundWrites.trySend { save(folderName, fileName, positionMs, durationMs) }
    }

    fun clearInBackground(folderName: String, fileName: String) {
        backgroundWrites.trySend { clear(folderName, fileName) }
    }

    private fun parse(raw: String?): List<Position> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val folder = item.optString("folder").trim()
                    val file = item.optString("file").trim()
                    if (folder.isBlank() || file.isBlank()) continue
                    add(
                        Position(
                            folderName = SmartStoragePolicy.normalizeFolder(folder),
                            fileName = file,
                            positionMs = item.optLong("positionMs", 0L).coerceAtLeast(0L),
                            durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L),
                            updatedAt = item.optLong("updatedAt", 0L),
                            title = item.optString("title").trim(),
                            episodeUrl = item.optString("episodeUrl").trim(),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun toJson(entries: List<Position>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("folder", entry.folderName)
                    put("file", entry.fileName)
                    put("positionMs", entry.positionMs)
                    put("durationMs", entry.durationMs)
                    put("updatedAt", entry.updatedAt)
                    if (entry.title.isNotBlank()) put("title", entry.title)
                    if (entry.episodeUrl.isNotBlank()) put("episodeUrl", entry.episodeUrl)
                },
            )
        }
        return array.toString()
    }

    private data class Position(
        val folderName: String,
        val fileName: String,
        val positionMs: Long,
        val durationMs: Long,
        val updatedAt: Long,
        val title: String = "",
        val episodeUrl: String = "",
    ) {
        val key: String get() = SmartStoragePolicy.key(folderName, fileName)

        fun toProgress() = PlaybackProgress(
            folderName = folderName,
            fileName = fileName,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = updatedAt,
            title = title,
            episodeUrl = episodeUrl,
        )
    }

    companion object {
        /** Reserved folder name for streamed episodes in the shared history. */
        const val STREAM_FOLDER = "stream"

        private const val MAX_ENTRIES = 300
        private val KEY_POSITIONS = stringPreferencesKey("playback_positions")
    }
}
