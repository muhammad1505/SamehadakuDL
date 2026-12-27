package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.Episode
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Reads the episode list of a Kuramanime anime page.
 *
 * The list is not plain markup: each episode entry lives inside a `data-content`
 * attribute (the popover body), so anchors there are not part of the DOM. The same
 * entries are also collected from ordinary anchors and from absolute URLs in the raw
 * HTML as a fallback. Pagination links sit inside `#episodeLists` with the same trick.
 */
object KuramanimeEpisodeParser {

    private val HREF_WITH_EPISODE = Regex(
        """href=['"]([^'"]*?/episode/\d+[^'"]*)['"]""",
        RegexOption.IGNORE_CASE,
    )
    private val ABSOLUTE_EPISODE_URL = Regex(
        """https?://[^"'\s<>]+/episode/\d+[^"'\s<>]*""",
        RegexOption.IGNORE_CASE,
    )
    private val EPISODE_NUMBER = Regex(
        """(?:episode|ep)\s*[-_]?\s*(\d+(?:[.,]\d+)?)""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Episode pages also carry `/episode/<id>/check-episode` (the endpoint the site
     * calls to load the download buttons). It is not an episode, and adding it listed
     * the same episode twice with a `check-episode` slug.
     */
    private val CHECK_URL = Regex("/check-(?:episode|batch)", RegexOption.IGNORE_CASE)

    fun parse(html: String, pageUrl: String): List<Episode> {
        val document = Jsoup.parse(html, pageUrl)
        val collected = linkedMapOf<String, Double?>()

        fun add(rawUrl: String?, text: String = "") {
            val trimmed = rawUrl?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return
            if (CHECK_URL.containsMatchIn(trimmed)) return
            if (!KuramanimeUrls.isEpisodePage(trimmed)) return
            val url = UrlUtils.resolve(pageUrl, trimmed) ?: return
            if (!KuramanimeUrls.isEpisodePage(url)) return
            if (collected.containsKey(url)) return
            collected[url] = KuramanimeUrls.episodeNumber(url) ?: numberFromText(text)
        }

        // 1. Episode entries inside data-content popovers.
        for (element in document.select("[data-content]")) {
            val content = element.attr("data-content")
            for (match in HREF_WITH_EPISODE.findAll(content)) {
                val href = match.groupValues[1]
                val text = Jsoup.parseBodyFragment(content)
                    .select("a[href]")
                    .firstOrNull { it.attr("href").contains(href) }
                    ?.text()
                    .orEmpty()
                add(href, text)
            }
            for (match in ABSOLUTE_EPISODE_URL.findAll(content)) add(match.value)
        }

        // 2. Ordinary anchors, in case the list is rendered without popovers.
        for (anchor in document.select("a[href]")) {
            val href = anchor.attr("href")
            if (href.contains("/episode/", ignoreCase = true)) {
                add(href, anchor.text())
            }
        }

        // 3. Absolute URLs anywhere in the document.
        for (match in ABSOLUTE_EPISODE_URL.findAll(html)) add(match.value)

        if (collected.isEmpty()) return emptyList()

        // Entries without a number in their text get the next free number, never one
        // that is already used, and one episode number is kept once even when the page
        // links it through two different URLs.
        val used = collected.values.filterNotNull().toMutableSet()
        var next = 1.0
        val withNumbers = collected.map { (url, number) ->
            val resolved = number ?: run {
                while (next in used) next += 1.0
                used += next
                next
            }
            Episode(
                number = resolved,
                url = url,
                slug = UrlUtils.lastPathSegment(url),
            )
        }
        return withNumbers.distinctBy { it.number }.sortedBy { it.number }
    }

    /** Pagination links of the episode list (`n/halaman berikutnya`). */
    fun pageLinks(html: String, pageUrl: String): List<String> {
        val document = Jsoup.parse(html, pageUrl)
        val links = linkedSetOf<String>()

        fun add(raw: String?) {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return
            val url = UrlUtils.resolve(pageUrl, trimmed) ?: return
            if (url == pageUrl) return
            if (!KuramanimeUrls.isKuramanimeUrl(url)) return
            links += url
        }

        document.selectFirst("#episodeLists")?.let { list ->
            val content = list.attr("data-content")
            if (content.isNotBlank()) {
                val fragment = Jsoup.parseBodyFragment(content)
                // The popover holds every episode anchor too; only the page link
                // (`a.page__link__episode` / `?page=n`) leads to another list page.
                for (anchor in fragment.select("a[href]")) {
                    val href = anchor.attr("href")
                    if (anchor.hasClass("page__link__episode") ||
                        href.contains("page=", ignoreCase = true)
                    ) {
                        add(href)
                    }
                }
            }
        }
        if (links.isEmpty()) {
            for (anchor in document.select("a[href]")) {
                val href = anchor.attr("href")
                if (href.contains("page=", ignoreCase = true)) add(href)
            }
        }
        return links.toList()
    }

    fun animeSlug(html: String, pageUrl: String): String? =
        KuramanimeUrls.animeRef(pageUrl)?.slug
            ?: animeTitle(html)?.let { app.samehadaku.dl.core.Names.toSlug(it) }

    fun animeTitle(html: String): String? {
        val document: Document = Jsoup.parse(html)
        val selectors = listOf(
            ".anime__details__title h3",
            ".anime__details__title",
            "h1",
            "meta[property=og:title]",
        )
        for (selector in selectors) {
            val element = document.selectFirst(selector) ?: continue
            val raw = if (element.tagName().equals("meta", ignoreCase = true)) {
                element.attr("content")
            } else {
                element.text()
            }
            val title = cleanTitle(raw)
            if (title.isNotBlank()) return title
        }
        return null
    }

    private fun cleanTitle(raw: String): String = raw
        .replace(Regex("""\s*[-–|]\s*Kuramanime.*$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun numberFromText(text: String): Double? =
        Regex("""\b(?:episode|ep)\s*[-_.]?\s*(\d+(?:[.,]\d+)?)\b""", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.let(EpisodeNumbers::parse)
}
