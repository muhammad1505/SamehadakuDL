package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SubscriptionPolicy
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.anilist.AniListMetadataRepository
import app.samehadaku.dl.data.anilist.AniListTitleMatchPolicy
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.network.NetworkUnavailableException
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.Subscription
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import timber.log.Timber

data class SubscriptionCheck(
    val subscription: Subscription,
    val newEpisodes: List<Episode>,
)

data class SubscriptionFailure(
    val subscription: Subscription,
    val message: String,
)

data class SubscriptionCheckResult(
    val checks: List<SubscriptionCheck> = emptyList(),
    val upToDate: List<Subscription> = emptyList(),
    val failures: List<SubscriptionFailure> = emptyList(),
) {
    val newEpisodeCount: Int get() = checks.sumOf { it.newEpisodes.size }
    val hasAnything: Boolean get() = checks.isNotEmpty() || failures.isNotEmpty()
}

/**
 * Checks every followed anime for episodes newer than the recorded last episode,
 * mirroring the "Lanjutkan subscribe" mode of the Python downloader.
 */
class CheckSubscriptionsUseCase @Inject constructor(
    private val repository: SubscriptionRepository,
    private val detectEpisodes: DetectEpisodesUseCase,
    private val aniList: AniListMetadataRepository,
    private val cleanFinishedSubscriptions: CleanFinishedSubscriptionsUseCase,
) {

    suspend operator fun invoke(
        onProgress: (checked: Int, total: Int, animeName: String) -> Unit = { _, _, _ -> },
    ): SubscriptionCheckResult {
        val subscriptions = repository.currentSubscriptions()
        val checks = mutableListOf<SubscriptionCheck>()
        val upToDate = mutableListOf<Subscription>()
        val failures = mutableListOf<SubscriptionFailure>()

        subscriptions.forEachIndexed { index, subscription ->
            onProgress(index, subscriptions.size, subscription.name)
            try {
                val detection = detectEpisodes(subscription.animeUrl)
                val siteCompleted = SubscriptionPolicy.isCompletedStatus(
                    detection.animeDetail?.status,
                )
                val siteTotal = detection.animeDetail?.totalEpisodes
                val availableNumbers = detection.episodes
                    .takeIf { detection.isListPage }
                    .orEmpty()
                    .map { it.number }
                val now = System.currentTimeMillis()
                val hasSiteTotal = SubscriptionPolicy.parseTotalEpisodes(siteTotal) > 0
                val knownFinished = siteCompleted || subscription.seriesFinished
                val knownTotal = hasSiteTotal || subscription.totalEpisodes > 0
                val shouldLookupAniList = when {
                    // A saved id is cheap to refresh, so its airing status stays
                    // current and auto-unsubscribe is not delayed for weeks.
                    subscription.aniListId != null -> !knownFinished &&
                        (subscription.aniListCheckedAt <= 0L ||
                            now - subscription.aniListCheckedAt >= ANI_LIST_ID_REFRESH_MILLIS)
                    // A finished title with a known total needs no further search.
                    knownFinished && knownTotal -> false
                    // Retry entries whose last no-match came from an older matcher
                    // (or from a failed lookup) instead of waiting a whole month.
                    subscription.aniListMatchVersion <
                        AniListTitleMatchPolicy.MATCH_VERSION -> true
                    else -> subscription.aniListCheckedAt <= 0L ||
                        now - subscription.aniListCheckedAt >= ANI_LIST_RECHECK_MILLIS
                }
                val lookup = if (shouldLookupAniList) {
                    try {
                        aniList.findSeason(
                            sourceTitles = listOfNotNull(
                                detection.animeDetail?.title,
                                subscription.name,
                                Names.fromSlug(subscription.slug),
                            ),
                            savedAniListId = subscription.aniListId,
                        )
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }
                val aniListMedia = lookup?.media
                val completed = siteCompleted || aniListMedia?.isFinishedAiring == true
                val resolvedAniListTotal = when {
                    lookup != null -> aniListMedia?.totalEpisodes?.takeIf { it > 0 }
                    subscription.aniListCheckedAt > 0L ->
                        subscription.totalEpisodes.takeIf { it > 0 }
                    else -> null
                }
                val detectedTotal = if (
                    lookup != null || hasSiteTotal || completed || subscription.seriesFinished
                ) {
                    SubscriptionPolicy.detectedTotalEpisodes(
                        siteTotal = siteTotal,
                        aniListTotal = resolvedAniListTotal,
                        seriesFinished = completed || subscription.seriesFinished,
                        availableEpisodeNumbers = availableNumbers,
                    )
                } else {
                    // A failed AniList request should not discard a previously known total.
                    subscription.totalEpisodes
                }
                val checkedAt = if (lookup != null) now else subscription.aniListCheckedAt
                repository.updateDetectedMetadata(
                    slug = subscription.slug,
                    totalEpisodes = detectedTotal,
                    availableEpisodeCount = SubscriptionPolicy.availableEpisodeCount(availableNumbers),
                    seriesFinished = completed,
                    aniListId = aniListMedia?.id,
                    aniListCheckedAt = checkedAt,
                    aniListMatchVersion = if (lookup != null) {
                        AniListTitleMatchPolicy.MATCH_VERSION
                    } else {
                        subscription.aniListMatchVersion
                    },
                    clearAniListId = lookup != null && aniListMedia == null &&
                        subscription.aniListId != null,
                )
                val newEpisodes = detection.episodes
                    .filter { it.number !in subscription.downloadedEpisodes }
                    .distinctBy { it.url }
                    .sortedBy { it.number }
                if (newEpisodes.isEmpty()) {
                    upToDate.add(subscription)
                } else {
                    checks.add(SubscriptionCheck(subscription, newEpisodes))
                }
            } catch (cancellation: CancellationException) {
                // WorkManager stops a worker after its execution window. Swallowing
                // that cancellation keeps checking every remaining anime even though
                // the result can no longer be used.
                throw cancellation
            } catch (network: NetworkUnavailableException) {
                // Every mirror failed because the host cannot be resolved. Stop the
                // whole run instead of spending minutes retrying each subscription.
                throw network
            } catch (verification: NeedsVerificationException) {
                throw verification
            } catch (error: Exception) {
                failures.add(
                    SubscriptionFailure(
                        subscription = subscription,
                        message = error.message ?: "Gagal memeriksa anime ini.",
                    ),
                )
            }
        }
        onProgress(subscriptions.size, subscriptions.size, "")
        // Also runs when Smart Storage is off: a manually emptied folder is
        // just as finished, and periodic checks keep the auto-stop working.
        try {
            cleanFinishedSubscriptions()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.w(error, "Pemeriksaan langganan tamat gagal")
        }
        return SubscriptionCheckResult(
            checks = checks.sortedBy { it.subscription.name.lowercase() },
            upToDate = upToDate,
            failures = failures,
        )
    }
}

private const val ANI_LIST_ID_REFRESH_MILLIS = 6L * 60L * 60L * 1000L
private const val ANI_LIST_RECHECK_MILLIS = 30L * 24L * 60L * 60L * 1000L

/** Display name for a subscription; used by screens and import summaries. */
internal fun Subscription.displayName(): String =
    name.ifBlank { Names.fromSlug(slug.ifBlank { UrlUtils.lastPathSegment(animeUrl) }) }
