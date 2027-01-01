package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SubscriptionPolicy
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.anilist.AniListMetadataRepository
import app.samehadaku.dl.data.anilist.AniListTitleMatchPolicy
import app.samehadaku.dl.data.network.FetchFailureException
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import app.samehadaku.dl.domain.model.Subscription
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Follows an anime page. Only list pages (`/anime/<slug>/`) make sense here;
 * a single episode URL has no episode list to watch for updates.
 */
class AddSubscriptionUseCase @Inject constructor(
    private val detectEpisodes: DetectEpisodesUseCase,
    private val subscriptions: SubscriptionRepository,
    private val aniList: AniListMetadataRepository,
) {

    suspend operator fun invoke(
        url: String,
        lastEpisode: Double = 0.0,
        name: String? = null,
    ): Subscription {
        return fromDetection(detectEpisodes(url), lastEpisode, name)
    }

    suspend fun fromDetection(
        detection: DetectionResult,
        lastEpisode: Double = 0.0,
        name: String? = null,
        downloadedEpisodes: Set<Double>? = null,
    ): Subscription {
        requireFollowableListPage(detection)
        val slug = detection.animeSlug.ifBlank { UrlUtils.lastPathSegment(detection.finalUrl) }
        if (slug.isBlank()) {
            throw FetchFailureException("Slug anime tidak bisa dibaca dari URL ini.")
        }
        val siteCompleted = SubscriptionPolicy.isCompletedStatus(
            detection.animeDetail?.status,
        )
        val siteTotal = SubscriptionPolicy.parseTotalEpisodes(detection.animeDetail?.totalEpisodes)
        // AniList also supplies the season's airing status, so an ongoing title
        // with a site total still gets a saved id for later status refreshes.
        val lookup = if (!siteCompleted || siteTotal == 0) {
            try {
                aniList.findSeason(
                    sourceTitles = listOfNotNull(
                        detection.animeDetail?.title,
                        name,
                        Names.fromSlug(slug),
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val completed = siteCompleted || lookup?.media?.isFinishedAiring == true
        val totalEpisodes = SubscriptionPolicy.detectedTotalEpisodes(
            siteTotal = detection.animeDetail?.totalEpisodes,
            aniListTotal = lookup?.media?.totalEpisodes,
            seriesFinished = completed,
            availableEpisodeNumbers = detection.episodes.map { it.number },
        )
        val availableEpisodeCount = SubscriptionPolicy.availableEpisodeCount(
            detection.episodes.map { it.number },
        )
        val subscription = Subscription(
            // The card title is already human readable; the slug of a Kuramanime page
            // (`one-piece-OreGjicNb0Fh`) would end up in Langganan as gibberish.
            name = name?.trim()?.takeIf { it.isNotBlank() }
                ?: detection.animeDetail?.title?.takeIf { it.isNotBlank() }
                ?: Names.fromSlug(slug),
            animeUrl = UrlUtils.normalizeUrl(detection.finalUrl),
            slug = slug,
            lastEpisode = lastEpisode.coerceAtLeast(0.0),
            totalEpisodes = totalEpisodes,
            availableEpisodeCount = availableEpisodeCount,
            aniListId = lookup?.media?.id,
            aniListCheckedAt = if (lookup != null) System.currentTimeMillis() else 0L,
            aniListMatchVersion = if (lookup != null) AniListTitleMatchPolicy.MATCH_VERSION else 0,
            seriesFinished = completed,
            downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                episodes = downloadedEpisodes,
                lastEpisode = lastEpisode,
            ),
        )
        subscriptions.addOrUpdate(subscription)
        return subscription
    }
}

/**
 * A new or single-episode series still has an anime page that can be followed, so
 * only the page kind is checked here; the number of listed episodes may be one.
 */
internal fun requireFollowableListPage(detection: DetectionResult) {
    if (!detection.isListPage) {
        throw FetchFailureException(
            "Tempel URL halaman anime (contoh: .../anime/judul/), bukan URL satu episode.",
        )
    }
}
