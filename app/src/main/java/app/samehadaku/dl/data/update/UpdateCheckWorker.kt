package app.samehadaku.dl.data.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.data.settings.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import timber.log.Timber

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UpdateCheckEntryPoint {
    // Method names must differ from the other worker entry points; Hilt merges
    // them into one generated component and rejects duplicate getter names.
    fun updateRepository(): UpdateRepository
    fun updateSettings(): SettingsRepository
    fun updateNotifier(): UpdateNotifier
}

/**
 * Daily background lookup of the newest GitHub release.
 *
 * The launch check in [app.samehadaku.dl.presentation.update.UpdateCoordinator]
 * only runs while the app is open, so a release published days ago stayed
 * invisible until the next launch. This worker posts a notification instead, at
 * most once per version, and stays quiet while the user asked to be reminded
 * later.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entry = EntryPointAccessors.fromApplication(
            applicationContext,
            UpdateCheckEntryPoint::class.java,
        )
        val settings = entry.updateSettings()
        val now = System.currentTimeMillis()
        // "Ingatkan nanti" parks both the dialog and this notification.
        if (now < settings.currentUpdateSnoozeUntil()) return Result.success()

        val release = try {
            entry.updateRepository().latestRelease()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.w(error, "Update check failed")
            null
        } ?: return Result.success()

        // Only a completed lookup advances the clock, so a failed one retries on
        // the next window instead of going quiet for a whole day.
        settings.setUpdateLastCheckAt(now)

        if (!AppVersion.isNewer(release.version, BuildConfig.VERSION_NAME)) {
            return Result.success()
        }
        // Already announced by an earlier notification, or already shown in the
        // in-app dialog while the user had the app open.
        if (settings.currentUpdateNotifiedVersion() == release.version ||
            settings.currentUpdateShownVersion() == release.version
        ) {
            return Result.success()
        }
        settings.setUpdateNotifiedVersion(release.version)
        entry.updateNotifier().notifyUpdateAvailable(release)
        Timber.d("Update available: %s", release.version)
        return Result.success()
    }
}
