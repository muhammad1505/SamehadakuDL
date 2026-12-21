package app.samehadaku.dl.data.playback

import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.data.download.StorageWriter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Checks whether downloaded episodes in "Lanjut Nonton" still exist on disk.
 *
 * Smart Storage removes watched files in the background, so a saved resume
 * position can outlive its video. Hiding those rows keeps the list honest
 * without throwing away the position: if the folder is temporarily unavailable
 * or the file is restored, the entry can come back on a later check.
 */
@Singleton
class ContinueWatchingAvailability @Inject constructor(
    private val storage: StorageWriter,
) {

    /**
     * Returns [SmartStoragePolicy.key] values for downloaded episodes whose file
     * is no longer found. Streamed episodes are never checked because they have
     * no local file.
     */
    suspend fun missingKeys(progress: List<PlaybackProgress>): Set<String> = coroutineScope {
        progress
            .filterNot { it.isStream }
            .distinctBy { entry -> SmartStoragePolicy.key(entry.folderName, entry.fileName) }
            .map { entry ->
                async {
                    val exists = runCatching {
                        storage.findDownloadUri(entry.folderName, entry.fileName)
                    }.getOrNull() != null
                    if (exists) {
                        null
                    } else {
                        SmartStoragePolicy.key(entry.folderName, entry.fileName)
                    }
                }
            }
            .awaitAll()
            .filterNotNull()
            .toSet()
    }
}
