package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.core.SubscriptionPolicy
import app.samehadaku.dl.data.download.StorageWriter
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import javax.inject.Inject
import timber.log.Timber

/** Names of the anime that were stopped by the automatic unsubscribe pass. */
data class FinishedSubscriptionsResult(
    val stopped: List<String> = emptyList(),
    val disabled: Boolean = false,
)

/**
 * Stops following an anime that is completely done and already cleaned up.
 *
 * A completed status and episode total can come from the anime page or from a
 * manual correction. Once every episode is recorded as downloaded and no episode
 * file is left in the folder, Smart Storage has already removed watched episodes.
 * The subscription is kept if the storage scan fails, because an unreadable folder
 * must never look like an empty one.
 * Files and history are never touched here.
 */
class CleanFinishedSubscriptionsUseCase @Inject constructor(
    private val subscriptions: SubscriptionRepository,
    private val settings: SettingsRepository,
    private val storage: StorageWriter,
) {

    suspend operator fun invoke(): FinishedSubscriptionsResult {
        val enabled = runCatching { settings.currentAutoUnsubscribeFinished() }.getOrDefault(true)
        if (!enabled) return FinishedSubscriptionsResult(disabled = true)

        val candidates = subscriptions.currentSubscriptions().filter { subscription ->
            subscription.seriesFinished && subscription.totalEpisodes > 0 &&
                SubscriptionPolicy.hasAllEpisodes(
                    subscription.totalEpisodes,
                    subscription.downloadedEpisodes,
                )
        }
        if (candidates.isEmpty()) return FinishedSubscriptionsResult()

        val collections = runCatching { storage.scanCollections() }
            .onFailure { Timber.w(it, "Pemeriksaan langganan tamat gagal memindai folder") }
            .getOrNull()
            ?: return FinishedSubscriptionsResult()
        val remainingFiles = collections
            .groupBy { folder -> SmartStoragePolicy.normalizeFolder(folder.name) }
            .mapValues { (_, folders) -> folders.sumOf { folder -> folder.files.size } }

        val stopped = mutableListOf<String>()
        for (subscription in candidates) {
            val files = remainingFiles[SmartStoragePolicy.normalizeFolder(subscription.slug)] ?: 0
            if (!SubscriptionPolicy.isFinished(subscription.totalEpisodes, subscription.lastEpisode, files)) {
                continue
            }
            runCatching { subscriptions.remove(subscription.slug) }
                .onSuccess {
                    stopped += subscription.displayName()
                    Timber.i(
                        "Langganan %s berhenti otomatis: semua %d episode sudah diunduh dan dibersihkan",
                        subscription.name,
                        subscription.totalEpisodes,
                    )
                }
                .onFailure { Timber.w(it, "Gagal menghentikan langganan %s", subscription.name) }
        }
        return FinishedSubscriptionsResult(stopped = stopped)
    }
}
