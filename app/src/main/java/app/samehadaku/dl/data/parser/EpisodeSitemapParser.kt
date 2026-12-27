package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.Episode
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/**
 * WordPress exposes every episode as a post in `wp-sitemap-posts-post-N.xml`.
 * The anime page itself only keeps the latest 100 episodes, so the sitemap is the
 * only site-provided way to reach the older half of a long-running series or an
 * episode that a cached list dropped.
 *
 * Pure Kotlin + Jsoup, no network: the repository fetches the XML.
 */
object EpisodeSitemapParser {

    /** All `<loc>` targets of a sitemap or sitemap index. */
    fun urls(xml: String): List<String> {
        if (xml.isBlank()) return emptyList()
        return runCatching {
            Jsoup.parse(xml, "", Parser.xmlParser())
                .select("loc")
                .map { it.text().trim() }
                .filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    /**
     * Episode URLs that belong to [animeSlug]. Episode post slugs normally repeat
     * the anime slug (`one-piece-episode-1080`), so the same season normalization
     * used by the rest of the app applies here.
     */
    fun episodes(xml: String, animeSlug: String): List<Episode> {
        if (xml.isBlank() || animeSlug.isBlank()) return emptyList()
        val episodes = linkedMapOf<Double, Episode>()
        for (url in urls(xml)) {
            val host = UrlUtils.hostOf(url) ?: continue
            if (!UrlUtils.isSamehadakuHost(host)) continue
            val ref = SiteMirrors.episodeRef(url) ?: continue
            if (!ref.animeSlug.equals(animeSlug, ignoreCase = true) &&
                !Names.sameAnime(ref.animeSlug, animeSlug)
            ) {
                continue
            }
            episodes.putIfAbsent(
                ref.number,
                Episode(
                    number = ref.number,
                    url = UrlUtils.normalizeUrl(url),
                    slug = UrlUtils.lastPathSegment(url),
                ),
            )
        }
        return episodes.values.sortedBy { it.number }
    }
}
