package app.samehadaku.dl.core

import java.net.URI

/**
 * Kuramanime URLs differ from Samehadaku in every part that matters: the anime page
 * carries a numeric id (`/anime/1351/title`), episodes live under `/episode/<id>/...`
 * and the site moves between numeric domains (`kuramanime.com`, `v20.kuramanime.com`,
 * ...). These helpers stay pure so they can be unit tested without network access.
 */
object KuramanimeUrls {

    /** Domain that currently answers; old links are rewritten onto it when they fail. */
    const val DEFAULT_BASE = "https://v20.kuramanime.ing"

    /**
     * Known entry points used to rediscover the active domain after the site moves.
     * Apex hosts redirect to the current numbered host, so the client can learn the
     * new base without an app update.
     */
    val SEED_BASES = listOf(
        "https://kuramanime.ing",
        "https://kuramanime.bet",
        "https://kuramanime.com",
        "https://kuramanime.net",
    )

    private val EPISODE_PATH = Regex("/episode/(\\d+)", RegexOption.IGNORE_CASE)
    private val ANIME_PATH = Regex("/anime/(\\d+)(?:/([^/?#]+))?", RegexOption.IGNORE_CASE)
    private val EPISODE_NUMBER = Regex("-episode-(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)

    /** Newer episode pages end in `/episode/24` instead of `-episode-24`. */
    private val EPISODE_NUMBER_SEGMENT = Regex("/(?:episode|ep)/(\\d+(?:[.,]\\d+)?)(?:[/?#]|$)", RegexOption.IGNORE_CASE)

    /** True for every domain the site served from so far, including old `v20.` hosts. */
    fun isKuramanimeHost(host: String?): Boolean =
        host?.contains("kuramanime", ignoreCase = true) == true

    fun isKuramanimeUrl(url: String): Boolean = isKuramanimeHost(UrlUtils.hostOf(url))

    /** `/episode/1234/title-episode-5` -> `1234`. */
    fun episodeId(url: String): String? = EPISODE_PATH.find(pathOf(url))?.groupValues?.get(1)

    /** Episode number read from the slug; Kuramanime episode ids are not numbers of episodes. */
    fun episodeNumber(url: String): Double? {
        val path = pathOf(url)
        EPISODE_NUMBER.find(path)?.let { match ->
            EpisodeNumbers.parse(match.groupValues[1])?.let { return it }
        }
        return EpisodeNumbers.parse(EPISODE_NUMBER_SEGMENT.find(path)?.groupValues?.get(1))
    }

    data class AnimeRef(val id: String, val slug: String)

    /** `/anime/1351/some-title` -> id + slug; null for episode pages. */
    fun animeRef(url: String): AnimeRef? {
        val match = ANIME_PATH.find(pathOf(url)) ?: return null
        val id = match.groupValues[1]
        val slug = match.groupValues[2].ifBlank { "anime-$id" }
        return AnimeRef(id, slug)
    }

    fun isAnimePage(url: String): Boolean = animeRef(url) != null

    fun isEpisodePage(url: String): Boolean = episodeId(url) != null

    /**
     * Rewrites an old/numeric domain onto the base that currently answers. Path, query
     * and fragment are kept so stored links survive a domain change.
     */
    fun withBase(url: String, base: String): String {
        val root = base.trimEnd('/')
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return url
        }
        val path = uri.rawPath.orEmpty().ifBlank { "/" }
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
        return "$root$path$query$fragment"
    }

    private fun pathOf(url: String): String = try {
        URI(url).path.orEmpty()
    } catch (_: Exception) {
        url
    }
}
