package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Kuramanime's `/schedule` page lists ongoing anime as small poster cards inside
 * `#animeList`. Each card carries the title, the poster (`data-setbg`), the next
 * episode number and a line such as `Senin (04:39 WIB)`; anime without a fixed day
 * say `Tidak Tentu`. The page is paginated, so callers read several pages.
 */
object KuramanimeScheduleParser {

    private val DAY_NAMES = listOf(
        "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu",
    )

    fun parse(html: String, pageUrl: String): List<ReleaseScheduleItem> {
        val document = Jsoup.parse(html, pageUrl)
        return document.select("#animeList .product__sidebar__view__item")
            .mapNotNull { card -> parseCard(card, pageUrl) }
    }

    private fun parseCard(card: Element, pageUrl: String): ReleaseScheduleItem? {
        val anchor = card.parents().firstOrNull { parent ->
            parent.tagName() == "a" && parent.hasAttr("href")
        } ?: card.parent() ?: return null
        val title = card.selectFirst(".sidebar-title-h5")?.text()?.clean().orEmpty()
        if (title.isBlank()) return null

        val href = anchor.attr("href").takeIf(String::isNotBlank)
            ?.let { UrlUtils.resolve(pageUrl, it) }
        val info = card.selectFirst(".view span")?.text()?.clean().orEmpty()
        val day = DAY_NAMES.firstOrNull { info.contains(it, ignoreCase = true) }
            ?: "Tidak Tentu"
        val time = TIME_REGEX.find(info)?.value
        val episode = card.selectFirst("span[class^=actual-schedule-ep]")
            ?.text()
            ?.let { EPISODE_REGEX.find(it)?.groupValues?.getOrNull(1) }
            ?.let { "Ep $it" }
        val cover = card.attr("data-setbg").takeIf(String::isNotBlank)
            ?.let { UrlUtils.resolve(pageUrl, it) }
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
        )
    }

    private fun String.clean(): String = replace(Regex("\\s+"), " ").trim()

    private val TIME_REGEX = Regex("\\b(?:[01]?\\d|2[0-3])[:.]\\d{2}\\b")
    private val EPISODE_REGEX = Regex("(\\d+)")
}
