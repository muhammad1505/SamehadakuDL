package app.samehadaku.dl.data.autocheck

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.samehadaku.dl.data.download.DownloadQueue
import app.samehadaku.dl.data.network.CloudflareSession
import app.samehadaku.dl.data.network.NeedsVerificationException
import app.samehadaku.dl.data.network.NetworkUnavailableException
import app.samehadaku.dl.data.parser.HostSelector
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.QualityPreference
import app.samehadaku.dl.domain.usecase.CheckSubscriptionsUseCase
import app.samehadaku.dl.domain.usecase.EnqueueDownloadsUseCase
import app.samehadaku.dl.domain.usecase.LoadQualityUseCase
import app.samehadaku.dl.domain.usecase.SubscriptionCheckResult
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import timber.log.Timber

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AutoCheckEntryPoint {
    fun checkSubscriptions(): CheckSubscriptionsUseCase
    fun settings(): SettingsRepository
    fun cloudflareSession(): CloudflareSession
    fun notifier(): AutoCheckNotifier
    fun enqueueDownloads(): EnqueueDownloadsUseCase
    fun loadQuality(): LoadQualityUseCase
    fun downloadQueue(): DownloadQueue
}

/**
 * Background worker: checks followed anime for newer episodes, queues them for
 * download using the remembered quality, and posts a notification that opens
 * the download queue. If no quality is known yet, it only notifies and opens
 * Langganan so the user can pick one.
 */
class AutoCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entry = EntryPointAccessors.fromApplication(
            applicationContext,
            AutoCheckEntryPoint::class.java,
        )
        val settings = entry.settings()
        if (!settings.currentAutoCheckEnabled()) return Result.success()

        // Repeated failures park the schedule instead of retrying every 15
        // minutes on a network that keeps dropping. "Cek sekarang" passes
        // [FORCE_KEY] so the user can always ask for an immediate attempt.
        if (!inputData.getBoolean(FORCE_KEY, false) &&
            isAutoCheckDeferred(
                now = System.currentTimeMillis(),
                deferUntil = settings.currentAutoCheckDeferUntil(),
            )
        ) {
            Timber.d("Auto check deferred after repeated failures")
            return Result.success()
        }

        // The periodic worker and the one-off resume/manual worker are separate
        // WorkManager chains, so both can start at once. Let the first one do the
        // real check and make the duplicate leave the timestamp and notifications
        // to it instead of repeating every request.
        if (!AutoCheckGate.tryEnter()) {
            Timber.d("Auto check already running; duplicate request skipped")
            return Result.success()
        }

        // Cloudflare cookies live in DataStore; restore them for a cold process.
        runCatching { entry.cloudflareSession().restore() }

        return try {
            val result = entry.checkSubscriptions().invoke()
            val now = System.currentTimeMillis()
            settings.setLastAutoCheckAt(now)
            // Every followed anime can fail while the run itself completes (dead
            // mirror, 404 page). That is not a success: keeping the failure
            // streak stops the next checks from hammering the same broken host.
            val nothingChecked = result.checks.isEmpty() && result.upToDate.isEmpty()
            if (nothingChecked && result.failures.isNotEmpty()) {
                recordFailure(settings)
                Timber.w("Auto check reached no anime; backing off")
                return Result.success()
            }
            settings.setLastAutoCheckSuccessAt(now)
            // At least one anime answered, so the schedule runs normally again.
            settings.clearAutoCheckFailure()
            if (result.checks.isEmpty()) return Result.success()

            val quality = resolveQuality(entry, result)
            if (quality == null) {
                // No remembered quality yet: let the user choose on Langganan.
                entry.notifier().notifyNewEpisodes(result)
                return Result.success()
            }
            enqueueNewEpisodes(entry, result, quality)
            Result.success()
        } catch (cancellation: CancellationException) {
            // WorkManager stops the worker when its execution window ends or when
            // the request is replaced. This is not a failure and must not be
            // swallowed, otherwise the app logs a misleading "Auto check failed".
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            Timber.d(verification, "Auto check needs Cloudflare verification")
            settings.setLastAutoCheckAt(System.currentTimeMillis())
            entry.notifier().notifyVerificationNeeded()
            Result.success()
        } catch (offline: NetworkUnavailableException) {
            // The site could not be reached at all. Record the attempt so a
            // resume does not enqueue another one, and back off so the periodic
            // worker does not repeat the same timeouts every 15 minutes.
            settings.setLastAutoCheckAt(System.currentTimeMillis())
            recordFailure(settings)
            Timber.w("Auto check skipped: %s", offline.message)
            Result.success()
        } catch (error: Exception) {
            // Per-anime failures are already collected by the use case; this only
            // catches setup errors. Record the attempt and back off instead of
            // retrying aggressively in the background.
            settings.setLastAutoCheckAt(System.currentTimeMillis())
            recordFailure(settings)
            Timber.w(error, "Auto check failed")
            Result.success()
        } finally {
            AutoCheckGate.exit()
        }
    }

    /**
     * Park the next automatic check further away after each failed run: 30
     * minutes after the first failure and up to six hours after several. A
     * success clears both values, so normal scheduling resumes right away.
     */
    private suspend fun recordFailure(settings: SettingsRepository) {
        val now = System.currentTimeMillis()
        val streak = settings.currentAutoCheckFailureStreak() + 1
        val waitMinutes = autoCheckBackoffMinutes(streak)
        settings.recordAutoCheckFailure(now + TimeUnit.MINUTES.toMillis(waitMinutes))
    }

    private suspend fun resolveQuality(
        entry: AutoCheckEntryPoint,
        result: SubscriptionCheckResult,
    ): QualityPreference? {
        val settings = entry.settings()
        settings.currentQualityPreference()?.let { return it }

        val sample = result.checks.firstOrNull()?.newEpisodes?.firstOrNull() ?: return null
        return try {
            val preview = entry.loadQuality().invoke(listOf(sample))
            // Automatic downloads must not take whatever the page lists first (often
            // 360p). Follow the same order as a manual pick without a saved quality.
            val selection = HostSelector.bestAvailable(preview.links, Host.PIXELDRAIN)
                ?: return null
            val host = selection.targets.firstOrNull()?.host ?: return null
            // Not persisted as the quality preference: the background check must not
            // flip the automatic quality setting off behind the user's back.
            QualityPreference(selection.format, selection.resolution, host)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (verification: NeedsVerificationException) {
            throw verification
        } catch (error: Exception) {
            Timber.w(error, "Cannot resolve a quality for auto download")
            null
        }
    }

    private suspend fun enqueueNewEpisodes(
        entry: AutoCheckEntryPoint,
        result: SubscriptionCheckResult,
        quality: QualityPreference,
    ) {
        val enqueue = entry.enqueueDownloads()
        val alreadyQueued = entry.downloadQueue().tasks.value
            .map { task -> task.episodeUrl }
            .toMutableSet()
        var queued = 0
        var skipped = 0

        for (check in result.checks) {
            val fresh = check.newEpisodes.filterNot { episode -> episode.url in alreadyQueued }
            skipped += check.newEpisodes.size - fresh.size
            if (fresh.isEmpty()) continue
            try {
                queued += enqueue(
                    episodes = fresh,
                    animeSlug = check.subscription.slug,
                    format = quality.format,
                    resolution = quality.resolution,
                    preferredHost = quality.host,
                ).queued
                alreadyQueued += fresh.map { episode -> episode.url }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (verification: NeedsVerificationException) {
                // The preflight hit Cloudflare; the caller turns this into a notification.
                throw verification
            } catch (error: Exception) {
                Timber.w(error, "Failed to queue %s for download", check.subscription.name)
            }
        }

        if (queued > 0) {
            entry.notifier().notifyDownloadsQueued(result, queued, skipped, quality)
        }
    }

    companion object {
        /** Set by the "Cek sekarang" button so the backoff is ignored once. */
        const val FORCE_KEY = "force"
    }
}
