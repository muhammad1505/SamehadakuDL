package app.samehadaku.dl.data.repository

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.domain.model.AnimeDetail
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.EpisodePreview
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.StreamSource
import app.samehadaku.dl.domain.repository.SiteRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import timber.log.Timber

/**
 * Chooses the site implementation from the URL the user pasted. Everything that carries
 * a pasted link (detection, download links) is routed; search queries both sites and
 * merges the cards; release schedule and announcements stay on the Samehadaku
 * implementation because Kuramanime has no counterpart for them yet.
 */
@Singleton
class SourceSiteRepository @Inject constructor(
    private val samehadaku: SiteRepositoryImpl,
    private val kuramanime: KuramanimeRepository,
) : SiteRepository {

    override suspend fun detectEpisodes(url: String): DetectionResult =
        if (KuramanimeUrls.isKuramanimeUrl(url)) {
            kuramanime.detectEpisodes(url)
        } else {
            samehadaku.detectEpisodes(url)
        }

    override suspend fun loadEpisodePreview(url: String, limit: Int): EpisodePreview =
        if (KuramanimeUrls.isKuramanimeUrl(url)) {
            kuramanime.loadEpisodePreview(url, limit)
        } else {
            samehadaku.loadEpisodePreview(url, limit)
        }

    override suspend fun loadDownloadLinks(episodeUrl: String): DownloadLinks? =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            kuramanime.loadDownloadLinks(episodeUrl)
        } else {
            samehadaku.loadDownloadLinks(episodeUrl)
        }

    override suspend fun loadStreamPlaylist(episodeUrl: String): List<app.samehadaku.dl.domain.model.Episode> =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            kuramanime.loadStreamPlaylist(episodeUrl)
        } else {
            samehadaku.loadStreamPlaylist(episodeUrl)
        }

    override suspend fun loadStreamSource(episodeUrl: String): StreamSource? =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            kuramanime.loadStreamSource(episodeUrl)
        } else {
            samehadaku.loadStreamSource(episodeUrl)
        }

    /** Mirrors are a Samehadaku-only feature; Kuramanime episodes have a single page. */
    override suspend fun loadMirrorLinks(episodeUrl: String): List<DownloadLinks> =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            emptyList()
        } else {
            samehadaku.loadMirrorLinks(episodeUrl)
        }

    /**
     * The search screen shows both sites at once, alternating so neither list can bury
     * the other (Samehadaku alone can fill a dozen rows for one title). The two requests
     * run in parallel, and a failure on one site only hides that site's results — the
     * other one still fills the list. Errors are rethrown only when both sites came back
     * empty.
     */
    override suspend fun searchAnime(query: String): List<AnimeSearchResult> = coroutineScope {
        val samehadakuResults = async { runCatchingResult { samehadaku.searchAnime(query) } }
        val kuramanimeResults = async { runCatchingResult { kuramanime.searchAnime(query) } }
        val first = samehadakuResults.await()
        val second = kuramanimeResults.await()

        val merged = interleave(
            first.getOrNull().orEmpty().distinctBy { it.url },
            second.getOrNull().orEmpty().distinctBy { it.url },
        )
        if (merged.isNotEmpty()) {
            merged
        } else {
            (first.exceptionOrNull() ?: second.exceptionOrNull())?.let { throw it }
            emptyList()
        }
    }

    /** Samehadaku card, Kuramanime card, then back to Samehadaku, keeping each order. */
    private fun interleave(
        first: List<AnimeSearchResult>,
        second: List<AnimeSearchResult>,
    ): List<AnimeSearchResult> {
        val merged = ArrayList<AnimeSearchResult>(first.size + second.size)
        for (index in 0 until maxOf(first.size, second.size)) {
            first.getOrNull(index)?.let { merged += it }
            second.getOrNull(index)?.let { merged += it }
        }
        return merged
    }

    override suspend fun loadAnimeDetail(url: String): AnimeDetail? =
        if (KuramanimeUrls.isKuramanimeUrl(url)) {
            kuramanime.loadAnimeDetail(url)
        } else {
            samehadaku.loadAnimeDetail(url)
        }

    override suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem> =
        samehadaku.loadReleaseSchedule()

    override suspend fun loadSiteAnnouncements(): List<String> =
        samehadaku.loadSiteAnnouncements()

    private inline fun <T> runCatchingResult(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Timber.w(error, "Pencarian salah satu situs gagal")
        Result.failure(error)
    }
}
