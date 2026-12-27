package app.samehadaku.dl.data.repository

import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.kuramanime.KuramanimeClient
import app.samehadaku.dl.data.kuramanime.KuramanimePage
import app.samehadaku.dl.data.network.FetchFailureException
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.parser.KuramanimeCatalogParser
import app.samehadaku.dl.data.parser.KuramanimeDetailParser
import app.samehadaku.dl.data.parser.KuramanimeEpisodeParser
import app.samehadaku.dl.data.parser.KuramanimeLinkParser
import app.samehadaku.dl.data.parser.KuramanimeScheduleParser
import app.samehadaku.dl.data.parser.KuramanimeSearchParser
import app.samehadaku.dl.data.parser.StreamPlayerParser
import app.samehadaku.dl.data.stream.StreamLinkPicker
import app.samehadaku.dl.domain.model.AnimeDetail
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.EpisodePreview
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.StreamSource
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.jsoup.Jsoup
import timber.log.Timber

/**
 * Kuramanime side of the app: anime pages become episode lists, episode pages become
 * the quality/mirror table the rest of the download pipeline already understands.
 *
 * Detection of a single episode URL is a network call only to learn the anime title
 * (used for the download folder); the page is cached by [KuramanimeClient] so the
 * quality screen does not read it twice.
 */
