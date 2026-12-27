package app.samehadaku.dl

import android.app.Application
import android.os.Build
import android.webkit.WebView
import app.samehadaku.dl.core.AppLog
import app.samehadaku.dl.data.autocheck.AutoCheckScheduler
import app.samehadaku.dl.data.network.CloudflareSession
import app.samehadaku.dl.data.smartstorage.SmartStorageScheduler
import app.samehadaku.dl.data.update.UpdateCheckScheduler
import app.samehadaku.dl.domain.usecase.AutoRetryFailedUseCase
import app.samehadaku.dl.presentation.player.DoNotDisturb
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltAndroidApp
class SamehadakuApp : Application() {

    @Inject
    lateinit var cloudflareSession: CloudflareSession

    @Inject
    lateinit var autoCheckScheduler: AutoCheckScheduler

    @Inject
    lateinit var autoRetryFailed: AutoRetryFailedUseCase

    @Inject
    lateinit var smartStorageScheduler: SmartStorageScheduler

    @Inject
    lateinit var updateCheckScheduler: UpdateCheckScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        AppLog.installCrashHandler()
        Timber.plant(AppLog.Tree())
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
            WebView.setWebContentsDebuggingEnabled(true)
        }
        // A crash during a movie must not leave the phone in priority-only mode.
        runCatching { DoNotDisturb.restoreIfNeeded(this) }
        appScope.launch {
            runCatching { cloudflareSession.restore() }
            // Failed links are often re-uploaded later; retry them on every app start.
            runCatching { autoRetryFailed() }
            // Re-register the periodic check after reboots, updates or a settings change.
            runCatching { autoCheckScheduler.sync() }
            // Smart Storage cleanup is separate from the network check: it only
            // touches files the user opted in to remove.
            runCatching { smartStorageScheduler.sync() }
            // A release published while the app is closed is announced by a
            // notification instead of waiting for the next manual launch.
            runCatching { updateCheckScheduler.sync() }
            // Downloads interrupted by an Android kill come back as queued; the
            // foreground service is started from MainActivity once the activity is
            // visible (Android 15+ rejects background dataSync starts) or from the
            // boot receiver/notification flow.
            // The due check runs from MainActivity's ON_RESUME. Doing it here as
            // well made a cold start enqueue the same check twice.
        }
    }
}
