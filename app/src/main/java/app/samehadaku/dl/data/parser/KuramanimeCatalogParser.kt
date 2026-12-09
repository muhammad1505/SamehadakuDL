package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.AnimeSearchResult
import java.net.URI
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Reads the poster cards on Kuramanime's catalog pages (`/quick/ongoing` and
 * `/anime`). The markup is the same mobile card used on the search page, but the
 * `Ep x / y` chip is what makes the home rows useful, so it is kept as the label.
 * Popular cards use that chip for the score instead, which is shown with a star.
 */
object KuramanimeCatalogParser {

    fun parse(html: String, pageUrl: String): List<AnimeSearchResult> {
        val document = Jsoup.parse(html, pageUrl)
        val root = document.selectFirst("#animeList") ?: document
        val cards = root.select(".product__sidebar__view__item.set-bg")
            .ifEmpty { root.select(".product__sidebar__view__item") }

        val results = linkedMapOf<String, AnimeSearchResult>()
        for (card in cards) {
            val result = fromCard(card, pageUrl) ?: continue
            results.putIfAbsent(result.slug, result)
        }
        return results.values.toList()
    }

    private fun fromCard(card: Element, pageUrl: String): AnimeSearchResult? {
        val href = buildList {
            card.parents().firstOrNull { it.tagName() == "a" && it.hasAttr("href") }
                ?.let { add(it.attr("href")) }
            card.select("a[href]").forEach { add(it.attr("href")) }
        }.mapNotNull { UrlUtils.resolve(pageUrl, it) }
            .firstOrNull { KuramanimeUrls.isAnimePage(it) }
            ?: return null

        val ref = KuramanimeUrls.animeRef(href) ?: return null
        val title = card.selectFirst(".sidebar-title-h5")?.text()?.clean()
            ?.ifBlank { null }
            ?: card.selectFirst("h5")?.text()?.clean()?.ifBlank { null }
            ?: Names.fromSlug(ref.slug)
        if (title.isBlank()) return null

        val chip = card.selectFirst(".ep")?.text()?.clean().orEmpty()
        val episodeLabel = when {
            chip.isBlank() -> null
            chip.contains("ep", ignoreCase = true) -> chip
            card.selectFirst(".ep .fa-star") != null -> "★ $chip"
            else -> chip
        }

        val cover = card.attr("data-setbg").trim().ifBlank { null }
            ?.let { UrlUtils.resolve(pageUrl, it) }

        return AnimeSearchResult(
            title = title,
            url = animeUrl(href, ref.id, ref.slug),
            slug = ref.slug,
            type = card.selectFirst(".view")?.text()?.clean()?.ifBlank { null },
            episodeLabel = episodeLabel,
            imageUrl = cover,
            source = SOURCE,
        )
    }

    /** Keeps the domain that served the list but drops the `/episode/...` suffix. */
    private fun animeUrl(href: String, id: String, slug: String): String {
        val base = try {
            val uri = URI(href)
            "${uri.scheme ?: "https"}://${uri.host ?: "v20.kuramanime.ing"}"
        } catch (_: Exception) {
            KuramanimeUrls.DEFAULT_BASE
        }
        return "$base/anime/$id/$slug/"
    }

    private fun String.clean(): String = replace(Regex("\\s+"), " ").trim()

    private const val SOURCE = "Kuramanime"
}
