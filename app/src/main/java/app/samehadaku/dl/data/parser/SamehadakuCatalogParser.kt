package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.AnimeSearchResult
import java.net.URI
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Reads the poster cards on Samehadaku's anime list (`/anime/?order=update`).
 * Latest-release cards point at an episode page, so the anime page is rebuilt from
 * the episode slug; popular cards already link to `/anime/<slug>/` directly.
 */
object SamehadakuCatalogParser {

    fun parse(html: String, pageUrl: String): List<AnimeSearchResult> {
        val document = Jsoup.parse(html, pageUrl)
        val cards = document.select("article.bs .bsx")
        val results = linkedMapOf<String, AnimeSearchResult>()
        for (card in cards) {
            val result = fromCard(card, pageUrl) ?: continue
            results.putIfAbsent(result.slug, result)
        }
        return results.values.toList()
    }

    private fun fromCard(card: Element, pageUrl: String): AnimeSearchResult? {
        val anchor = card.selectFirst("a[href]") ?: return null
        val href = UrlUtils.resolve(pageUrl, anchor.attr("href")) ?: return null
        val host = try {
            URI(href).host.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (host.isBlank()) return null

        val path = try {
            URI(href).path.orEmpty()
        } catch (_: Exception) {
            ""
        }
        val animeUrl = if (path.trim('/').startsWith("anime/")) {
            UrlUtils.normalizeUrl(href)
        } else {
            val slug = SiteMirrors.episodeRef(href)?.animeSlug ?: return null
            "https://$host/anime/$slug/"
        }
        val slug = UrlUtils.lastPathSegment(animeUrl).ifBlank { return null }

        val titleBox = card.selectFirst(".tt")
        val title = sequenceOf(
            titleBox?.ownText(),
            card.selectFirst("h2")?.text(),
            anchor.attr("title"),
        ).mapNotNull { it?.cleanSeriesTitle()?.ifBlank { null } }
            .firstOrNull()
            ?: Names.fromSlug(slug)
        if (title.isBlank()) return null

        val cover = card.selectFirst("img")?.attr("src")?.trim()?.ifBlank { null }
            ?.let { UrlUtils.resolve(pageUrl, it) }

        return AnimeSearchResult(
            title = title,
            url = animeUrl,
            slug = slug,
            type = card.selectFirst(".typez")?.text()?.trim()?.ifBlank { null },
            episodeLabel = card.selectFirst(".epx")?.text()?.trim()?.ifBlank { null },
            imageUrl = cover,
            source = SOURCE,
        )
    }

    private fun String.cleanSeriesTitle(): String = replace(Regex("\\s+"), " ")
        .replace(EPISODE_MARKER, "")
        .replace(BATCH_MARKER, "")
        .replace(SUBTITLE_MARKER, "")
        .trim()

    private val EPISODE_MARKER = Regex(
        "\\s+(?:episode|ep\\.?)\\s*\\d+(?:\\s*[-–]\\s*\\d+)?.*$",
        RegexOption.IGNORE_CASE,
    )
    private val BATCH_MARKER = Regex("\\s+batch.*$", RegexOption.IGNORE_CASE)
    private val SUBTITLE_MARKER = Regex("\\s+subtitle\\s+indonesia.*$", RegexOption.IGNORE_CASE)
    private const val SOURCE = "Samehadaku"
}
