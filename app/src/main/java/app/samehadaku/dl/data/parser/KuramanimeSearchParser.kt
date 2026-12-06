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
 * The site answers with two different markups for the same list: a desktop page where
 * every card is a `.product__item` and a mobile page where each card is a
 * `.product__sidebar__view__item` wrapped in its own `<a>` (the app always requests the
 * mobile one). Both are read here, otherwise the mobile markup would parse to nothing.
 *
 * The poster carries the thumbnail in `data-setbg`, the title sits in `h5`, the
 * type/quality chips are `<li>` entries and the airing status lives in a hidden
 * `.d-none span` (SELESAI/ONGOING). Cards without an `/anime/<id>/<slug>` link are
 * ignored so episode or property links never leak into the search list.
 */
object KuramanimeSearchParser {

    fun parse(html: String, pageUrl: String): List<AnimeSearchResult> {
        val document = Jsoup.parse(html, pageUrl)
        val root = document.selectFirst("#animeList") ?: document
        val results = linkedMapOf<String, AnimeSearchResult>()

        for (card in cards(root)) {
            val result = fromCard(card, pageUrl) ?: continue
            results.putIfAbsent(result.slug, result)
        }

        // Last resort when the card markup changes again: keep every anime link so the
        // search still returns something instead of an empty list.
        if (results.isEmpty()) {
            for (anchor in root.select("a[href]")) {
                val url = UrlUtils.resolve(pageUrl, anchor.attr("href")) ?: continue
                val ref = KuramanimeUrls.animeRef(url) ?: continue
                val title = anchor.text().trim().ifBlank { Names.fromSlug(ref.slug) }
                results.putIfAbsent(
                    ref.slug,
                    AnimeSearchResult(
                        title = title,
                        url = UrlUtils.normalizeUrl(url),
                        slug = ref.slug,
                        source = SOURCE,
                    ),
                )
            }
        }
        return results.values.toList()
    }

    /** Desktop cards first, then the mobile card, then the mobile list wrapper. */
    private fun cards(root: Element): List<Element> {
        val desktop = root.select(".product__item")
        if (desktop.isNotEmpty()) return desktop
        val mobile = root.select(".product__sidebar__view__item")
        if (mobile.isNotEmpty()) return mobile
        return root.select(".filter__gallery")
    }

    private fun fromCard(card: Element, pageUrl: String): AnimeSearchResult? {
        // Desktop keeps the link inside the card, mobile wraps the card with it. The
        // wrapping anchor wins, then any anchor in the card that points at an anime
        // page — property/quality chips must never replace the anime link.
        val hrefs = buildList {
            card.parents().firstOrNull { it.tagName() == "a" && it.hasAttr("href") }
                ?.let { add(it.attr("href")) }
            card.select("a[href]").forEach { add(it.attr("href")) }
        }
        val url = hrefs.mapNotNull { UrlUtils.resolve(pageUrl, it) }
            .firstOrNull { KuramanimeUrls.isAnimePage(it) }
            ?: return null
        val ref = KuramanimeUrls.animeRef(url) ?: return null

        val title = card.selectFirst("h5")?.text()?.trim()?.ifBlank { null }
            ?: card.selectFirst(".product__item__text h5 a")?.text()?.trim()?.ifBlank { null }
            ?: card.text().trim().ifBlank { null }
            ?: Names.fromSlug(ref.slug)

        val labels = card.select(".product__item__text ul li, .view-v2 ul li")
            .map { it.text().trim() }
            .filter { it.isNotBlank() }
        val status = card.selectFirst(".d-none span")?.text()?.trim()
            ?.lowercase()
            ?.replaceFirstChar { it.uppercase() }
            ?.ifBlank { null }

        // Desktop puts the poster on `.product__item__pic`, mobile on the card itself.
        val imageUrl = card.attr("data-setbg").trim()
            .ifBlank { card.selectFirst("[data-setbg]")?.attr("data-setbg")?.trim().orEmpty() }
            .ifBlank { null }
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
