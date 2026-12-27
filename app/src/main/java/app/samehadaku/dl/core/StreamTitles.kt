package app.samehadaku.dl.core

/**
 * Readable title for a streamed episode, derived from its page URL.
 *
 * Kuramanime uses two episode forms: the older `/episode/<id>/<slug>-episode-5`
 * and the newer `/anime/<id>/<slug>/episode/24`, whose last path segment is just
 * the number. Taking the last segment blindly therefore saved "24" as the title
 * and the "Lanjut Nonton" card showed no anime name, so the anime slug and the
 * episode number are read separately for that site.
 */
object StreamTitles {

    fun of(url: String, fallback: String = ""): String {
        val fromSite = if (KuramanimeUrls.isKuramanimeUrl(url)) {
            kuramanimeTitle(url)
        } else {
            null
        }
        if (!fromSite.isNullOrBlank()) return fromSite

        val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault("")
        val segment = path
            .trim('/')
            .substringAfterLast('/')
            .removeSuffix("-subtitle-indonesia")
        if (segment.isNotBlank()) {
            val title = Names.fromSlug(segment)
            if (title.isNotBlank() && title != "Anime") return title
        }
        return fallback.ifBlank { "Streaming" }
    }

    private fun kuramanimeTitle(url: String): String? {
        val anime = KuramanimeUrls.animeRef(url)?.slug?.takeIf { it.isNotBlank() }
            ?: return null
        val name = Names.fromSlug(anime)
        val number = KuramanimeUrls.episodeNumber(url) ?: return name
        return "$name Episode ${EpisodeNumbers.format(number)}"
    }
}
