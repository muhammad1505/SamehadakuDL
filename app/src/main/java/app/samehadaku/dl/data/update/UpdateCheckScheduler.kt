package app.samehadaku.dl.data.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Registers the recurring release lookup. WorkManager owns the schedule so it
 * survives reboots, app updates and OEM freezing, and the notification reaches
 * the user even when the app has not been opened for days.
 *
 * The interval is six hours rather than a day: WorkManager batches and defers
 * periodic work, so a daily request could silently turn into a check every two
 * or three days, and a release then went unnoticed until the next manual check.
 * The lookup is one small GitHub request, so a shorter window is cheap.
 *
 * There is deliberately no additional one-off run here: while the app is in the
 * foreground the launch dialog already announces a new release.
 */
@Singleton
class UpdateCheckScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    private val networkConstraints: Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Idempotent: registers the recurring work once and leaves it alone afterwards. */
    suspend fun sync() {
        val alreadyScheduled = runCatching {
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK).first().any { info ->
                !info.state.isFinished && INTERVAL_TAG in info.tags
            }
        }.getOrDefault(false)
        if (alreadyScheduled) return

        // Replaces the older daily request that installs from 2.7.31 still carry;
        // KEEP would have kept its 24-hour window forever.
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            PeriodicWorkRequestBuilder<UpdateCheckWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .addTag(TAG)
                .addTag(INTERVAL_TAG)
                .build(),
        )
        Timber.d("Update check scheduled every %d hours", INTERVAL_HOURS)
    }

    private companion object {
        const val PERIODIC_WORK = "app_update_check"
        const val TAG = "app-update"
        const val INTERVAL_HOURS = 6L
        val INTERVAL_TAG = "app-update-${INTERVAL_HOURS}h"
    }
}
