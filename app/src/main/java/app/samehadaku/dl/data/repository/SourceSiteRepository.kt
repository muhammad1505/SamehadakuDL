package app.samehadaku.dl.data.repository

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.domain.model.AnimeDetail
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.repository.SiteRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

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

    override suspend fun loadDownloadLinks(episodeUrl: String): DownloadLinks? =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            kuramanime.loadDownloadLinks(episodeUrl)
        } else {
            samehadaku.loadDownloadLinks(episodeUrl)
        }

    /** Mirrors are a Samehadaku-only feature; Kuramanime episodes have a single page. */
    override suspend fun loadMirrorLinks(episodeUrl: String): List<DownloadLinks> =
        if (KuramanimeUrls.isKuramanimeUrl(episodeUrl)) {
            emptyList()
        } else {
            samehadaku.loadMirrorLinks(episodeUrl)
        }

    /**
     * The search screen shows both sites at once: Samehadaku cards first, then
     * Kuramanime cards. The two requests run in parallel, and a failure on one site
     * only hides that site's results — the other one still fills the list. Errors are
     * rethrown only when both sites came back empty.
     */
    override suspend fun searchAnime(query: String): List<AnimeSearchResult> = coroutineScope {
        val samehadakuResults = async { runCatchingResult { samehadaku.searchAnime(query) } }
        val kuramanimeResults = async { runCatchingResult { kuramanime.searchAnime(query) } }
        val first = samehadakuResults.await()
        val second = kuramanimeResults.await()

        val merged = first.getOrNull().orEmpty() + second.getOrNull().orEmpty()
        if (merged.isNotEmpty()) {
            merged.distinctBy { it.url }
        } else {
            (first.exceptionOrNull() ?: second.exceptionOrNull())?.let { throw it }
            emptyList()
        }
    }

    /** Kuramanime anime pages have no detail parser yet; skip the Samehadaku lookup. */
    override suspend fun loadAnimeDetail(url: String): AnimeDetail? =
        if (KuramanimeUrls.isKuramanimeUrl(url)) null else samehadaku.loadAnimeDetail(url)

    override suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem> =
        samehadaku.loadReleaseSchedule()

    override suspend fun loadSiteAnnouncements(): List<String> =
        samehadaku.loadSiteAnnouncements()

    private inline fun <T> runCatchingResult(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(error)
    }
}
