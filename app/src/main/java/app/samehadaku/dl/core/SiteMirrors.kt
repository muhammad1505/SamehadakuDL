package app.samehadaku.dl.core

import java.net.URI

/**
 * Known Samehadaku hosts and how a page moves between them.
 *
 * `v2.samehadaku.how` is the domain the site serves today; every other host here is
 * a mirror, so it always comes first and is the default when no host is known.
 *
 * There are two URL families:
 *  - [PRIMARY_HOSTS] use the canonical WordPress episode path (`/slug-episode-5/`)
 *    and usually list more download servers (`.how`).
 *  - [WORDPRESS_HOSTS] use the newer permalink (`/slug-episode-5-subtitle-indonesia/`)
 *    and occasionally a different anime slug (`ao-ashi-season-2` vs `ao-ashi-s2`).
 *
 * Only live hosts are listed. Retired domains such as `samehadaku.care` are still
 * recognised as Samehadaku URLs so old links can be rescued, but they are never
 * offered as a mirror themselves: they either park on a "moved" page or no longer
 * resolve. A slug that differs between families cannot be guessed by swapping the
 * host, so callers should use the search-based fallback in the repository.
 */
object SiteMirrors {

    /** The domain that currently serves the site; everything else is a mirror. */
    const val ACTIVE_HOST = "v2.samehadaku.how"

    /** Canonical-path Samehadaku domains; they carry the fullest server list. */
    private val PRIMARY_HOSTS = listOf(
        ACTIVE_HOST,
        "samehadaku.how",
    )

    /** Old WordPress mirror, still kept for its `-subtitle-indonesia` episode path. */
    private val WORDPRESS_HOSTS = listOf(
        "samehadaku.li",
    )

    /**
     * Host that last served a page in this session. The site moves between domains,
     * so search and detail reads try whichever host worked first; a host that
     * redirects to a new domain is remembered as well, which keeps the site working
     * without a new build.
     */
    @Volatile
    private var servingHost: String? = null

    /** Every live host, the domain in use first; used for site-wide pages such as search. */
    fun knownHosts(): List<String> = PRIMARY_HOSTS + WORDPRESS_HOSTS

    /**
     * Catalog pages keep the active domain first even when another mirror happened to
     * answer search earlier. A discovered host is appended as a last resort instead of
     * permanently replacing the current domain.
     */
    fun catalogHosts(): List<String> = buildList {
        addAll(knownHosts())
        servingHost?.let { add(it) }
    }.distinct()

    /**
     * Hosts in the order worth trying now: the one that last worked, then the known
     * list. A discovered host must still look like a Samehadaku domain.
     */
    fun orderedHosts(): List<String> = buildList {
        servingHost?.let { add(it) }
        addAll(knownHosts())
    }.distinct()

    /** Remembers the host behind a URL that just answered successfully. */
    fun rememberServingHost(url: String?) {
        if (url.isNullOrBlank()) return
        val host = runCatching { URI(url).host }.getOrNull()
        if (!host.isNullOrBlank() && UrlUtils.isSamehadakuHost(host)) servingHost = host
    }

    /** Clears the remembered host, used when tests need a clean slate. */
    fun forgetServingHost() {
        servingHost = null
    }

    /** Hosts that share the canonical episode path. */
    fun primaryHosts(): List<String> = PRIMARY_HOSTS

    /** Hosts that use the `-subtitle-indonesia` episode permalink. */
    fun wordpressHosts(): List<String> = WORDPRESS_HOSTS

    /** True when the host uses the canonical `/slug-episode-N/` path. */
    fun isPrimaryHost(host: String?): Boolean =
        host != null && PRIMARY_HOSTS.any { it.equals(host, ignoreCase = true) }

    /** True when the host uses the `-subtitle-indonesia` episode path. */
    fun isWordpressHost(host: String?): Boolean =
        host != null && WORDPRESS_HOSTS.any { it.equals(host, ignoreCase = true) }

