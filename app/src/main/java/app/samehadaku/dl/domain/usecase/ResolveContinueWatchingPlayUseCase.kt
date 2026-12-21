package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.data.download.StoredFolder
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.playback.PlaybackProgress
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex

/** Where a click on a "Lanjut Nonton" entry should go. */
sealed interface ContinueWatchingPlayTarget {
    data class Play(val folderName: String, val fileName: String) : ContinueWatchingPlayTarget

    /** The file was gone and there was no next episode, so the history was cleared. */
    data class Removed(val title: String) : ContinueWatchingPlayTarget
}

/**
 * Resolves a "Lanjut Nonton" entry before opening the player. If the saved file
 * was removed (for example by Smart Storage), the next episode in the same folder
 * is played instead; when no next episode exists, the stale history for that
 * anime is cleared without touching any video file.
 */
@Singleton
class ResolveContinueWatchingPlayUseCase @Inject constructor(
    private val storage: StorageWriter,
    private val positions: PlaybackPositionStore,
) {

    /** Screens may ask for a cleanup at the same time; one scan is enough. */
    private val pruneMutex = Mutex()

    suspend operator fun invoke(progress: PlaybackProgress): ContinueWatchingPlayTarget {
        if (progress.isStream) {
            return ContinueWatchingPlayTarget.Play(progress.folderName, progress.fileName)
        }
        val snapshot = inspect(progress, scanFolders())
        if (snapshot.currentExists) {
            return ContinueWatchingPlayTarget.Play(progress.folderName, progress.fileName)
        }
        snapshot.nextFile?.let { next ->
            runCatching { positions.clear(progress.folderName, progress.fileName) }
            return ContinueWatchingPlayTarget.Play(snapshot.folderName, next)
        }
        return removeHistory(progress)
    }

    /**
     * Resolves the next episode for the skip button. Returns null when the
     * current file still exists but there is no next episode to play.
     */
    suspend fun next(progress: PlaybackProgress): ContinueWatchingPlayTarget? {
        if (progress.isStream) return null
        val snapshot = inspect(progress, scanFolders())
        snapshot.nextFile?.let { next ->
            if (!snapshot.currentExists) {
                runCatching { positions.clear(progress.folderName, progress.fileName) }
            }
            return ContinueWatchingPlayTarget.Play(snapshot.folderName, next)
        }
        return if (snapshot.currentExists) {
            null
        } else {
            removeHistory(progress)
        }
    }

    /**
     * Removes downloaded history entries whose file is gone and that have no next
     * episode in the same folder. Called when "Lanjut Nonton" is shown, so stale
     * cards disappear without waiting for a tap. Returns how many anime rows were
     * cleared.
     *
     * The scan must be complete: when a storage provider is unavailable the
     * history is left alone instead of wiping every entry by mistake.
     */
    suspend fun pruneStale(): Int {
        if (!pruneMutex.tryLock()) return 0
        return try {
            pruneStale(positions.recent().first())
        } finally {
            pruneMutex.unlock()
        }
    }

    private suspend fun pruneStale(history: List<PlaybackProgress>): Int {
        // Only the newest episode of each anime is shown as a card; if that row is
        // a stream, a leftover downloaded entry must not clear it.
        val visibleDownloads = ContinueWatchingPolicy.items(
            history,
            limit = Int.MAX_VALUE,
            maxAgeMs = ContinueWatchingPolicy.MAX_HISTORY_AGE_MS,
        ).filterNot { it.isStream }
        if (visibleDownloads.isEmpty()) return 0
        val scan = runCatching { storage.scanCollectionsChecked() }.getOrNull() ?: return 0
        if (!scan.complete) return 0
        val cleared = mutableSetOf<String>()
        var removed = 0
        for (item in visibleDownloads) {
            val entry = item.progress
            val snapshot = inspect(entry, scan.folders)
            if (snapshot.currentExists || snapshot.nextFile != null) continue
            if (!cleared.add(item.key)) continue
            if (runCatching { positions.clearAnime(item.key) }.isSuccess) removed++
        }
        return removed
    }

    private suspend fun scanFolders(): List<StoredFolder> =
        runCatching { storage.scanCollections() }.getOrDefault(emptyList())

    private suspend fun inspect(
        progress: PlaybackProgress,
        folders: List<StoredFolder>,
    ): DownloadSnapshot {
        val folder = folders.firstOrNull { it.name == progress.folderName }
            ?: folders.firstOrNull {
                Names.normalizedAnimeKey(it.name) ==
                    Names.normalizedAnimeKey(progress.folderName)
            }
        val files = folder?.files?.map { file -> file.name }.orEmpty()
        val currentExists = files.any { name ->
            name.equals(progress.fileName, ignoreCase = true)
        } || runCatching {
            storage.findDownloadUri(progress.folderName, progress.fileName)
        }.getOrNull() != null
        val nextFile = ContinueWatchingPolicy.nextDownloadFile(files, progress.fileName)
        return DownloadSnapshot(
            folderName = folder?.name ?: progress.folderName,
            currentExists = currentExists,
            nextFile = nextFile,
        )
    }

    private suspend fun removeHistory(progress: PlaybackProgress): ContinueWatchingPlayTarget {
        runCatching {
            positions.clearAnime(ContinueWatchingPolicy.animeKey(progress))
        }
        return ContinueWatchingPlayTarget.Removed(ContinueWatchingPolicy.animeTitle(progress))
    }

    private data class DownloadSnapshot(
        val folderName: String,
        val currentExists: Boolean,
        val nextFile: String?,
    )
}
