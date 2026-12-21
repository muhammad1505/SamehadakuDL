package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.playback.ContinueWatchingPolicy
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.playback.PlaybackProgress
import javax.inject.Inject
import javax.inject.Singleton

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

    suspend operator fun invoke(progress: PlaybackProgress): ContinueWatchingPlayTarget {
        if (progress.isStream) {
            return ContinueWatchingPlayTarget.Play(progress.folderName, progress.fileName)
        }
        val snapshot = inspect(progress)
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
        val snapshot = inspect(progress)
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

    private suspend fun inspect(progress: PlaybackProgress): DownloadSnapshot {
        val folders = runCatching { storage.scanCollections() }.getOrDefault(emptyList())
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