    /**
     * The same page on the other mirrors, in order. Returns an empty list for URLs that
     * are not Samehadaku pages or point at the site root, where swapping the host
     * tells nothing about the episode.
     *
     * Episode URLs are also translated between URL families. For anime pages the
     * slug is left untouched; when the other family uses a different slug the
     * repository searches for the anime there instead.
     */
    fun candidates(url: String): List<String> {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return emptyList()
        }
        val host = uri.host ?: return emptyList()
        if (!UrlUtils.isSamehadakuHost(host)) return emptyList()
        val path = uri.path.orEmpty()
        if (path.isBlank() || path == "/") return emptyList()
        val query = queryOf(uri)
        val result = linkedSetOf<String>()

        if (isWordpressHost(host)) {
            val canonical = canonicalEpisodePath(path)
            for (primary in PRIMARY_HOSTS) {
                val targetPath = canonical ?: path
                result += "https://$primary$targetPath$query"
            }
        } else {
            for (primary in PRIMARY_HOSTS) {
                if (primary.equals(host, ignoreCase = true)) continue
                result += "https://$primary$path$query"
            }
            val episodePath = wordpressEpisodePath(path)
            if (episodePath != null) {
                for (wordpress in WORDPRESS_HOSTS) {
                    result += "https://$wordpress$episodePath$query"
                }
            } else if (isAnimePath(path)) {
                // Anime pages share `/anime/<slug>/` on both families, so the older
                // mirror can still provide episodes the active domain does not list.
                for (wordpress in WORDPRESS_HOSTS) {
                    result += "https://$wordpress$path$query"
                }
            }
        }
        return result.toList()
    }

    /** Anime slug and episode number recovered from a canonical or `.li` episode URL. */
    data class EpisodeRef(val animeSlug: String, val number: Double)

    fun episodeRef(url: String): EpisodeRef? {
        val path = try {
            URI(url).path.orEmpty()
        } catch (_: Exception) {
            return null
        }
        val segment = path.trim('/').substringAfterLast('/')
        if (segment.isBlank()) return null
        val match = EPISODE_SLUG.find(segment) ?: return null
        val slug = match.groupValues[1].trim('-')
        val number = EpisodeNumbers.parse(match.groupValues[2]) ?: return null
        if (slug.isBlank()) return null
        return EpisodeRef(slug, number)
    }

    /** Canonical `/slug-episode-N/` path for a primary host, or null. */
    fun canonicalEpisodePath(slug: String, number: Double): String =
        "/${slug.trim('/')}-episode-${EpisodeNumbers.format(number)}/"

    /** `.li` `/slug-episode-N-subtitle-indonesia/` path, or null when invalid. */
    fun wordpressEpisodePath(slug: String, number: Double): String =
        "/${slug.trim('/')}-episode-${EpisodeNumbers.format(number)}-subtitle-indonesia/"

    private fun canonicalEpisodePath(path: String): String? {
        val withoutSuffix = path.trimEnd('/').removeSuffix("-subtitle-indonesia")
        val segment = withoutSuffix.trimStart('/')
        return if (EPISODE_PATH.matches("$segment/")) "/$segment/" else null
    }

    private fun wordpressEpisodePath(path: String): String? {
        val normalized = path.trimEnd('/')
        val segment = normalized.trimStart('/')
        if (EPISODE_PATH.matches("$segment/")) {
            return "/$segment-subtitle-indonesia/"
        }
        return null
    }

    /** `/anime/<slug>/` has the same shape on the canonical and WordPress mirrors. */
    private fun isAnimePath(path: String): Boolean =
        path.trim('/').split('/').let { parts ->
            parts.size >= 2 && parts[0].equals("anime", ignoreCase = true) &&
                parts[1].isNotBlank()
        }

    private fun queryOf(uri: URI): String = uri.rawQuery?.let { "?$it" }.orEmpty()

    private val EPISODE_SLUG = Regex(
        "^(.+?)-(?:episode|ep)-(\\d+(?:[.,]\\d+)?)(?:-.*)?$",
        RegexOption.IGNORE_CASE,
    )

    private val EPISODE_PATH = Regex(
        "^[^/]+-(?:episode|ep)-\\d+(?:[.,]\\d+)?(?:-[^/]+)*/$",
        RegexOption.IGNORE_CASE,
    )
}
