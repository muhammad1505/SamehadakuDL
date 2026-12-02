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
 * Registers the daily release lookup. WorkManager owns the schedule so it
 * survives reboots, app updates and OEM freezing, and the notification reaches
 * the user even when the app has not been opened for days.
 *
 * There is deliberately no extra one-off run here: while the app is in the
 * foreground the launch dialog already announces a new release, so a startup
 * check would only duplicate it.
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

    /** Idempotent: registers the daily work once and leaves it alone afterwards. */
    suspend fun sync() {
        val alreadyScheduled = runCatching {
            workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK).first()
                .any { info -> !info.state.isFinished }
        }.getOrDefault(false)
        if (alreadyScheduled) return

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateCheckWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .addTag(TAG)
                .build(),
        )
        Timber.d("Update check scheduled every %d hours", INTERVAL_HOURS)
    }

    private companion object {
        const val PERIODIC_WORK = "app_update_check"
        const val TAG = "app-update"
        const val INTERVAL_HOURS = 24L
    }
}
