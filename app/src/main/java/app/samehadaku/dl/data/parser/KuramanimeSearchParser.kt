package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.AnimeSearchResult
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Reads the anime cards on a Kuramanime search page (`/anime?search=<judul>`).
 *
 * Every card is a `.product__item` under `#animeList`: the poster carries the
 * thumbnail in `data-setbg`, the title sits in `h5 a`, the type/quality chips are
 * plain `<li>` entries and the airing status lives in a hidden `.d-none span`
 * (SELESAI/ONGOING). Cards without an `/anime/<id>/<slug>` link are ignored so
 * episode or property links never leak into the search list.
 */
object KuramanimeSearchParser {

    fun parse(html: String, pageUrl: String): List<AnimeSearchResult> {
        val document = Jsoup.parse(html, pageUrl)
        val root = document.selectFirst("#animeList") ?: document
        val results = linkedMapOf<String, AnimeSearchResult>()

        for (card in root.select(".product__item")) {
            val result = fromCard(card, pageUrl) ?: continue
            results.putIfAbsent(result.slug, result)
        }
        return results.values.toList()
    }

    private fun fromCard(card: Element, pageUrl: String): AnimeSearchResult? {
        val url = card.select("a[href]")
            .mapNotNull { anchor -> UrlUtils.resolve(pageUrl, anchor.attr("href")) }
            .firstOrNull { KuramanimeUrls.isAnimePage(it) }
            ?: return null
        val ref = KuramanimeUrls.animeRef(url) ?: return null

        val title = card.selectFirst(".product__item__text h5 a")?.text()?.trim()
            ?.ifBlank { null }
            ?: card.selectFirst("h5")?.text()?.trim()?.ifBlank { null }
            ?: Names.fromSlug(ref.slug)

        val labels = card.select(".product__item__text ul li")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        val status = card.selectFirst(".d-none span")?.text()?.trim()
            ?.lowercase()
            ?.replaceFirstChar { it.uppercase() }
            ?.ifBlank { null }

        val imageUrl = card.selectFirst(".product__item__pic")
            ?.attr("data-setbg")
            ?.trim()
            ?.ifBlank { null }
            ?.let { UrlUtils.resolve(pageUrl, it) }

        return AnimeSearchResult(
            title = title.ifBlank { ref.slug },
            url = UrlUtils.normalizeUrl(url),
            slug = ref.slug,
            type = labels.firstOrNull(),
            episodeLabel = status,
            imageUrl = imageUrl,
            source = SOURCE,
        )
    }

    private const val SOURCE = "Kuramanime"
}
