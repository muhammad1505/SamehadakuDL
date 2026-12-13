package app.samehadaku.dl.data.smartstorage

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.samehadaku.dl.core.SmartStoragePolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Registers the Smart Storage cleanup.
 *
 * The daily periodic run stays as a safety net, but it is far too coarse for a
 * short grace period: with a one-hour grace a file would wait up to a day. So
 * every call to [sync] also arms a one-off run exactly at the earliest grace
 * deadline of the watched episodes, and re-arms it whenever a marker is added,
 * removed, or the grace period changes. WorkManager owns both jobs, so they
 * survive reboots and app updates.
 */
@Singleton
class SmartStorageScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: SmartStorageRepository,
) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    /**
     * Matches the schedule to the saved setting: cancels everything when the
     * feature is off, otherwise keeps the daily pass and the exact deadline
     * timer in place.
     */
    suspend fun sync() {
        val settings = runCatching { repository.currentSettings() }.getOrNull()
        if (settings?.enabled != true) {
            workManager.cancelUniqueWork(PERIODIC_WORK)
            workManager.cancelUniqueWork(NOW_WORK)
            return
        }
        schedulePeriodic()
        scheduleEarliestDue(settings.graceMinutes, fromWorker = false)
    }

    /**
     * Called by a cleanup pass right after it finished, so the timer moves on to
     * the next deadline. The request is appended instead of replacing the unique
     * work because the work calling this is the one currently running.
     */
    suspend fun armNext() {
        val settings = runCatching { repository.currentSettings() }.getOrNull()
        if (settings?.enabled != true) return
        scheduleEarliestDue(settings.graceMinutes, fromWorker = true)
    }

    /** Adds or keeps the daily cleanup that also handles the storage cap. */
    private suspend fun schedulePeriodic() {
        val alreadyScheduled = runCatching {
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK)
                .first()
                .any { info -> !info.state.isFinished }
        }.getOrDefault(false)
        if (alreadyScheduled) return

        val request = PeriodicWorkRequestBuilder<SmartStorageWorker>(
            CLEANUP_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setConstraints(Constraints.NONE)
            .addTag(TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
        Timber.d("Smart Storage cleanup scheduled every %d hours", CLEANUP_INTERVAL_HOURS)
    }

    /**
     * Enqueues the next cleanup for the first grace deadline. Episodes without a
     * recorded size are never deleted automatically, so they are ignored here
     * instead of re-arming a run that cannot make progress. When something is
     * already due, the run happens right away but no more often than
     * [MIN_RUN_GAP_MINUTES], so a file the storage provider refuses to delete
     * cannot spin the worker.
     */
    private suspend fun scheduleEarliestDue(graceMinutes: Int, fromWorker: Boolean) {
        val watched = runCatching { repository.currentWatched() }.getOrDefault(emptyList())
            .filter { entry -> SmartStoragePolicy.hasUsableSize(entry.size) }
        if (watched.isEmpty()) {
            workManager.cancelUniqueWork(NOW_WORK)
            return
        }

        // A cleanup that is already running must not be replaced, or it would be
        // cancelled halfway through. It re-arms the timer itself when it ends.
        val running = runCatching {
            workManager.getWorkInfosForUniqueWorkFlow(NOW_WORK)
                .first()
                .any { info -> info.state == WorkInfo.State.RUNNING }
        }.getOrDefault(false)
        if (running && !fromWorker) return

        val now = System.currentTimeMillis()
        val earliestDue = watched.minOf { entry ->
            SmartStoragePolicy.dueAt(entry.watchedAt, graceMinutes)
        }
        val lastCleanupAt = runCatching { repository.currentLastCleanupAt() }.getOrDefault(0L)
        val earliestAllowed = if (lastCleanupAt > 0L) {
            lastCleanupAt + TimeUnit.MINUTES.toMillis(MIN_RUN_GAP_MINUTES)
        } else {
            0L
        }
        val target = maxOf(earliestDue, earliestAllowed)
        val delay = (target - now).coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<SmartStorageWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .addTag(NOW_TAG)
            .build()
        // Only a pass that is running right now (this worker) needs the request
        // appended; anything else can simply be replaced.
        val policy = if (running) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(NOW_WORK, policy, request)
        Timber.d(
            "Smart Storage cleanup armed in %d minute(s) for %d watched episode(s)",
            TimeUnit.MILLISECONDS.toMinutes(delay),
            watched.size,
        )
    }

    companion object {
        const val PERIODIC_WORK = "smart_storage_cleanup"
        const val NOW_WORK = "smart_storage_cleanup_now"
        private const val TAG = "smart-storage"
        private const val NOW_TAG = "smart-storage-now"
        private const val CLEANUP_INTERVAL_HOURS = 24L

        /** Lowest gap between two cleanups when episodes are already past their grace. */
        private const val MIN_RUN_GAP_MINUTES = 15L
    }
}
