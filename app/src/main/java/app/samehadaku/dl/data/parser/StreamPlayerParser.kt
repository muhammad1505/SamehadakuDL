package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.UrlUtils
import java.net.URI
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Finds the player URL of an episode page without downloading anything.
 *
 * Samehadaku keeps its stream inside a single [iframe] (`upbolt.to`, `desustream`,
 * `blogspot`, ...). Kuramanime builds the player in JavaScript with hls.js, so the
 * page usually exposes no player element at all — callers then fall back to opening
 * the page itself. A `<video>`/`<source>` source and a literal `.m3u8` inside a
 * script are covered as well, because some mirrors switch between those shapes.
 *
 * Pure Kotlin + Jsoup, no network: the repository fetches the HTML.
 */
object StreamPlayerParser {

    /** Ad and social widgets that also live in an <iframe>. */
    private val NOT_A_PLAYER = listOf(
        "googlesyndication",
        "doubleclick",
        "googleadservices",
        "googletagmanager",
        "disqus",
        "facebook.com/plugins",
        "twitter.com",
    )

    private val M3U8 = Regex("""https?://[^\s"'<>\\]+\.m3u8[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)

    fun parse(html: String, pageUrl: String): String? = parse(Jsoup.parse(html, pageUrl))

    fun parse(document: Document): String? {
        val base = document.location().ifBlank { document.baseUri() }

        document.select("iframe[src]").forEach { iframe ->
            val src = absolute(iframe.attr("src"), base) ?: return@forEach
            if (isPlayer(src)) return src
        }

        document.select("video[src], video source[src], source[src]").forEach { media ->
            val src = absolute(media.attr("src"), base) ?: return@forEach
            if (isPlayer(src)) return src
        }

        for (script in document.select("script")) {
            val match = M3U8.find(script.data()) ?: continue
            val src = absolute(match.value, base) ?: continue
            if (isPlayer(src)) return src
        }
        return null
    }

    private fun absolute(value: String, base: String): String? {
        val raw = value.trim()
        if (raw.isEmpty()) return null
        if (raw.startsWith("about:", ignoreCase = true)) return null
        if (raw.startsWith("data:", ignoreCase = true)) return null
        val resolved = runCatching { URI(base).resolve(raw).toString() }.getOrNull() ?: raw
        return resolved.takeIf { UrlUtils.isHttpUrl(it) }
    }

    private fun isPlayer(url: String): Boolean {
        val lower = url.lowercase()
        return NOT_A_PLAYER.none { it in lower }
    }
}