@Singleton
class KuramanimeRepository @Inject constructor(
    private val client: KuramanimeClient,
    private val streamPicker: StreamLinkPicker,
) {

    private data class CachedLinks(val links: DownloadLinks, val savedAt: Long)

    private val linkCache = ConcurrentHashMap<String, CachedLinks>()

    suspend fun detectEpisodes(url: String): DetectionResult {
        val input = UrlUtils.normalizeInput(url)
        if (!UrlUtils.isHttpUrl(input)) {
            throw FetchFailureException("URL tidak valid. Tempel tautan episode atau anime Kuramanime.")
        }
        if (!KuramanimeUrls.isKuramanimeUrl(input)) {
            throw FetchFailureException("Tempel tautan dari Kuramanime, bukan situs lain.")
        }
        if (KuramanimeUrls.isAnimePage(input)) return detectAnime(input)
        if (!KuramanimeUrls.isEpisodePage(input)) {
            throw FetchFailureException(
                "Tempel URL episode (/episode/...) atau halaman anime (/anime/...) Kuramanime.",
            )
        }
        return detectSingleEpisode(input)
    }

    /**
     * Anime cards from the site's own search page (`/anime?search=`). The page is
     * already ranked and filtered by the site, so the cards are returned as they are.
     * At most [MAX_SEARCH_PAGES] pages are read; the second page is only fetched when
     * the first one produced new titles.
     */
    suspend fun searchAnime(query: String): List<AnimeSearchResult> {
        val term = query.trim()
        if (term.length < MIN_SEARCH_LENGTH) return emptyList()
        val encoded = URLEncoder.encode(term, "UTF-8")

        val results = linkedMapOf<String, AnimeSearchResult>()
        for (page in 1..MAX_SEARCH_PAGES) {
            val url = buildString {
                append(client.activeBase)
                append("/anime?search=")
                append(encoded)
                if (page > 1) append("&page=").append(page)
            }
            val fetched = try {
                client.fetch(url, referer = client.activeBase)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (results.isEmpty()) throw error
                Timber.d(error, "Kuramanime: halaman pencarian %d gagal dibuka", page)
                break
            }
            val cards = KuramanimeSearchParser.parse(fetched.html, fetched.finalUrl)
            if (cards.isEmpty()) break
            var added = 0
            for (card in cards) {
                if (results.putIfAbsent(card.url, card) == null) added++
            }
            if (added == 0) break
        }
        Timber.i("Kuramanime search '%s': %d result(s)", term, results.size)
        return results.values.toList()
    }

    /**
     * One page of the Beranda catalog: latest updates or the most watched anime.
     * The list pages carry 18 cards, so callers only read more when needed.
     */
    suspend fun loadCatalog(mode: CatalogMode, page: Int = 1): List<AnimeSearchResult> {
        val suffix = if (page > 1) "&page=$page" else ""
        val url = client.activeBase + mode.kuramanimePath + suffix
        val fetched = client.fetch(url, referer = client.activeBase)
        val cards = KuramanimeCatalogParser.parse(fetched.html, fetched.finalUrl)
        Timber.i("Kuramanime catalog %s page %d: %d item", mode.name, page, cards.size)
        return cards
    }

    /**
     * Weekly release schedule (`/schedule`). The site spreads the ongoing anime
     * over several pages, so pages are fetched in small parallel batches; reading
     * them one by one made the Jadwal screen wait around half a minute. A page
     * that fails or is empty stops the walk, and the cards already collected are
     * still returned.
     */
    suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem> = coroutineScope {
        val items = linkedMapOf<String, ReleaseScheduleItem>()
        var verification: NeedsVerificationException? = null
        var batchStart = 1
        while (batchStart <= MAX_SCHEDULE_PAGES) {
            val batchEnd = minOf(
                batchStart + SCHEDULE_PAGE_BATCH_SIZE - 1,
                MAX_SCHEDULE_PAGES,
            )
            val requests = (batchStart..batchEnd).map { page ->
                page to async {
                    try {
                        Result.success(
                            client.fetch(
                                "${client.activeBase}/schedule?page=$page",
                                referer = client.activeBase,
                            ),
                        )
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                }
            }

            var stop = false
            for ((index, request) in requests.withIndex()) {
                val (page, deferred) = request
                val fetched = deferred.await().fold(
                    onSuccess = { it },
                    onFailure = { error ->
                        when (error) {
                            is NeedsVerificationException -> {
                                verification = verification ?: error
                            }
                            else -> {
                                if (items.isEmpty()) throw error
                                Timber.d(error, "Kuramanime: jadwal halaman %d gagal dibuka", page)
                            }
                        }
                        stop = true
                        null
                    },
                )
                val cards = fetched?.let { result ->
                    KuramanimeScheduleParser.parse(result.html, result.finalUrl)
                }
                if (cards.isNullOrEmpty()) {
                    stop = true
                    requests.drop(index + 1).forEach { (_, rest) -> rest.cancel() }
                    break
                }
                var added = 0
                for (card in cards) {
                    val key = card.url ?: "${card.day}|${card.title}"
                    if (items.putIfAbsent(key, card) == null) added++
                }
                if (added == 0) {
                    stop = true
                    requests.drop(index + 1).forEach { (_, rest) -> rest.cancel() }
                    break
                }
            }
            if (stop) break
            batchStart = batchEnd + 1
        }
        verification?.let { throw it }
        Timber.i("Kuramanime schedule: %d item", items.size)
        items.values.toList()
    }

    /**
     * Synopsis, score and the info table of an anime page. Returns null for anything
     * that is not an anime page, so the detail screen simply hides the summary block.
     */
    suspend fun loadAnimeDetail(url: String): AnimeDetail? {
        if (!KuramanimeUrls.isAnimePage(url)) return null
        val page = try {
            client.fetch(url, referer = client.activeBase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: detail anime tidak terbaca: %s", url)
            return null
        }
        return KuramanimeDetailParser.parse(page.html, page.finalUrl)
    }

    /**
     * Kuramanime has no embed iframe: the page builds an hls.js player from a token.
     * The download mirrors (kDrive, Pixeldrain, ...) do carry real video files, so the
     * page is only the fallback when no host could be resolved.
     */
    suspend fun loadStreamSource(episodeUrl: String): StreamSource? {
        if (!KuramanimeUrls.isKuramanimeUrl(episodeUrl)) return null
        val page = try {
            client.fetch(episodeUrl, referer = client.activeBase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: player tidak terbaca: %s", episodeUrl)
            return null
        }
        val servedUrl = page.finalUrl.ifBlank { episodeUrl }
        val player = StreamPlayerParser.parse(page.html, servedUrl)
        val hostLinks = withTimeoutOrNull(STREAM_LOOKUP_TIMEOUT_MS) {
            try {
                streamPicker.candidates(loadDownloadLinks(servedUrl))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Kuramanime: daftar server tidak terbaca untuk %s", servedUrl)
                emptyList()
            }
        }.orEmpty()
        return StreamSource(
            playUrl = player ?: servedUrl,
            pageUrl = servedUrl,
            embedded = player != null,
            hosts = hostLinks,
        )
    }

    /**
     * Every episode of the anime an episode page belongs to, so the streaming
     * player can move to the next episode without leaving the screen.
     */
    suspend fun loadStreamPlaylist(episodeUrl: String): List<Episode> {
        if (!KuramanimeUrls.isKuramanimeUrl(episodeUrl)) return emptyList()
        val ref = KuramanimeUrls.animeRef(episodeUrl) ?: return emptyList()
        val animeUrl = "${UrlUtils.siteRoot(episodeUrl)}anime/${ref.id}/${ref.slug}/"
        return try {
            detectEpisodes(animeUrl).episodes
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: daftar episode streaming tidak terbaca: %s", animeUrl)
            emptyList()
        }
    }

    suspend fun loadDownloadLinks(episodeUrl: String): DownloadLinks? {
        if (!KuramanimeUrls.isKuramanimeUrl(episodeUrl)) return null
        val key = UrlUtils.normalizeUrl(episodeUrl)
        linkCache[key]?.let { cached ->
            if (System.currentTimeMillis() - cached.savedAt < CACHE_TTL_MS) return cached.links
            linkCache.remove(key)
        }

        var lastError: Exception? = null
        var finalUrl = episodeUrl
        // The first request after opening a screen sometimes comes back without the
        // mirror buttons (the site drops the token once, or the page is served from a
        // stale cache), while the same request succeeds a moment later. Retry the whole
        // flow here so the quality screen does not have to ask the user to press
        // "Coba lagi" for what is really a duplicate request.
        for (attempt in 0 until LINK_ATTEMPTS) {
            if (attempt > 0) {
                delay(LINK_RETRY_DELAY_MS * attempt)
                Timber.i("Kuramanime: ulangi baca tautan %s (percobaan %d)", episodeUrl, attempt + 1)
            }
            try {
                val page = client.fetch(
                    episodeUrl,
                    referer = client.activeBase,
                    refresh = attempt > 0,
                )
                finalUrl = page.finalUrl
                var links = KuramanimeLinkParser.parse(page.html, page.finalUrl)

                if (links == null) {
                    // The buttons only exist after the token POST; the reference script
                    // detects this from a placeholder sentence, here an empty parse is enough.
                    Timber.i("Kuramanime: tautan belum ada di HTML awal, mengikuti alur token")
                    val dynamic = client.downloadSection(episodeUrl)
                    if (dynamic != null) {
                        links = KuramanimeLinkParser.parse(dynamic.html, dynamic.finalUrl)
                    }
                }

                if (links != null) {
                    val result = links.copy(sourceUrl = finalUrl)
                    linkCache[key] = CachedLinks(result, System.currentTimeMillis())
                    return result
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                throw verification
            } catch (error: Exception) {
                lastError = error
                Timber.w(error, "Kuramanime: gagal membaca tautan %s", episodeUrl)
            }
        }

        if (lastError != null) throw lastError
        Timber.w("Kuramanime: tidak ada tautan unduhan untuk %s", episodeUrl)
        return null
    }

    private suspend fun detectAnime(url: String): DetectionResult {
        val page = client.fetch(url, referer = client.activeBase)
        val episodes = collectEpisodes(page.html, page.finalUrl)
        if (episodes.isEmpty()) {
            throw FetchFailureException(
                "Tidak ada episode yang terdeteksi di halaman anime Kuramanime ini.",
            )
        }
        val slug = KuramanimeEpisodeParser.animeSlug(page.html, page.finalUrl)
            ?.takeIf { it.isNotBlank() }
            ?: KuramanimeUrls.animeRef(url)?.slug
            ?: "anime"
        Timber.i("Kuramanime: %d episode untuk %s", episodes.size, slug)
        return DetectionResult(
            sourceUrl = UrlUtils.normalizeInput(url),
            finalUrl = page.finalUrl,
            animeSlug = slug,
            episodes = episodes,
            isListPage = true,
            animeDetail = KuramanimeDetailParser.parse(page.html, page.finalUrl),
        )
    }

    private suspend fun collectEpisodes(html: String, pageUrl: String): List<Episode> {
        val episodes = linkedMapOf<String, Episode>()

        fun absorb(pageHtml: String, url: String): Int {
            val before = episodes.size
            for (episode in KuramanimeEpisodeParser.parse(pageHtml, url)) {
                episodes.putIfAbsent(episode.url, episode)
            }
            return episodes.size - before
        }

        absorb(html, pageUrl)

        // Page 1 holds the oldest episodes and the newest ones only appear on the
        // last page, so a fixed page limit silently cut off the newest episodes of a
        // long series. Walk the numbered pages until one brings nothing new; a page
        // that fails is retried, then read again after the walk so a single hiccup
        // cannot leave a hole in the numbering.
        val nextLink = KuramanimeEpisodeParser.pageLinks(html, pageUrl)
            .firstOrNull { PAGE_PARAM.containsMatchIn(it) }
        if (nextLink != null) {
            val failed = mutableListOf<String>()
            // Page URLs differ only by their query (`?page=2`), and UrlUtils.normalizeUrl
            // drops the query, so every page used to look like page 1 and was skipped.
            // Keep the query here so the walk can actually leave the first page.
            val visited = linkedSetOf(pageUrl.trim().substringBefore('#'))
            var fetchedPages = 1
            var page = 2
            while (page <= MAX_LIST_PAGES && fetchedPages < MAX_LIST_PAGES) {
                val url = nextLink.replace(PAGE_PARAM, "page=$page")
                if (!visited.add(url.trim().substringBefore('#'))) {
                    page++
                    continue
                }
                val fetched = fetchEpisodeListPage(url, pageUrl)
                if (fetched == null) {
                    failed += url
                    page++
                    continue
                }
                fetchedPages++
                if (absorb(fetched.html, fetched.finalUrl) == 0) break
                page++
            }
            for (url in failed) {
                val fetched = fetchEpisodeListPage(url, pageUrl) ?: continue
                absorb(fetched.html, fetched.finalUrl)
            }
        }

        val result = episodes.values.sortedBy { it.number }
        val known = result.map { it.number }.toSet()
        val first = result.firstOrNull()?.number ?: return result
        val missing = EpisodeNumbers.missingWholeNumbers(
            first = first,
            last = result.last().number,
            known = known,
            limit = MAX_LOGGED_MISSING,
        )
        if (missing.isNotEmpty()) {
            Timber.w(
                "Kuramanime: daftar episode %s masih bolong di %s",
                missing.map(EpisodeNumbers::format),
                pageUrl,
            )
        }
        return result
    }

    /**
     * Newest [limit] episodes only. Kuramanime lists episodes oldest first and puts the
     * newest ones on the last page, so the last page is estimated from the numbers on
     * page 1 (including the "Terbaru" quick link) and the walk continues towards page 1
     * only as far as the preview needs. Long series therefore open in a couple of
     * requests instead of reading every list page first.
     */
    suspend fun loadEpisodePreview(url: String, limit: Int): EpisodePreview {
        if (!KuramanimeUrls.isAnimePage(url)) {
            return singleEpisodePreview(url)
        }
        val page = try {
            client.fetch(url, referer = client.activeBase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            throw verification
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: preview episode tidak terbaca: %s", url)
            return EpisodePreview(emptyList(), hasMore = false)
        }
        val first = KuramanimeEpisodeParser.parse(page.html, page.finalUrl)
        if (first.isEmpty()) return EpisodePreview(emptyList(), hasMore = false)
        val nextLink = KuramanimeEpisodeParser.pageLinks(page.html, page.finalUrl)
            .firstOrNull { PAGE_PARAM.containsMatchIn(it) }
            ?: run {
                // A short series fits on one page. The detail screen still shows only
                // the newest [limit] rows, so the older ones must stay reachable.
                val ordered = first.sortedBy { it.number }
                val newest = ordered.takeLast(limit)
                return EpisodePreview(newest, hasMore = ordered.size > newest.size)
            }

        val newest = first.maxOf { it.number }
        var lastPage = estimateLastPage(first)
        var lastPageEpisodes = emptyList<Episode>()
        var probes = 0
        while (probes < MAX_PAGE_PROBES) {
            probes++
            val fetched = fetchEpisodeListPage(
                nextLink.replace(PAGE_PARAM, "page=$lastPage"),
                page.finalUrl,
            )
            val parsed = fetched?.let { KuramanimeEpisodeParser.parse(it.html, it.finalUrl) }
                .orEmpty()
            when {
                parsed.isEmpty() && lastPage > 1 -> lastPage--
                parsed.isNotEmpty() && parsed.maxOf { it.number } < newest -> lastPage++
                else -> {
                    lastPageEpisodes = listPageEpisodes(parsed)
                    break
                }
            }
        }

        val collected = linkedMapOf<String, Episode>()
        var reachedFirst = false
        var pageNumber = lastPage
        while (pageNumber >= 1) {
            if (pageNumber == 1) {
                for (episode in first) collected.putIfAbsent(episode.url, episode)
                reachedFirst = true
                break
            }
            val pageEpisodes = if (pageNumber == lastPage) {
                lastPageEpisodes
            } else {
                fetchEpisodeListPage(
                    nextLink.replace(PAGE_PARAM, "page=$pageNumber"),
                    page.finalUrl,
                )?.let { KuramanimeEpisodeParser.parse(it.html, it.finalUrl) }
                    .orEmpty()
                    .let(::listPageEpisodes)
            }
            for (episode in pageEpisodes) collected.putIfAbsent(episode.url, episode)
            if (collected.size >= limit) break
            pageNumber--
        }

        val ordered = collected.values.sortedBy { it.number }
        return EpisodePreview(
            episodes = ordered.takeLast(limit),
            hasMore = !reachedFirst || ordered.size > limit,
        )
    }

    /** Episode pages are their own preview: one episode, nothing older to read. */
    private suspend fun singleEpisodePreview(url: String): EpisodePreview {
        val finalUrl = try {
            client.fetch(url, referer = client.activeBase).finalUrl
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            throw verification
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: preview episode tidak terbaca: %s", url)
            url
        }
        val number = KuramanimeUrls.episodeNumber(finalUrl)
            ?: KuramanimeUrls.episodeNumber(url)
            ?: 1.0
        return EpisodePreview(
            listOf(Episode(number = number, url = finalUrl, slug = UrlUtils.lastPathSegment(finalUrl))),
            hasMore = false,
        )
    }

    /**
     * A list page also shows "Terlama"/"Terbaru" quick links. On pages after the first
     * the "Terlama" link points far below the page's own run, which would look like a
     * hole in the preview, so an outlier below the largest gap is dropped.
     */
    private fun listPageEpisodes(parsed: List<Episode>): List<Episode> {
        if (parsed.size < 2) return parsed
        val sorted = parsed.sortedBy { it.number }
        var largestGap = 0.0
        var gapIndex = 0
        for (index in 1 until sorted.size) {
            val gap = sorted[index].number - sorted[index - 1].number
            if (gap > largestGap) {
                largestGap = gap
                gapIndex = index
            }
        }
        return if (largestGap > QUICK_LINK_GAP) sorted.drop(gapIndex) else sorted
    }

    /**
     * Page 1 also carries the "Terbaru" quick link, which points past the page's own
     * run of episodes, so one entry is left out of the page-size estimate.
     */
    private fun estimateLastPage(pageOne: List<Episode>): Int {
        val oldest = pageOne.minOf { it.number }
        val newest = pageOne.maxOf { it.number }
        val perPage = (pageOne.size - 1).coerceAtLeast(1)
        return ((newest - oldest) / perPage + 1.0).toInt().coerceAtLeast(1)
    }

    /** One episode list page, retried so a transient failure does not skip 12 episodes. */
    private suspend fun fetchEpisodeListPage(url: String, referer: String): KuramanimePage? {
        for (attempt in 0 until LIST_PAGE_ATTEMPTS) {
            if (attempt > 0) delay(LIST_PAGE_RETRY_DELAY_MS * attempt)
            try {
                return client.fetch(url, referer = referer, refresh = attempt > 0)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                throw verification
            } catch (error: Exception) {
                Timber.d(error, "Kuramanime: halaman episode gagal dibuka: %s", url)
            }
        }
        return null
    }

    private suspend fun detectSingleEpisode(url: String): DetectionResult {
        val slug = UrlUtils.lastPathSegment(url).ifBlank { "episode" }
        var finalUrl = url
        var animeSlug = slug
        try {
            val page = client.fetch(url, referer = client.activeBase)
            finalUrl = page.finalUrl
            val document = Jsoup.parse(page.html, page.finalUrl)
            val animeHref = document.select("a[href]")
                .mapNotNull { anchor -> anchor.absUrl("href").ifBlank { anchor.attr("href") } }
                .firstOrNull { KuramanimeUrls.isAnimePage(it) }
            animeSlug = animeHref?.let { KuramanimeUrls.animeRef(it)?.slug }
                ?: KuramanimeEpisodeParser.animeTitle(page.html)
                    ?.let { app.samehadaku.dl.core.Names.toSlug(it) }
                ?: slug
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: app.samehadaku.dl.data.network.NeedsVerificationException) {
            throw verification
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: detail episode tidak terbaca, memakai slug URL")
        }

        val number = KuramanimeUrls.episodeNumber(finalUrl)
            ?: KuramanimeUrls.episodeNumber(url)
            ?: 1.0
        return DetectionResult(
            sourceUrl = UrlUtils.normalizeInput(url),
            finalUrl = finalUrl,
            animeSlug = animeSlug,
            episodes = listOf(Episode(number = number, url = finalUrl, slug = slug)),
            isListPage = false,
        )
    }

    private companion object {
        const val CACHE_TTL_MS = 10 * 60 * 1000L

        /** The site player stays available when the host lookup is too slow. */
        const val STREAM_LOOKUP_TIMEOUT_MS = 20_000L
        const val LINK_ATTEMPTS = 3
        const val LINK_RETRY_DELAY_MS = 450L
        /** Episode list pages (roughly 13 episodes each) kept for one anime. */
        const val MAX_LIST_PAGES = 40
        /** Reads spent finding the last list page before the preview gives up adjusting. */
        const val MAX_PAGE_PROBES = 4
        /** A gap bigger than this separates a quick link from the page's own episodes. */
        const val QUICK_LINK_GAP = 3.0
        const val LIST_PAGE_ATTEMPTS = 3
        const val LIST_PAGE_RETRY_DELAY_MS = 350L
        const val MAX_LOGGED_MISSING = 20
        val PAGE_PARAM = Regex("page=\\d+")
        const val MAX_SEARCH_PAGES = 2
        const val MAX_SCHEDULE_PAGES = 12
        const val SCHEDULE_PAGE_BATCH_SIZE = 5
        const val MIN_SEARCH_LENGTH = 2
    }
}
