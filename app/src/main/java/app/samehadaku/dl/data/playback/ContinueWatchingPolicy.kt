package app.samehadaku.dl.data.playback

import app.samehadaku.dl.core.EpisodeFiles
import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.StreamTitles
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.Episode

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
    /** Old interrupted titles leave the visible list after a month; resume data stays saved. */
    const val MAX_HISTORY_AGE_MS = 30L * 24 * 60 * 60 * 1000

    fun items(
        history: List<PlaybackProgress>,
        limit: Int = DEFAULT_LIMIT,
        now: Long = System.currentTimeMillis(),
        maxAgeMs: Long? = null,
    ): List<ContinueWatchingItem> {
        if (limit <= 0) return emptyList()
        val ordered = history
            .filter { it.positionMs > 0L && it.folderName.isNotBlank() && it.fileName.isNotBlank() }
            .filterNot { it.durationMs > 0L && it.fraction >= COMPLETED_RATIO }
            .filter { progress ->
                maxAgeMs == null || progress.updatedAt <= 0L || progress.updatedAt > now ||
                    now - progress.updatedAt <= maxAgeMs
            }
            .sortedByDescending { it.updatedAt }
        val rows = LinkedHashMap<String, ContinueWatchingItem>()
        for (progress in ordered) {
            val title = animeTitle(progress)
            val key = keyForTitle(title)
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

    /** Stable row key used by "Lanjut Nonton" and history cleanup. */
    fun animeKey(progress: PlaybackProgress): String = keyForTitle(animeTitle(progress))

    /** Row key for a downloaded folder, used when only the folder name is known. */
    fun animeKeyForFolder(folderName: String): String =
        keyForTitle(readableTitle(folderName.trim().ifBlank { "Anime" }))

    private fun keyForTitle(title: String): String =
        Names.normalizedAnimeKey(title).ifBlank { Names.toSlug(title) }

    /** Readable anime name for either a downloaded folder or a streamed episode URL. */
    fun animeTitle(progress: PlaybackProgress): String {
        if (progress.isStream) {
            streamAnimeSlug(progress.episodeUrl)?.let { slug ->
                Names.fromSlug(slug)
                    .takeIf { it.isNotBlank() && it != "Anime" }
                    ?.let { return it }
            }
            val fallback = readableTitle(
                StreamTitles.of(progress.episodeUrl, progress.title)
                    .replace(EPISODE_SUFFIX, "")
                    .trim(),
            )
            return fallback.ifBlank { "Streaming" }
        }
        val raw = progress.folderName.trim().ifBlank { Names.fromSlug(progress.fileName) }
        return readableTitle(raw)
    }

    /** Converts slug-like download folder names into readable anime titles. */
    private fun readableTitle(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return trimmed
        val looksLikeSlug = trimmed.any { it == '-' || it == '_' } ||
            trimmed.none { char -> char.isUpperCase() }
        return if (looksLikeSlug) Names.fromSlug(trimmed) else trimmed
    }

    /** Episode number for a download or stream; null when the name or URL has none. */
    fun episodeNumber(progress: PlaybackProgress): Double? {
        if (progress.isStream) {
            return streamEpisodeNumber(progress.episodeUrl)
                ?: EPISODE_IN_TITLE.find(progress.title)?.groupValues?.get(1)?.let(EpisodeNumbers::parse)
        }
        return episodeNumberOf(progress.fileName)
    }

    /** `Episode 12` from the file name or episode URL; `Lanjutkan` when unknown. */
    fun episodeLabel(progress: PlaybackProgress): String {
        episodeNumber(progress)?.let { number -> return "Episode ${EpisodeNumbers.format(number)}" }
        if (progress.isStream) return "Streaming"
        val base = progress.fileName.substringBeforeLast('.')
        return FILE_QUALITY.find(base)?.let { match ->
            "${match.groupValues[1]} ${match.groupValues[2]}"
        } ?: "Lanjutkan"
    }

    /** Episode number from an app download file name; null for old names without one. */
    fun episodeNumberOf(fileName: String): Double? {
        val base = fileName.substringBeforeLast('.')
        return FILE_EPISODE.find(base)?.groupValues?.get(1)?.let(EpisodeNumbers::parse)
    }

    /**
     * Next video file in the same anime folder after [currentFileName]. The nearest
     * higher episode wins, so a missing episode in between still moves forward.
     */
    fun nextDownloadFile(files: List<String>, currentFileName: String): String? {
        val current = episodeNumberOf(currentFileName) ?: return null
        return files.asSequence()
            .filter { name -> name != currentFileName && EpisodeFiles.isVideo(name) }
            .mapNotNull { name ->
                episodeNumberOf(name)
                    ?.takeIf { number -> number > current }
                    ?.let { number -> number to name }
            }
            .minByOrNull { it.first }
            ?.second
    }

    /**
     * Episode after [currentUrl] in a series playlist. Matches the URL first;
     * when the site returns a different URL shape, falls back to the episode
     * number parsed from the watched URL.
     */
    fun nextStreamUrl(episodes: List<Episode>, currentUrl: String): String? {
        if (episodes.isEmpty() || currentUrl.isBlank()) return null
        val normalized = UrlUtils.normalizeUrl(currentUrl)
        val index = episodes.indexOfFirst { episode ->
            UrlUtils.normalizeUrl(episode.url) == normalized
        }
        if (index >= 0) return episodes.getOrNull(index + 1)?.url
        val current = streamEpisodeNumber(currentUrl) ?: return null
        return episodes
            .filter { episode -> episode.number > current }
            .minByOrNull { episode -> episode.number }
            ?.url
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

    private fun streamEpisodeNumber(url: String): Double? {
        if (url.isBlank()) return null
        KuramanimeUrls.episodeNumber(url)?.let { return it }
        SiteMirrors.episodeRef(url)?.number?.let { return it }
        return null
    }

    private val EPISODE_SUFFIX = Regex("\\s+Episode\\s+\\d+(?:[.,]\\d+)?$", RegexOption.IGNORE_CASE)
    private val EPISODE_IN_TITLE = Regex("\\bepisode\\s*[- ]?(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)
    private val FILE_EPISODE = Regex("[ _-]episode[ _-]?(\\d{1,4}(?:[.,]\\d+)?)(?:[ _-]|$)", RegexOption.IGNORE_CASE)
    private val FILE_QUALITY = Regex("_(MKV|MP4|X265)_(360p|480p|720p|1080p|HD)$", RegexOption.IGNORE_CASE)

    private const val COMPLETED_RATIO = 0.9f
}
