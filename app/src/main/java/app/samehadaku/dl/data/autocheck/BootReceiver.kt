package app.samehadaku.dl.data.autocheck

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.samehadaku.dl.data.download.DownloadQueue
import app.samehadaku.dl.data.download.DownloadService
import app.samehadaku.dl.data.smartstorage.SmartStorageScheduler
import app.samehadaku.dl.data.update.UpdateCheckScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Restores background work after the device reboots or the app is updated.
 *
 * WorkManager normally re-schedules its own jobs, but several OEM ROMs clear
 * background work on reboot or replace the app's jobs during an update (manual
 * APK install included). This receiver re-registers the periodic check, Smart
 * Storage cleanup and release check, runs a check that is already due, and
 * resumes downloads that were still running when the process was killed.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var autoCheckScheduler: AutoCheckScheduler

    @Inject
    lateinit var smartStorageScheduler: SmartStorageScheduler

    @Inject
    lateinit var updateCheckScheduler: UpdateCheckScheduler

    @Inject
    lateinit var downloadQueue: DownloadQueue

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                Timber.i("Pemulihan latar belakang setelah %s", action)
                runCatching { autoCheckScheduler.sync() }
                runCatching { smartStorageScheduler.sync() }
                runCatching { updateCheckScheduler.sync() }
                runCatching { autoCheckScheduler.runNowIfDue() }
                val pendingDownloads = runCatching { downloadQueue.restoredTasks() }
                    .getOrDefault(emptyList())
                    .any { task -> task.state.isActive }
                if (pendingDownloads) {
                    runCatching { DownloadService.start(appContext) }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        )
    }
}
