package app.samehadaku.dl.domain.repository

import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.AnimeDetail
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.EpisodePreview
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.StreamSource

interface SiteRepository {
    suspend fun detectEpisodes(url: String): DetectionResult

    /**
     * Newest [limit] episodes only, so the detail screen can show a short first page
     * before the full history (mirrors, sitemap) is read. Older episodes are read
     * with a larger [limit] when the user pages back.
     */
    suspend fun loadEpisodePreview(url: String, limit: Int): EpisodePreview

    /**
     * Searches the site (`/?s=`) and returns the anime cards on the result page.
     * Mirrors are tried when the first host cannot be read.
     */
    suspend fun searchAnime(query: String): List<AnimeSearchResult>
    suspend fun loadAnimeDetail(url: String): AnimeDetail?
    suspend fun loadReleaseSchedule(): List<ReleaseScheduleItem>
    suspend fun loadSiteAnnouncements(): List<String>
    suspend fun loadDownloadLinks(episodeUrl: String): DownloadLinks?

    /**
     * Episode list of the series an episode belongs to, used by the streaming
     * player so next/previous stay inside the player. Empty when it cannot be read.
     */
    suspend fun loadStreamPlaylist(episodeUrl: String): List<Episode>

    /**
     * Player for watching [episodeUrl] online without downloading it. The episode page
     * is always read first, because the embed URL only exists in the served HTML.
     * Returns null when the page itself cannot be read.
     */
    suspend fun loadStreamSource(episodeUrl: String): StreamSource?

    /**
     * Reads the episode page from every Samehadaku mirror and returns each distinct
     * link set that actually parsed. The URL's own page is included as a last resort
     * because the richer canonical page can be dead while the mirror still serves a
     * file. A parseable page is not proof that its uploads still work, so callers must
     * try the sets in order until one yields a live target. Returns an empty list when
     * no page works.
     */
    suspend fun loadMirrorLinks(episodeUrl: String): List<DownloadLinks>
}
