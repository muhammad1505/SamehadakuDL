package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Kuramanime's `/schedule` page lists ongoing anime as poster cards inside
 * `#animeList`. Current cards use `.product__item`; older mirrors use
 * `.product__sidebar__view__item`. Both include the title, poster, next episode,
 * and estimated release day/time. The page is paginated, so callers read several pages.
 */
object KuramanimeScheduleParser {

    private val DAY_NAMES = listOf(
        "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu",
    )

    fun parse(html: String, pageUrl: String): List<ReleaseScheduleItem> {
        val document = Jsoup.parse(html, pageUrl)
        return document.select(
            "#animeList .product__item, #animeList .product__sidebar__view__item",
        )
            .mapNotNull { card -> parseCard(card, pageUrl) }
    }

    private fun parseCard(card: Element, pageUrl: String): ReleaseScheduleItem? {
        val anchor = card.selectFirst("a[href*='/anime/']")
            ?: card.parents().firstOrNull { parent ->
                parent.tagName() == "a" && parent.hasAttr("href")
            }
            ?: return null
        val titleElement = card.selectFirst(
            ".sidebar-title-h5, .product__item__text h5 a, .product__item__text h5, h5 a",
        )
        val title = titleElement?.attr("title").orEmpty().ifBlank {
            titleElement?.text().orEmpty()
        }.clean()
        if (title.isBlank()) return null

        val href = anchor.attr("href").takeIf(String::isNotBlank)
            ?.let { UrlUtils.resolve(pageUrl, it) }
        val info = card.select(".view span, .view-end span[class*=actual-schedule-info]")
            .joinToString(" ") { it.text().clean() }
        val day = DAY_NAMES.firstOrNull { info.contains(it, ignoreCase = true) }
            ?: "Tidak Tentu"
        val time = TIME_REGEX.find(info)?.value
        val episode = card.selectFirst("span[class^=actual-schedule-ep]")
            ?.text()
            ?.let { EPISODE_REGEX.find(it)?.groupValues?.getOrNull(1) }
            ?.let { "Ep $it" }
        val coverUrl = card.attr("data-setbg").ifBlank {
            card.selectFirst("[data-setbg]")?.attr("data-setbg").orEmpty()
        }
        val cover = coverUrl.takeIf(String::isNotBlank)
            ?.let { UrlUtils.resolve(pageUrl, it) }
        val rating = card.selectFirst(".score, .rating, .ep:has(.fa-star)")?.text()
            ?.let { RATING_REGEX.find(it)?.groupValues?.getOrNull(1) }
            ?.replace(',', '.')
        val status = when {
            info.contains("libur", ignoreCase = true) -> "Libur"
            info.contains("delay", ignoreCase = true) ||
                info.contains("tunda", ignoreCase = true) -> "Delay"
            else -> null
        }
        return ReleaseScheduleItem(
            day = day,
            title = title,
            time = time,
            episode = episode,
            status = status,
            url = href,
            coverUrl = cover,
            rating = rating,
        )
    }

    private fun String.clean(): String = replace(Regex("\\s+"), " ").trim()

    private val TIME_REGEX = Regex("\\b(?:[01]?\\d|2[0-3])[:.]\\d{2}\\b")
    private val EPISODE_REGEX = Regex("(\\d+)")
    private val RATING_REGEX = Regex("\\b([0-9]{1,2}[.,][0-9]{1,2})\\b")
}
