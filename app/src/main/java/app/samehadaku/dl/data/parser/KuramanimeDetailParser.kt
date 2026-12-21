package app.samehadaku.dl.data.parser

import app.samehadaku.dl.domain.model.AnimeDetail
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Reads the summary block of a Kuramanime anime page (`/anime/<id>/<slug>`).
 *
 * The page keeps the synopsis in `#synopsisField`, the score in the poster badge
 * (`.ep`) and every other fact as a label/value row inside
 * `.anime__details__widget` ("Tipe: TV", "Status: Sedang Tayang", ...). Genre links
 * live in the "Genre:" row, so they are read from there instead of from every
 * `/properties/genre/` link on the page (recommendations would leak in).
 */
object KuramanimeDetailParser {

    fun parse(html: String, pageUrl: String): AnimeDetail? {
        val document = Jsoup.parse(html, pageUrl)

        val description = listOfNotNull(
            document.selectFirst("#synopsisField")?.text(),
            document.selectFirst(".anime__details__text p")?.text(),
            document.selectFirst("meta[property=og:description]")?.attr("content"),
        ).map { it.clean() }
            .firstOrNull { it.length >= MIN_DESCRIPTION_LENGTH }

        val title = sequenceOf(
            document.selectFirst(".anime__details__title h3, .anime__details__title h2")?.text(),
            document.selectFirst("h1, .entry-title")?.text(),
        ).mapNotNull { it?.clean() }.firstOrNull { it.isNotBlank() }

        val rating = listOfNotNull(
            document.selectFirst(".anime__details__pic .ep")?.text(),
            document.selectFirst(".anime__details__pic__mobile .ep")?.text(),
            document.selectFirst(".anime__details__widget a[href*='/properties/score/']")?.text(),
        ).firstNotNullOfOrNull { scoreValue(it) }

        val rows = widgetRows(document)
        val genres = genreRow(document).ifEmpty {
            rows.valueFor("genre").orEmpty()
                .split(',')
                .map { it.clean() }
                .filter { it.isNotBlank() }
        }

        if (title == null && description == null && rating == null && rows.isEmpty() && genres.isEmpty()) {
            return null
        }
        return AnimeDetail(
            title = title,
            description = description,
            rating = rating,
            genres = genres.distinct().take(MAX_GENRES),
            status = rows.valueFor("status"),
            type = rows.valueFor("tipe", "type"),
            source = rows.valueFor("adaptasi", "source"),
            duration = rows.valueFor("durasi", "duration"),
            totalEpisodes = rows.valueFor("episode", "total episode"),
            season = rows.valueFor("musim", "season"),
            studio = rows.valueFor("studio"),
            producers = rows.valueFor("produser", "producer"),
            released = rows.valueFor("tayang", "rilis", "released"),
        )
    }

    /** Label/value pairs of the info table, keeping the site's own wording. */
    private fun widgetRows(document: Document): Map<String, String> {
        val rows = linkedMapOf<String, String>()
        for (row in document.select(".anime__details__widget li")) {
            val label = row.selectFirst("span")?.text()?.clean()?.trimEnd(':') ?: continue
            if (label.isBlank()) continue
            val value = (row.selectFirst(".col-9") ?: row).text().clean().trimEnd(',').trim()
            if (value.isBlank() || value == "?") continue
            rows.putIfAbsent(label.lowercase(), value)
        }
        return rows
    }

    private fun genreRow(document: Document): List<String> {
        for (row in document.select(".anime__details__widget li")) {
            val label = row.selectFirst("span")?.text()?.clean()?.trimEnd(':') ?: continue
            if (!label.equals("genre", ignoreCase = true)) continue
            return row.select("a[href*='/properties/genre/']")
                .map { it.text().clean().trimEnd(',') }
                .filter { it.isNotBlank() }
        }
        return emptyList()
    }

    private fun Map<String, String>.valueFor(vararg labels: String): String? =
        labels.asSequence().mapNotNull { this[it] }.firstOrNull()

    /** `8.67`, `8.67 / 10.00` and `8,67` all become `8.67`. */
    private fun scoreValue(raw: String): String? {
        val match = SCORE_REGEX.find(raw) ?: return null
        val text = match.groupValues[1].replace(',', '.')
        return text.takeIf { it.toDoubleOrNull() != null }
    }

    private fun String.clean(): String = replace(Regex("\\s+"), " ").trim()

    private const val MIN_DESCRIPTION_LENGTH = 18
    private const val MAX_GENRES = 8

    private val SCORE_REGEX = Regex("""\b(\d{1,2}(?:[.,]\d{1,2})?)\b""")
}
