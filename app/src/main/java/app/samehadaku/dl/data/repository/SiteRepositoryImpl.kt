package app.samehadaku.dl.data.repository

import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.FetchFailureException
import app.samehadaku.dl.data.network.FetchedPage
import app.samehadaku.dl.data.network.HtmlFetcher
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.network.NetworkUnavailableException
import app.samehadaku.dl.data.parser.DownloadLinkParser
import app.samehadaku.dl.data.parser.AnimeDetailParser
import app.samehadaku.dl.data.parser.EpisodeListParser
import app.samehadaku.dl.data.parser.EpisodeSitemapParser
import app.samehadaku.dl.data.parser.ReleaseScheduleParser
import app.samehadaku.dl.data.parser.SamehadakuCatalogParser
import app.samehadaku.dl.data.parser.SearchResultParser
import app.samehadaku.dl.data.parser.StreamPlayerParser
import app.samehadaku.dl.data.stream.StreamLinkPicker
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.EpisodePreview
import app.samehadaku.dl.domain.model.AnimeDetail
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.StreamSource
import app.samehadaku.dl.domain.repository.SiteRepository
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

@Singleton
class SiteRepositoryImpl @Inject constructor(
    private val fetcher: HtmlFetcher,
    private val streamPicker: StreamLinkPicker,
) : SiteRepository {

    private data class CachedLinks(val links: DownloadLinks, val savedAt: Long)

    private data class WorkingMirror(val url: String, val savedAt: Long)

    private data class CachedSitemap(
        val episodes: List<Episode>,
        val savedAt: Long,
    )

    private val linkCache = ConcurrentHashMap<String, CachedLinks>()

    /** Episode page that last produced usable links when it was not the URL's own host. */
    private val mirrorCache = ConcurrentHashMap<String, WorkingMirror>()

    /** Sitemap episode history, so reopening a detail page does not re-read the XML. */
    private val sitemapCache = ConcurrentHashMap<String, CachedSitemap>()

    override suspend fun detectEpisodes(url: String): DetectionResult {
        val input = UrlUtils.normalizeInput(url)
        Timber.i("Detect episodes from %s", input)
        if (!UrlUtils.isHttpUrl(input)) {
            throw FetchFailureException("URL tidak valid. Tempel tautan http(s) dari Samehadaku.")
        }

        if (!UrlUtils.isListUrl(input)) {
            val slug = UrlUtils.lastPathSegment(input)
            if (slug.isBlank()) throw FetchFailureException("URL episode tidak valid")
            return DetectionResult(
                sourceUrl = input,
                finalUrl = input,
                animeSlug = slug,
                episodes = listOf(Episode(number = 1.0, url = input, slug = slug)),
                isListPage = false,
            )
        }

        var page: FetchedPage? = null
        var episodes: List<Episode> = emptyList()
        var lastError: Exception? = null
        var anyPageLoaded = false
        var directAttempts = 0
        var networkFailures = 0
        val mirrorCandidates = SiteMirrors.candidates(input)

        // Read the selected page, then the known mirrors. A mirror is useful not only
        // when the selected page parses to nothing, but also when that host itself is
        // unreachable (DNS failure, HTTP 5xx, ...).
        for (source in listOf(input) + mirrorCandidates) {
            directAttempts++
            val fetched = try {
                fetcher.fetch(source, referer = UrlUtils.siteRoot(source))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                // Only the URL the user gave us should send them to the verify screen.
                if (source == input) throw verification
                continue
            } catch (error: Exception) {
                if (error is NetworkUnavailableException) networkFailures++
                if (lastError == null) lastError = error
                continue
            }
            anyPageLoaded = true

            var parsed = EpisodeListParser.parse(fetched.html, fetched.finalUrl)
            if (parsed.isEmpty() && fetched.finalUrl != source) {
                // A WebView/redirect can return HTML whose final URL is a challenge or
                // tracking URL. Parse once against the URL the user actually selected so
                // relative episode links still resolve against the anime page.
                parsed = EpisodeListParser.parse(fetched.html, source)
            }
            if (parsed.isNotEmpty()) {
                page = fetched
                episodes = parsed
                break
            }
        }

        if (episodes.isEmpty() && !anyPageLoaded && mirrorCandidates.isNotEmpty() &&
            directAttempts > 0 && networkFailures == directAttempts
        ) {
            // Every direct mirror failed at DNS/connection level. Searching those
            // same hosts would only repeat the full DNS timeout several more times.
            val networkError = lastError as? NetworkUnavailableException
                ?: NetworkUnavailableException(
                    "Tidak dapat terhubung ke Samehadaku. Periksa koneksi internet.",
                )
            throw networkError
        }

        if (episodes.isEmpty()) {
            // Mirrors often use a different anime slug, which host swapping cannot
            // guess. Search each mirror by the humanized slug so a moved series is
            // still detectable from an old `.care`/`.how` link.
            val slugGuess = UrlUtils.lastPathSegment(input)
            if (slugGuess.isNotBlank()) {
                for (host in SiteMirrors.orderedHosts()) {
                    val mirrorPage = animePageBySearch(host, slugGuess) ?: continue
                    val mirrorEpisodes = EpisodeListParser.parse(
                        mirrorPage.html,
                        mirrorPage.finalUrl,
                    )
                    if (mirrorEpisodes.isNotEmpty()) {
                        page = mirrorPage
                        episodes = mirrorEpisodes
                        break
                    }
                }
            }
        }
        if (episodes.isEmpty()) {
            val networkError = lastError as? NetworkUnavailableException
            if (!anyPageLoaded && networkError != null) throw networkError
            throw FetchFailureException(
                "Tidak ada episode yang terdeteksi di halaman ini. " +
                    "Pastikan URL halaman anime benar.",
            )
        }

        val resolvedPage = page ?: throw FetchFailureException(
            "Tidak ada episode yang terdeteksi di halaman ini. " +
                "Pastikan URL halaman anime benar.",
        )
        val animeSlug = try {
            UrlUtils.lastPathSegment(URI(resolvedPage.finalUrl).path.orEmpty())
        } catch (_: Exception) {
            UrlUtils.lastPathSegment(input)
        }

        val complete = completeEpisodeList(episodes, resolvedPage.finalUrl, animeSlug)
        Timber.i(
            "Detected %d episode(s) for %s via %s",
            complete.size,
            animeSlug,
            resolvedPage.finalUrl,
        )
        return DetectionResult(
            sourceUrl = input,
            finalUrl = resolvedPage.finalUrl,
            animeSlug = animeSlug,
            episodes = complete,
            isListPage = true,
            animeDetail = AnimeDetailParser.parse(
                org.jsoup.Jsoup.parse(resolvedPage.html, resolvedPage.finalUrl),
            ),
        )
    }

    /**
     * Newest episodes straight from the anime page, without the sitemap walk or the
     * mirror merge that [detectEpisodes] needs for a complete history. A short anime
     * page already lists everything, so nothing extra is read.
     */
    override suspend fun loadEpisodePreview(url: String, limit: Int): EpisodePreview {
        val input = UrlUtils.normalizeInput(url)
        if (!UrlUtils.isHttpUrl(input)) {
            throw FetchFailureException("URL tidak valid. Tempel tautan http(s) dari Samehadaku.")
        }
        if (!UrlUtils.isListUrl(input)) {
            val slug = UrlUtils.lastPathSegment(input)
            return EpisodePreview(
                listOf(Episode(number = 1.0, url = input, slug = slug)),
                hasMore = false,
            )
        }

        var lastError: Exception? = null
        for (source in listOf(input) + SiteMirrors.candidates(input)) {
            val fetched = try {
                fetcher.fetch(source, referer = UrlUtils.siteRoot(source))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                // Only the URL the user gave us should send them to the verify screen.
                if (source == input) throw verification
                continue
            } catch (error: Exception) {
                lastError = lastError ?: error
                continue
            }
            var parsed = EpisodeListParser.parse(fetched.html, fetched.finalUrl)
            if (parsed.isEmpty() && fetched.finalUrl != source) {
                parsed = EpisodeListParser.parse(fetched.html, source)
            }
            if (parsed.isEmpty()) continue
            val ordered = parsed.sortedBy { it.number }
            val newest = ordered.takeLast(limit)
            return EpisodePreview(newest, hasMore = ordered.size > newest.size)
        }

        val networkError = lastError as? NetworkUnavailableException
        if (networkError != null) throw networkError
        throw FetchFailureException(
            "Tidak ada episode yang terdeteksi di halaman ini. " +
                "Pastikan URL halaman anime benar.",
        )
    }

    /**
     * Anime pages only render their newest episodes (the active domain caps the list
     * at 100). When the page came from an older mirror its list can also be stale, so
     * the active domain is merged first, then the WordPress sitemap supplies older
     * posts and any hole the visible list dropped.
     */
    private suspend fun completeEpisodeList(
        episodes: List<Episode>,
        pageUrl: String,
        animeSlug: String,
    ): List<Episode> {
        var merged = episodes.distinctBy { it.number }.sortedBy { it.number }
        val pageHost = UrlUtils.hostOf(pageUrl)
        if (!SiteMirrors.ACTIVE_HOST.equals(pageHost, ignoreCase = true)) {
            val current = activeAnimeEpisodes(pageUrl, animeSlug)
            if (current.isNotEmpty()) {
                val before = merged.size
                merged = mergeEpisodes(merged, current)
                if (merged.size > before) {
                    Timber.i(
                        "Active domain added %d episode(s) for %s",
                        merged.size - before,
                        animeSlug,
                    )
                }
            }
        }

        if (needsEpisodeHistory(merged) || merged.size == EPISODE_PAGE_CAP) {
            // The sitemap can contain typo slugs such as `one-piece-episode-2800`
            // for episode 280, so only numbers up to the page's own newest episode
            // are used; older posts are the reason this fallback runs.
            val newest = merged.maxOf { it.number }
            val sitemap = sitemapEpisodes(pageUrl, animeSlug)
                .filter { it.number >= 1.0 && it.number <= newest }
            if (sitemap.isNotEmpty()) {
                val before = merged.size
                merged = mergeEpisodes(merged, sitemap)
                Timber.i(
                    "Sitemap for %s added %d episode(s), total %d",
                    animeSlug,
                    merged.size - before,
                    merged.size,
                )
            }
        }

        if (!needsEpisodeHistory(merged)) return merged
        for (source in SiteMirrors.candidates(pageUrl)) {
            if (UrlUtils.hostOf(source)?.equals(SiteMirrors.ACTIVE_HOST, true) == true) {
                continue
            }
            val parsed = episodesFrom(source, animeSlug) ?: continue
            val known = merged.map { it.number }.toSet()
            val missing = parsed.filter { it.number !in known }
            if (missing.isEmpty()) continue
            Timber.i(
                "Episode list for %s misses %s; filled from %s",
                animeSlug,
                missing.map { it.number },
                source,
            )
            merged = mergeEpisodes(merged, missing)
            if (!needsEpisodeHistory(merged)) return merged
        }
        return merged
    }

    /** Merge the active domain's anime page even when the input mirror looks complete. */
    private suspend fun activeAnimeEpisodes(pageUrl: String, animeSlug: String): List<Episode> {
        val path = try {
            URI(pageUrl).path.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (path.trim('/').startsWith("anime/")) {
            val direct = "https://${SiteMirrors.ACTIVE_HOST}${path.removeSuffix("/")}/"
            episodesFrom(direct, animeSlug)?.let { return it }
        }
        // A different slug family (`ao-ashi-season-2` vs `ao-ashi-s2`) cannot be
        // reached by swapping the host; search the active domain instead.
        val page = animePageBySearch(SiteMirrors.ACTIVE_HOST, animeSlug) ?: return emptyList()
        return EpisodeListParser.parse(page.html, page.finalUrl)
            .filter { episodeBelongsToAnime(it, animeSlug) }
    }

    /** Episode list of [source], or null when the page belongs to another anime. */
    private suspend fun episodesFrom(source: String, animeSlug: String): List<Episode>? {
        val page = try {
            fetcher.fetch(source, referer = UrlUtils.siteRoot(source))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return null
        }
        val pageSlug = UrlUtils.lastPathSegment(page.finalUrl)
        if (!Names.sameAnime(pageSlug, animeSlug)) {
            Timber.i("Skip episode mirror %s: different anime", page.finalUrl)
            return null
        }
        return EpisodeListParser.parse(page.html, page.finalUrl)
            .takeIf { it.isNotEmpty() }
            ?.filter { episodeBelongsToAnime(it, animeSlug) }
    }

    /** Missing leading episodes or an internal hole both mean the page is partial. */
    private fun needsEpisodeHistory(episodes: List<Episode>): Boolean {
        if (episodes.size < 2) return false
        val known = episodes.map { it.number }.toSet()
        val first = episodes.minOf { it.number }
        val last = episodes.maxOf { it.number }
        return first > 1.0 || known.size.toDouble() < last - first + 1.0
    }

    private fun mergeEpisodes(
        current: List<Episode>,
        extra: List<Episode>,
    ): List<Episode> = (current + extra)
        .distinctBy { it.number }
        .sortedBy { it.number }

    /**
     * Reads the WordPress post sitemap, preferring the active domain because its
     * index still contains older posts. Sitemap files are not strictly ordered, so
     * every file is read; stopping at the first match would miss the rest.
     */
    private suspend fun sitemapEpisodes(pageUrl: String, animeSlug: String): List<Episode> {
        val host = UrlUtils.hostOf(pageUrl) ?: return emptyList()
        val key = "$host/$animeSlug"
        sitemapCache[key]?.let { cached ->
            if (System.currentTimeMillis() - cached.savedAt < CACHE_TTL_MS) {
                return cached.episodes
            }
            sitemapCache.remove(key)
        }

        val hosts = buildList {
            add(SiteMirrors.ACTIVE_HOST)
            add(host)
            addAll(SiteMirrors.knownHosts())
        }.distinct()
        for (sitemapHost in hosts) {
            val postSitemaps = postSitemaps(sitemapHost)
            if (postSitemaps.isEmpty()) continue

            val found = linkedMapOf<Double, Episode>()
            var readablePages = 0
            for (sitemapUrl in postSitemaps) {
                val page = try {
                    fetcher.fetch(sitemapUrl, referer = "https://$sitemapHost/")
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    continue
                }
                readablePages++
                for (episode in EpisodeSitemapParser.episodes(page.html, animeSlug)) {
                    found.putIfAbsent(episode.number, episode)
                }
            }
            if (readablePages == 0) continue
            val episodes = found.values.sortedBy { it.number }
            if (episodes.isNotEmpty()) {
                sitemapCache[key] = CachedSitemap(episodes, System.currentTimeMillis())
                return episodes
            }
        }
        return emptyList()
    }

    private suspend fun postSitemaps(host: String): List<String> {
        val index = try {
            fetcher.fetch(
                "https://$host/wp-sitemap.xml",
                referer = "https://$host/",
            ).html
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Sitemap index unavailable at %s", host)
            return emptyList()
        }
        return EpisodeSitemapParser.urls(index)
            .filter(::isPostSitemap)
            .distinct()
            .take(MAX_SITEMAP_FILES)
    }

    /** WordPress post sitemaps are named `post-sitemap*.xml` or `wp-sitemap-posts-post-*.xml`. */
    private fun isPostSitemap(url: String): Boolean {
        val name = UrlUtils.lastPathSegment(url).lowercase()
        return name.startsWith("post-sitemap") ||
            name.startsWith("wp-sitemap-posts-post-")
    }

    override suspend fun searchAnime(query: String): List<AnimeSearchResult> {
        val term = query.trim()
        if (term.length < MIN_SEARCH_LENGTH) return emptyList()

        var lastError: Exception? = null
        var verification: NeedsVerificationException? = null

        for (host in SiteMirrors.orderedHosts().take(MAX_SEARCH_MIRRORS)) {
            val root = "https://$host/"
            val url = "$root?s=" + URLEncoder.encode(term, "UTF-8")
            try {
                val page = fetcher.fetch(url, referer = root)
                val results = SearchResultParser.parse(page.html, page.finalUrl, term)
                Timber.i("Search '%s' on %s: %d result(s)", term, host, results.size)
                // A readable page with zero cards is often a parked/placeholder
                // mirror or a temporary empty search response. Keep trying the
                // remaining hosts instead of letting one bad mirror hide the site.
                if (results.isNotEmpty()) {
                    SiteMirrors.rememberServingHost(page.finalUrl)
                    return results
                }
            } catch (challenge: NeedsVerificationException) {
                verification = verification ?: challenge
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Search failed on %s", host)
                lastError = error
            }
        }

        verification?.let { throw it }
        lastError?.let { throw it }
        return emptyList()
    }

    override suspend fun loadAnimeDetail(url: String): AnimeDetail? {
        var lastError: Exception? = null
        for (source in listOf(url) + SiteMirrors.candidates(url)) {
            try {
                val page = fetcher.fetch(source, referer = UrlUtils.siteRoot(source))
                AnimeDetailParser.parse(org.jsoup.Jsoup.parse(page.html, page.finalUrl))?.let { return it }
            } catch (verification: NeedsVerificationException) {
                throw verification
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                lastError = lastError ?: error
                Timber.d(error, "Anime detail unavailable at %s", source)
            }
        }

        // Slug differences (`ao-ashi-s2` vs `ao-ashi-season-2`) make host swapping
        // fail even though the anime exists on the mirror. Search for it there.
        val slug = UrlUtils.lastPathSegment(url)
        if (slug.isNotBlank()) {
            for (host in SiteMirrors.orderedHosts()) {
                val page = animePageBySearch(host, slug) ?: continue
                try {
                    val detail = AnimeDetailParser.parse(
                        org.jsoup.Jsoup.parse(page.html, page.finalUrl),
                    )
                    if (detail != null) return detail
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    lastError = lastError ?: error
                    Timber.d(error, "Anime detail unavailable at %s", page.finalUrl)
                }
            }
        }
        if (lastError != null) Timber.d(lastError, "Anime detail could not be parsed")
        return null
    }

    override suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem> {
        var verification: NeedsVerificationException? = null
        val paths = listOf("/jadwal-rilis/", "/jadwal/")
        for (host in SiteMirrors.orderedHosts().take(MAX_SCHEDULE_MIRRORS)) {
            for (path in paths) {
                val url = "https://$host$path"
                try {
                    val page = fetcher.fetch(url, referer = "https://$host/")
                    val parsed = ReleaseScheduleParser.parseSchedule(
                        org.jsoup.Jsoup.parse(page.html, page.finalUrl),
                        page.finalUrl,
                    )
                    if (parsed.isNotEmpty()) {
                        SiteMirrors.rememberServingHost(page.finalUrl)
                        return parsed
                    }
                } catch (challenge: NeedsVerificationException) {
                    verification = verification ?: challenge
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Timber.d(error, "Schedule unavailable at %s", url)
                }
            }
        }
        verification?.let { throw it }
        return emptyList()
    }

    /**
     * One page of Samehadaku's anime list. Every known host is tried, starting with the
     * one that last answered, so the list keeps working when the site moves to another
     * domain instead of being pinned to a single mirror.
     */
    suspend fun loadCatalog(mode: CatalogMode, page: Int = 1): List<AnimeSearchResult> {
        val path = if (page > 1) "/anime/page/$page/" else "/anime/"
        for (host in SiteMirrors.catalogHosts()) {
            val url = "https://$host$path?status=&type=&order=${mode.samehadakuOrder}"
            try {
                val fetched = fetcher.fetch(url, referer = "https://$host/")
                val parsed = SamehadakuCatalogParser.parse(fetched.html, fetched.finalUrl)
                if (parsed.isNotEmpty()) {
                    SiteMirrors.rememberServingHost(fetched.finalUrl)
                    Timber.i("Samehadaku catalog %s page %d: %d item", mode.name, page, parsed.size)
                    return parsed
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Catalog unavailable at %s", url)
            }
        }
        return emptyList()
    }

    override suspend fun loadSiteAnnouncements(): List<String> {
        var verification: NeedsVerificationException? = null
        for (host in SiteMirrors.orderedHosts().take(MAX_SCHEDULE_MIRRORS)) {
            val url = "https://$host/"
            try {
                val page = fetcher.fetch(url, referer = url)
                val parsed = ReleaseScheduleParser.parseAnnouncements(
                    org.jsoup.Jsoup.parse(page.html, page.finalUrl),
                )
                if (parsed.isNotEmpty()) return parsed
            } catch (challenge: NeedsVerificationException) {
                verification = verification ?: challenge
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Site announcement unavailable at %s", url)
            }
        }
        verification?.let { throw it }
        return emptyList()
    }

    /**
     * Reads the episode page and hands back its embed player. The selected host is
     * tried first; when it is unreachable the same episode is read from the known
     * mirrors, so a moved or temporarily dead domain does not disable streaming.
     */
    /**
     * Finds the anime page of an episode and returns its full episode list. Used
     * by the streaming player to offer next/previous without leaving playback.
     */
    override suspend fun loadStreamPlaylist(episodeUrl: String): List<Episode> {
        val candidates = linkedSetOf<String>()
        SiteMirrors.episodeRef(episodeUrl)?.let { ref ->
            candidates += "${UrlUtils.siteRoot(episodeUrl)}anime/${ref.animeSlug}/"
        }
        try {
            val page = fetcher.fetch(episodeUrl, referer = UrlUtils.siteRoot(episodeUrl))
            val document = org.jsoup.Jsoup.parse(page.html, page.finalUrl)
            document.select("a[href]")
                .asSequence()
                .mapNotNull { anchor -> UrlUtils.resolve(page.finalUrl, anchor.attr("href")) }
                .firstOrNull { url ->
                    UrlUtils.isListUrl(url) && !url.contains("/episode/", ignoreCase = true)
                }
                ?.let { candidates += it }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Player playlist: halaman episode tidak terbaca: %s", episodeUrl)
        }
        for (animeUrl in candidates) {
            try {
                val episodes = detectEpisodes(animeUrl).episodes
                if (episodes.isNotEmpty()) return episodes
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Player playlist: daftar episode gagal dibaca: %s", animeUrl)
            }
        }
        return emptyList()
    }

    override suspend fun loadStreamSource(episodeUrl: String): StreamSource? {
        var page: FetchedPage? = null
        var lastError: Exception? = null
        val sources = (listOf(episodeUrl) + SiteMirrors.candidates(episodeUrl))
            .distinctBy { UrlUtils.normalizeUrl(it) }
        for (source in sources) {
            try {
                page = fetcher.fetch(source, referer = UrlUtils.siteRoot(source))
                break
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                lastError = lastError ?: error
                Timber.d(error, "Player tidak terbaca untuk %s", source)
            }
        }
        val fetched = page ?: run {
            Timber.d(lastError, "Player tidak tersedia untuk %s", episodeUrl)
            return null
        }
        val servedUrl = fetched.finalUrl.ifBlank { episodeUrl }
        val player = StreamPlayerParser.parse(fetched.html, servedUrl)
        // The download hosts carry the actual video file, so the player screen can
        // open the same servers the downloader uses instead of the episode page.
        val hostLinks = withTimeoutOrNull(STREAM_LOOKUP_TIMEOUT_MS) {
            try {
                streamPicker.candidates(loadDownloadLinks(servedUrl))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Stream: daftar server tidak terbaca untuk %s", servedUrl)
                emptyList()
            }
        }.orEmpty()
        // A page can come back without its full download table (the site sometimes
        // renders only one host, and a mirror may list fewer servers than the
        // canonical page). When the first read is that thin, the other mirrors are
        // asked as well so the player is not left with a single server to switch
        // between. The common case costs nothing extra.
        val servers = if (hostLinks.size < MIN_STREAM_SERVERS) {
            val extra = withTimeoutOrNull(STREAM_ENRICH_TIMEOUT_MS) {
                try {
                    loadMirrorLinks(servedUrl).flatMap { links ->
                        streamPicker.candidates(links)
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Timber.d(error, "Stream: server cadangan tidak terbaca untuk %s", servedUrl)
                    emptyList()
                }
            }.orEmpty()
            if (extra.isNotEmpty()) {
                Timber.i("Stream: %d server dari halaman, %d dari mirror", hostLinks.size, extra.size)
            }
            streamPicker.ordered((hostLinks + extra).distinctBy { it.url })
        } else {
            hostLinks
        }
        return StreamSource(
            playUrl = player ?: servedUrl,
            pageUrl = servedUrl,
            embedded = player != null,
            hosts = servers,
        )
    }

    override suspend fun loadDownloadLinks(episodeUrl: String): DownloadLinks? {
        val key = UrlUtils.normalizeUrl(episodeUrl)
        freshLinks(key)?.let {
            Timber.i("Using cached links for %s from %s", key, it.sourceUrl ?: key)
            return it
        }
        Timber.i("Reading download links for %s", episodeUrl)

        val ownHost = UrlUtils.hostOf(episodeUrl)
        val ownIsPrimary = SiteMirrors.isPrimaryHost(ownHost)

        var failure: Exception? = null
        var verification: NeedsVerificationException? = null
        var best: DownloadLinks? = null
        var bestSource: String? = null
        val tried = linkedSetOf<String>()

        suspend fun trySource(source: String) {
            if (!tried.add(UrlUtils.normalizeUrl(source))) return
            val page = try {
                fetcher.fetchDownloadLinksPage(source)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (challenge: NeedsVerificationException) {
                // Only the URL the user gave us should send them to the verify screen.
                if (source == episodeUrl) verification = challenge
                return
            } catch (error: Exception) {
                Timber.d(error, "Episode page unavailable at %s", source)
                failure = failure ?: error
                return
            }
            val servedUrl = page.finalUrl.ifBlank { source }
            if (!sameEpisodePage(key, servedUrl)) {
                Timber.w("Ignore links from another episode: %s (requested %s)", servedUrl, key)
                return
            }
            val links = DownloadLinkParser.parse(page.html, page.finalUrl)
            if (links == null || links.isEmpty) return
            Timber.i(
                "Links from %s: %s",
                servedUrl,
                links.data.entries.joinToString { (format, resolutions) ->
                    "$format=${resolutions.entries.joinToString { "${it.key}:${it.value.size}" }}"
                },
            )
            if (best == null || links.weight() > best!!.weight()) {
                best = links
                bestSource = servedUrl
            }
        }

        for (source in sourceOrder(key, episodeUrl)) {
            trySource(source)
            // The primary family is authoritative and all of its hosts share the
            // same content; once one succeeds there is nothing richer to find.
            if (best != null && SiteMirrors.isPrimaryHost(UrlUtils.hostOf(source))) break
        }

        val bestHost = bestSource?.let { UrlUtils.hostOf(it) }
        // The current domain often lists a single host; the canonical pages carry the
        // full server table. A thin page is therefore treated like a missing one.
        val thin = best == null || best!!.weight() < RICH_LINKS_THRESHOLD
        if (thin || (!ownIsPrimary && !SiteMirrors.isPrimaryHost(bestHost))) {
            // Both adapted primary paths failed, usually because this anime uses a
            // different slug there. Find the episode through the mirror's search.
            for (source in searchDerivedEpisodeUrls(
                episodeUrl = episodeUrl,
                hosts = SiteMirrors.knownHosts().filterNot { host ->
                    host.equals(ownHost, ignoreCase = true)
                },
            )) {
                trySource(source)
            }
        }

        best?.let { links ->
            val served = bestSource ?: episodeUrl
            Timber.i("Selected links for %s from %s", key, served)
            return remember(key, episodeUrl, served, links.copy(sourceUrl = served))
        }
        verification?.let { throw it }
        failure?.let { throw it }
        return null
    }

    /**
     * Every usable link set the other Samehadaku mirrors expose for this episode.
     * A parseable page is not enough: callers still scan each set for a live target,
     * because a placeholder mirror can return HTML and `.li` may only carry Gofile.
     */
    override suspend fun loadMirrorLinks(episodeUrl: String): List<DownloadLinks> {
        val results = mutableListOf<DownloadLinks>()
        val tried = linkedSetOf<String>()
        val coveredHosts = linkedSetOf<String>()

        suspend fun tryUrls(urls: Iterable<String>) {
            for (url in urls) {
                if (!tried.add(UrlUtils.normalizeUrl(url))) continue
                val page = try {
                    fetcher.fetchDownloadLinksPage(url)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (challenge: NeedsVerificationException) {
                    continue
                } catch (error: Exception) {
                    Timber.d(error, "Mirror page unavailable at %s", url)
                    continue
                }
                val servedUrl = page.finalUrl.ifBlank { url }
                if (!sameEpisodePage(episodeUrl, servedUrl)) {
                    Timber.w("Ignore mirror page for another episode: %s", servedUrl)
                    continue
                }
                val links = DownloadLinkParser.parse(page.html, page.finalUrl)
                if (links == null || links.isEmpty) continue
                UrlUtils.hostOf(servedUrl)?.let { coveredHosts += it }
                if (results.any { it.data == links.data }) continue
                Timber.i("Mirror %s served links for %s", servedUrl, episodeUrl)
                // Keep the page that actually served the links so the queue can
                // report which mirror was used instead of a generic message.
                results += links.copy(sourceUrl = servedUrl)
            }
        }

        tryUrls(SiteMirrors.candidates(episodeUrl))
        // The original page is a valid last resort: the canonical page may be the
        // richer one, but it can also be the dead one while `.li` still serves a file.
        tryUrls(listOf(episodeUrl))
        // Slug differences cannot be guessed by swapping hosts. Search the mirrors
        // whose direct episode URL did not parse, since those are the ones where the
        // anime slug is likely different.
        val ownHost = UrlUtils.hostOf(episodeUrl)
        tryUrls(
            searchDerivedEpisodeUrls(
                episodeUrl = episodeUrl,
                excludeHosts = coveredHosts + setOfNotNull(ownHost),
            ),
        )

        Timber.i("Found %d distinct mirror link set(s) for %s", results.size, episodeUrl)
        return results
    }

    private fun sourceOrder(key: String, episodeUrl: String): List<String> = buildList {
        mirrorCache[key]?.let { mirror ->
            if (System.currentTimeMillis() - mirror.savedAt < CACHE_TTL_MS) add(mirror.url)
        }
        val candidates = SiteMirrors.candidates(episodeUrl)
        if (SiteMirrors.isPrimaryHost(UrlUtils.hostOf(episodeUrl))) {
            add(episodeUrl)
            addAll(candidates)
        } else {
            // Prefer the richer canonical page over a sparse `.li`/legacy page.
            addAll(candidates)
            add(episodeUrl)
        }
    }.distinctBy { UrlUtils.normalizeUrl(it) }

    private suspend fun searchDerivedEpisodeUrls(
        episodeUrl: String,
        hosts: List<String> = SiteMirrors.knownHosts(),
        excludeHosts: Set<String> = emptySet(),
    ): List<String> {
        val ref = SiteMirrors.episodeRef(episodeUrl) ?: return emptyList()
        val urls = linkedSetOf<String>()
        for (host in hosts) {
            if (excludeHosts.any { it.equals(host, ignoreCase = true) }) continue
            val animePage = animePageBySearch(host, ref.animeSlug) ?: continue
            val episodes = EpisodeListParser.parse(animePage.html, animePage.finalUrl)
            val match = episodes.firstOrNull { episode ->
                episode.number == ref.number && episodeBelongsToAnime(episode, ref.animeSlug)
            }
            if (match == null) {
                Timber.w(
                    "%s has no episode %s for %s; refusing to use another anime",
                    animePage.finalUrl,
                    EpisodeNumbers.format(ref.number),
                    ref.animeSlug,
                )
                continue
            }
            Timber.i("Mirror episode for %s: %s", ref.animeSlug, match.url)
            urls += match.url
        }
        return urls.toList()
    }

    /**
     * Finds the anime page on a mirror, but only when the search result really is the
     * same series. Taking the first search hit used to attach an episode of a different
     * anime (with another quality/host set) to the user's download.
     */
    private suspend fun animePageBySearch(host: String, animeSlug: String): FetchedPage? {
        val term = Names.fromSlug(animeSlug)
        if (term.isBlank()) return null
        for (query in searchQueries(term)) {
            val page = animePageFromSearch(host, animeSlug, query) ?: continue
            return page
        }
        return null
    }

    /**
     * The site search returns nothing useful for a long, exact title. The full name is
     * tried first, then shorter queries built from it (the newest domain spells a
     * season as `2nd season`, which the canonical host writes as `season 2`).
     */
    private fun searchQueries(term: String): List<String> {
        val words = term.split(' ').filter { it.isNotBlank() }
        val queries = linkedSetOf(term)
        if (words.size > 3) queries += words.take(3).joinToString(" ")
        if (words.size > 2) queries += words.take(2).joinToString(" ")
        return queries.toList()
    }

    private suspend fun animePageFromSearch(
        host: String,
        animeSlug: String,
        term: String,
    ): FetchedPage? {
        val results = searchOnHost(host, term)
        if (results.isEmpty()) {
            Timber.i("Mirror search %s for %s returned no result", host, animeSlug)
            return null
        }

        val matching = results.filter { result ->
            Names.sameAnime(result.slug, animeSlug) ||
                Names.titleMatchesSlug(result.title, animeSlug)
        }
        results.filterNot { it in matching }.forEach { result ->
            Timber.i(
                "Mirror search %s: '%s' (%s) does not match %s",
                host,
                result.title,
                result.slug,
                animeSlug,
            )
        }
        val best = matching.maxByOrNull { result ->
            when {
                Names.sameAnime(result.slug, animeSlug) -> 2
                else -> 1
            }
        } ?: return null

        val page = try {
            fetcher.fetch(best.url, referer = "https://$host/")
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return null
        }
        val finalSlug = UrlUtils.lastPathSegment(page.finalUrl)
        val finalMatches = Names.sameAnime(finalSlug, animeSlug) ||
            Names.sameAnime(best.slug, animeSlug) ||
            Names.titleMatchesSlug(best.title, animeSlug)
        if (!finalMatches) {
            Timber.w(
                "Mirror search %s redirected to another anime: %s",
                host,
                page.finalUrl,
            )
            return null
        }
        Timber.i("Mirror search %s matched %s -> %s", host, animeSlug, page.finalUrl)
        return page
    }

    private fun episodeBelongsToAnime(episode: Episode, animeSlug: String): Boolean {
        val episodeAnime = SiteMirrors.episodeRef(episode.url)?.animeSlug ?: return false
        return Names.sameAnime(episodeAnime, animeSlug)
    }

    /** Guard for pages that redirect to a different anime's episode. */
    private fun sameEpisodePage(expectedUrl: String, candidateUrl: String): Boolean {
        val expected = SiteMirrors.episodeRef(expectedUrl) ?: return true
        val candidate = SiteMirrors.episodeRef(candidateUrl) ?: return true
        return expected.number == candidate.number &&
            Names.sameAnime(expected.animeSlug, candidate.animeSlug)
    }

    private suspend fun searchOnHost(host: String, term: String): List<AnimeSearchResult> {
        val root = "https://$host/"
        val url = "$root?s=" + URLEncoder.encode(term, "UTF-8")
        val page = try {
            fetcher.fetch(url, referer = root)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Search failed on %s", host)
            return emptyList()
        }
        return runCatching {
            SearchResultParser.parse(page.html, page.finalUrl, term)
        }.getOrDefault(emptyList())
    }

    private fun DownloadLinks.weight(): Int =
        data.values.sumOf { resolutions -> resolutions.values.sumOf { it.size } }

    private fun freshLinks(key: String): DownloadLinks? {
        val cached = linkCache[key] ?: return null
        if (System.currentTimeMillis() - cached.savedAt >= CACHE_TTL_MS) return null
        return cached.links
    }

    private fun remember(
        key: String,
        episodeUrl: String,
        source: String,
        links: DownloadLinks,
    ): DownloadLinks {
        val now = System.currentTimeMillis()
        linkCache[key] = CachedLinks(links, now)
        if (UrlUtils.normalizeUrl(source) != key) {
            mirrorCache[key] = WorkingMirror(source, now)
        } else {
            // The main domain works again; stop sending new attempts to a stale mirror.
            mirrorCache.remove(key)
        }
        return links
    }

    private companion object {
        const val CACHE_TTL_MS = 10 * 60 * 1000L

        /** The web player stays available when the host lookup is too slow. */
        const val STREAM_LOOKUP_TIMEOUT_MS = 20_000L
        /** Below this, the server list is treated as thin and the mirrors are asked. */
        const val MIN_STREAM_SERVERS = 3

        /** A page that lists fewer links than this is enriched from the other hosts. */
        const val RICH_LINKS_THRESHOLD = 3
        const val STREAM_ENRICH_TIMEOUT_MS = 15_000L
        const val MIN_SEARCH_LENGTH = 2
        /** Anime pages render at most 100 episodes, so a full page may be truncated. */
        const val EPISODE_PAGE_CAP = 100
        /** Sitemap pages allowed for a complete episode history (WordPress posts). */
        const val MAX_SITEMAP_FILES = 12
        const val MAX_SEARCH_MIRRORS = 3
        const val MAX_SCHEDULE_MIRRORS = 3
    }
}
