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

/**
 * Chooses the site implementation from the URL the user pasted. Everything that carries
 * a pasted link (detection, download links) is routed; site-wide pages (search, release
 * schedule, announcements, Samehadaku mirrors) stay on the Samehadaku implementation
 * because Kuramanime has no counterpart for them yet.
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

    override suspend fun searchAnime(query: String): List<AnimeSearchResult> =
        samehadaku.searchAnime(query)

    override suspend fun loadAnimeDetail(url: String): AnimeDetail? =
        samehadaku.loadAnimeDetail(url)

    override suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem> =
        samehadaku.loadReleaseSchedule()

    override suspend fun loadSiteAnnouncements(): List<String> =
        samehadaku.loadSiteAnnouncements()
}
