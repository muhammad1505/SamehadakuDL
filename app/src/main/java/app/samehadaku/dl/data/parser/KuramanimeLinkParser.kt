package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * Reads the download buttons of a Kuramanime episode page.
 *
 * The page groups mirrors per quality (`MKV 720p (Softsub)`, `MP4 480p`, ...) and the
 * buttons themselves only carry a mirror name (`Extra 1`, `kDrive`, `kTurbo`, `MEGA`,
 * ...). Quality is therefore taken from the last quality heading seen before a button,
 * the same way the reference Python script walks previous text nodes. Mirrors without a
 * resolver in this app (Google Drive, Krakenfiles, ...) are skipped instead of being
 * offered and then failing at download time.
 */
object KuramanimeLinkParser {

    private val QUALITY = Regex("""\b(MKV|MP4|WEBM)\s*(\d{3,4})p\b""", RegexOption.IGNORE_CASE)

    /** Button names start with the mirror label; size/count suffixes are allowed. */
    private val LABEL = Regex(
        """^(extra\s*\d*|kdrive|kturbo|mega|mediafire|gofile|acefile|krakenfiles|dropbox|gdrive|google\s*drive|pixeldrain)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val URL_ATTRIBUTES = listOf(
        "href",
        "data-href",
        "data-url",
        "data-link",
        "data-src",
        "data-download",
        "data-file",
        "data-target-url",
        "formaction",
    )

    private val URL_IN_TEXT = Regex("""https?://[^\s'"<>)]+""")

    fun parse(html: String, pageUrl: String): DownloadLinks? =
        parse(Jsoup.parse(html, pageUrl))

    fun parse(document: Document): DownloadLinks? {
        val pageUrl = document.location().ifBlank { document.baseUri() }
        val scope = document.selectFirst("#downloadLinkSection")
            ?: document.selectFirst(".anime_episode_links")
            ?: document

        val data = linkedMapOf<VideoFormat, LinkedHashMap<String, LinkedHashMap<Host, String>>>()
        var format = VideoFormat.MKV
        var resolution = DEFAULT_RESOLUTION

        for (element in scope.select("*")) {
            val heading = qualityOf(element)
            if (heading != null) {
                format = heading.first
                resolution = heading.second
                continue
            }

            val label = labelOf(element) ?: continue
            val url = urlOf(element, pageUrl) ?: continue
            val host = hostFor(label, url) ?: continue

            val hosts = data
                .getOrPut(format) { linkedMapOf() }
                .getOrPut(resolution) { linkedMapOf() }
            if (host !in hosts) hosts[host] = url
        }

        val cleaned = data
            .mapValues { (_, resolutions) -> resolutions.filterValues { it.isNotEmpty() } }
            .filterValues { it.isNotEmpty() }
        return if (cleaned.isEmpty()) null else DownloadLinks(cleaned)
    }

    /** Format + resolution from a quality heading such as `MKV 720p (Softsub)`. */
    private fun qualityOf(element: Element): Pair<VideoFormat, String>? {
        val text = element.ownText().trim()
        if (text.length !in 4..80) return null
        val match = QUALITY.find(text) ?: return null
        val format = when (match.groupValues[1].uppercase()) {
            "MP4", "WEBM" -> VideoFormat.MP4
            else -> VideoFormat.MKV
        }
        return format to "${match.groupValues[2]}p"
    }

    /** Mirror name carried by a button; the quality heading is the only other text we use. */
    private fun labelOf(element: Element): String? {
        val candidates = listOf(element.ownText(), element.attr("aria-label"), element.attr("title"))
        for (candidate in candidates) {
            val text = candidate.trim()
            if (text.isEmpty() || text.length > 30) continue
            val match = LABEL.find(text) ?: continue
            return match.groupValues[1]
        }
        return null
    }

    private fun urlOf(element: Element, pageUrl: String): String? {
        // The label can sit on the <a> itself or on a <span> inside it.
        val holders = buildList {
            add(element)
            element.parents().firstOrNull { parent ->
                parent.tagName().equals("a", ignoreCase = true) ||
                    URL_ATTRIBUTES.any { parent.hasAttr(it) }
            }?.let { add(it) }
            addAll(element.select("a[href], [data-href], [data-url], [data-link]"))
        }

        for (holder in holders) {
            for (attribute in URL_ATTRIBUTES) {
                val raw = holder.attr(attribute).trim()
                if (raw.isEmpty() || raw.startsWith("#") || raw.startsWith("javascript:", true)) continue
                val absolute = UrlUtils.resolve(pageUrl, raw) ?: continue
                if (UrlUtils.isHttpUrl(absolute)) return absolute
            }
            val onclick = holder.attr("onclick")
            if (onclick.isNotEmpty()) {
                URL_IN_TEXT.find(onclick)?.let { match ->
                    return match.groupValues[0].trimEnd(',', ';', ')')
                }
            }
        }
        return null
    }

    private fun hostFor(label: String, url: String): Host? {
        val name = label.lowercase()
        val haystack = url.lowercase()
        return when {
            name.startsWith("extra") ->
                // "Extra 1..3" are the site's own pixeldrain mirrors.
                Host.PIXELDRAIN.takeIf { "pixeldrain" in haystack }
            name.startsWith("kdrive") -> Host.KDRIVE
            name.startsWith("kturbo") -> Host.KTURBO
            name.startsWith("mega") -> Host.MEGA
            name.startsWith("mediafire") -> Host.MEDIAFIRE
            name.startsWith("gofile") -> Host.GOFILE
            name.startsWith("acefile") -> Host.ACEFILE
            "pixeldrain" in haystack -> Host.PIXELDRAIN
            else -> null
        }
    }

    private const val DEFAULT_RESOLUTION = "720p"
}
