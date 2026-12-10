package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.UrlUtils
import java.net.URI
import java.util.Base64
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

        // The `.li` theme injects the player with JavaScript: every server is kept
        // as a base64 `<option>` value that holds the iframe markup, so the page
        // itself has no player element. Reading those options keeps the site player
        // available for episodes that list no download host at all.
        for (option in document.select("option[value], option[data-src], option[data-url]")) {
            val raw = sequenceOf(option.attr("value"), option.attr("data-src"), option.attr("data-url"))
                .firstOrNull { it.isNotBlank() }
                ?: continue
            embeddedPlayer(decode(raw), base)?.let { return it }
        }

        for (script in document.select("script")) {
            val match = M3U8.find(script.data()) ?: continue
            val src = absolute(match.value, base) ?: continue
            if (isPlayer(src)) return src
        }
        return null
    }

    /** Player URL inside decoded embed markup (iframe, video source or m3u8). */
    private fun embeddedPlayer(markup: String, base: String): String? {
        if (markup.isBlank()) return null
        if (UrlUtils.isHttpUrl(markup) && isPlayer(markup)) return markup
        val document = Jsoup.parse(markup, base)
        document.select("iframe[src], video[src], video source[src], source[src]").forEach { media ->
            val src = absolute(media.attr("src"), base) ?: return@forEach
            if (isPlayer(src)) return src
        }
        val match = M3U8.find(markup) ?: return null
        val src = absolute(match.value, base) ?: return null
        return src.takeIf { isPlayer(it) }
    }

    /**
     * The option value is either a `data:` URI (`data:text/html;base64,...`) or the
     * bare base64 payload, which is what Samehadaku writes today. A plain URL or
     * empty label is returned unchanged so non-embed options are simply ignored.
     */
    private fun decode(raw: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        val payload = if (value.startsWith("data:", ignoreCase = true)) {
            value.substringAfter(',', "")
        } else {
            value
        }
        if (payload.length < MIN_BASE64_LENGTH || !BASE64_CHARS.matches(payload)) return value
        return runCatching {
            String(Base64.getMimeDecoder().decode(payload), Charsets.UTF_8)
        }.getOrNull()
            ?.takeIf { decoded -> "<" in decoded || "http" in decoded.lowercase() }
            ?: value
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

    private const val MIN_BASE64_LENGTH = 32
    private val BASE64_CHARS = Regex("^[A-Za-z0-9+/=\\s]+$")
}
