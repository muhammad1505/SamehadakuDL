package app.samehadaku.dl.data.playback

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.StreamTitles

/**
 * One anime row in "Lanjut Nonton": the most recent episode the user stopped in.
 * Several episodes of the same series collapse into one row, so the home screen
 * stays a list of anime titles instead of a pile of episodes.
 */
data class ContinueWatchingItem(
    val key: String,
    val title: String,
    val episodeLabel: String,
    val progress: PlaybackProgress,
) {
    val isStream: Boolean get() = progress.isStream
    val fraction: Float get() = progress.fraction
    val positionMs: Long get() = progress.positionMs
    val durationMs: Long get() = progress.durationMs
}

/**
 * Groups the shared watch history (downloaded files and streamed episodes) by
 * anime title. The newest entry of each title wins and the order follows the
 * last time each anime was watched.
 */
object ContinueWatchingPolicy {

    /** Enough rows to cover a watch list without crowding the home screen. */
    const val DEFAULT_LIMIT = 8

    fun items(
        history: List<PlaybackProgress>,
        limit: Int = DEFAULT_LIMIT,
    ): List<ContinueWatchingItem> {
        if (limit <= 0) return emptyList()
        val ordered = history
            .filter { it.positionMs > 0L && it.folderName.isNotBlank() && it.fileName.isNotBlank() }
            .sortedByDescending { it.updatedAt }
        val rows = LinkedHashMap<String, ContinueWatchingItem>()
        for (progress in ordered) {
            val title = animeTitle(progress)
            val key = Names.normalizedAnimeKey(title).ifBlank { Names.toSlug(title) }
            if (rows.containsKey(key)) continue
            rows[key] = ContinueWatchingItem(
                key = key,
                title = title,
                episodeLabel = episodeLabel(progress),
                progress = progress,
            )
            if (rows.size >= limit) break
        }
        return rows.values.toList()
    }

    /** Readable anime name for either a downloaded folder or a streamed episode URL. */
    fun animeTitle(progress: PlaybackProgress): String {
        if (progress.isStream) {
            streamAnimeSlug(progress.episodeUrl)?.let { slug ->
                Names.fromSlug(slug)
                    .takeIf { it.isNotBlank() && it != "Anime" }
                    ?.let { return it }
            }
            val fallback = StreamTitles.of(progress.episodeUrl, progress.title)
                .replace(EPISODE_SUFFIX, "")
                .trim()
            return fallback.ifBlank { "Streaming" }
        }
        return progress.folderName.trim().ifBlank { Names.fromSlug(progress.fileName) }
    }

    /** `Episode 12` from the file name or episode URL; `Lanjutkan` when unknown. */
    fun episodeLabel(progress: PlaybackProgress): String {
        if (progress.isStream) {
            val number = streamEpisodeNumber(progress.episodeUrl)
                ?: EPISODE_IN_TITLE.find(progress.title)?.groupValues?.get(1)?.toIntOrNull()
            return if (number != null) "Episode $number" else "Streaming"
        }
        val base = progress.fileName.substringBeforeLast('.')
        val number = FILE_EPISODE.find(base)?.groupValues?.get(1)?.toIntOrNull()
        if (number != null) return "Episode $number"
        return FILE_QUALITY.find(base)?.let { match ->
            "${match.groupValues[1]} ${match.groupValues[2]}"
        } ?: "Lanjutkan"
    }

    private fun streamAnimeSlug(url: String): String? {
        if (url.isBlank()) return null
        if (KuramanimeUrls.isKuramanimeUrl(url)) {
            KuramanimeUrls.animeRef(url)?.slug
                ?.takeIf { it.isNotBlank() && !it.startsWith("anime-") }
                ?.let { return it }
        }
        SiteMirrors.episodeRef(url)?.animeSlug?.takeIf { it.isNotBlank() }?.let { return it }
        return null
    }

    private fun streamEpisodeNumber(url: String): Int? {
        if (url.isBlank()) return null
        KuramanimeUrls.episodeNumber(url)?.let { return it }
        SiteMirrors.episodeRef(url)?.number?.let { return it }
        return null
    }

    private val EPISODE_SUFFIX = Regex("\\s+Episode\\s+\\d+$", RegexOption.IGNORE_CASE)
    private val EPISODE_IN_TITLE = Regex("\\bepisode\\s*[- ]?(\\d+)", RegexOption.IGNORE_CASE)
    private val FILE_EPISODE = Regex("[ _-]episode[ _-]?(\\d{1,4})(?:[ _-]|$)", RegexOption.IGNORE_CASE)
    private val FILE_QUALITY = Regex("_(MKV|MP4|X265)_(360p|480p|720p|1080p|HD)$", RegexOption.IGNORE_CASE)
}
