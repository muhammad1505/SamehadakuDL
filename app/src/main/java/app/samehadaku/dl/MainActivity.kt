package app.samehadaku.dl

import app.samehadaku.dl.data.anilist.AniListAccount
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.samehadaku.dl.data.autocheck.AutoCheckScheduler
import app.samehadaku.dl.data.download.DownloadQueue
import app.samehadaku.dl.data.download.DownloadService
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.smartstorage.SmartStorageManager
import app.samehadaku.dl.data.smartstorage.SmartStorageScheduler
import app.samehadaku.dl.presentation.about.UpdateChangelogDialog
import app.samehadaku.dl.presentation.about.readReleaseNotes
import app.samehadaku.dl.presentation.components.SaweriaReminderDialog
import app.samehadaku.dl.presentation.components.SupportLinks
import app.samehadaku.dl.presentation.navigation.SamehadakuNavHost
import app.samehadaku.dl.presentation.player.PlayerPip
import app.samehadaku.dl.presentation.splash.SplashScreen
import app.samehadaku.dl.presentation.theme.SamehadakuTheme
import app.samehadaku.dl.presentation.update.UpdateCoordinator
import app.samehadaku.dl.presentation.update.UpdateDialog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var autoCheckScheduler: AutoCheckScheduler

    @Inject
    lateinit var downloadQueue: DownloadQueue

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var smartStorageManager: SmartStorageManager

    @Inject
    lateinit var smartStorageScheduler: SmartStorageScheduler

    @Inject
    lateinit var updateCoordinator: UpdateCoordinator

    @Inject lateinit var aniListAccount: AniListAccount

    private var sharedUrl by mutableStateOf<String?>(null)
    private var pendingRoute by mutableStateOf<String?>(null)
    private var externalVideoUri by mutableStateOf<String?>(null)

    /** Set when the update notification was tapped, so the dialog opens itself. */
    private var pendingUpdateCheck by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAniList(intent)
        sharedUrl = extractSharedUrl(intent)
        pendingRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        externalVideoUri = extractVideoUri(intent)
        pendingUpdateCheck = intent?.getBooleanExtra(EXTRA_CHECK_UPDATE, false) == true
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                downloadQueue.tasks
                    .map { tasks -> tasks.any { task -> task.state.isActive } }
                    .distinctUntilChanged()
                    .collect { hasActive ->
                        if (!hasActive || DownloadService.isRunning()) return@collect
                        runCatching { DownloadService.start(this@MainActivity) }
                            .onFailure { error ->
                                Timber.w(error, "Gagal memulai layanan unduhan")
                            }
                    }
            }
        }
        setContent {
            SamehadakuTheme {
                // WorkManager runs are inexact and OEMs may freeze them; catch up when
                // the app becomes visible so new episodes show up without a manual check.
                var showSplash by rememberSaveable { mutableStateOf(true) }
                val checkScope = rememberCoroutineScope()
                val updateScope = rememberCoroutineScope()
                val storageScope = rememberCoroutineScope()
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    // Downloads are started by the lifecycle collector above once
                    // the activity is resumed and the queue flow has emitted.
                    checkScope.launch {
                        runCatching { autoCheckScheduler.runNowIfDue() }
                    }
                    // A long session can outlive several releases; the coordinator
                    // throttles this to one lookup every few hours.
                    if (!showSplash) updateCoordinator.checkForUpdateOnLaunch()
                    // The external player takes the app to the background. On the
                    // way back, credit that sitting to the pending estimate only;
                    // it never creates a watched marker by itself. A manual
                    // confirmation re-arms the cleanup timer on its own.
                    storageScope.launch {
                        val marked = runCatching {
                            smartStorageManager.evaluatePendingPlayback()
                        }.getOrDefault(0)
                        // Re-arming WorkManager on every resume replaced the unique
                        // timer even when nothing changed. Only a new watched marker
                        // moves the cleanup deadline.
                        if (marked > 0) {
                            runCatching { smartStorageScheduler.sync() }
                        }
                    }
                }
                var showUpdateChangelog by rememberSaveable { mutableStateOf(false) }
                var updateNotes by remember { mutableStateOf(emptyList<app.samehadaku.dl.presentation.about.ReleaseNote>()) }
                var startupChecksDone by rememberSaveable { mutableStateOf(false) }
                var supportReminderChecked by rememberSaveable { mutableStateOf(false) }
                var showSupportReminder by rememberSaveable { mutableStateOf(false) }
                // A share/notification/video hand-off means the user came for
                // something specific; do not cover it with a support prompt.
                val skipSupportReminder = rememberSaveable {
                    sharedUrl != null || externalVideoUri != null || pendingRoute != null
                }
                val updateState by updateCoordinator.state.collectAsStateWithLifecycle()
                LaunchedEffect(showSplash) {
                    if (showSplash) return@LaunchedEffect
                    // Checked once the brand splash is gone, so a new release is
                    // announced over the app instead of covering the logo.
                    if (pendingUpdateCheck) {
                        // Tapped the update notification: answer with the dialog
                        // instead of making the user press "Periksa" again.
                        pendingUpdateCheck = false
                        updateCoordinator.checkNow()
                    } else {
                        updateCoordinator.checkForUpdateOnLaunch()
                    }
                    if (settingsRepository.shouldShowChangelog(BuildConfig.VERSION_NAME)) {
                        updateNotes = withContext(Dispatchers.IO) { readReleaseNotes(this@MainActivity) }
                        showUpdateChangelog = true
                    }
                    startupChecksDone = true
                }
                LaunchedEffect(pendingUpdateCheck) {
                    // Warm start: the update notification arrived while the app
                    // was already running, so the splash effect will not repeat.
                    if (!pendingUpdateCheck || showSplash) return@LaunchedEffect
                    pendingUpdateCheck = false
                    updateCoordinator.checkNow()
                }
                LaunchedEffect(
                    showSplash,
                    startupChecksDone,
                    showUpdateChangelog,
                    updateState.visible,
                    updateState.phase,
                ) {
                    if (showSplash || !startupChecksDone || supportReminderChecked) {
                        return@LaunchedEffect
                    }
                    if (showUpdateChangelog || updateState.visible || skipSupportReminder) {
                        // Another modal is in charge, or this launch came from a
                        // share/notification. Skip once instead of stacking dialogs.
                        supportReminderChecked = true
                        return@LaunchedEffect
                    }
                    // Let the launch update lookup settle; if it is still running,
                    // wait for the next state change instead of popping underneath it.
                    if (updateState.phase == UpdateCoordinator.Phase.CHECKING) {
                        return@LaunchedEffect
                    }
                    delay(1200)
                    if (showUpdateChangelog || updateState.visible) {
                        supportReminderChecked = true
                        return@LaunchedEffect
                    }
                    if (updateState.phase == UpdateCoordinator.Phase.CHECKING) {
                        return@LaunchedEffect
                    }
                    supportReminderChecked = true
                    val now = System.currentTimeMillis()
                    if (settingsRepository.shouldShowSupportReminder(now)) {
                        settingsRepository.markSupportReminderShown(now)
                        showSupportReminder = true
                    }
                }
                Crossfade(
                    targetState = showSplash,
                    // Long enough that the splash backdrop and the home wallpaper
                    // blend instead of swapping. It runs after the splash has
                    // already faded its own content in, so start-up feels no slower.
                    animationSpec = tween(durationMillis = 420),
                    label = "splash-to-app",
                ) { splashVisible ->
                    if (splashVisible) {
                        SplashScreen(
                            onFinished = {
                                showSplash = false
                                requestNotificationPermissionIfNeeded()
                            },
                        )
                    } else {
                        SamehadakuNavHost(
                            sharedUrl = sharedUrl,
                            onSharedUrlConsumed = { sharedUrl = null },
                            pendingRoute = pendingRoute,
                            onPendingRouteConsumed = { pendingRoute = null },
                            externalVideoUri = externalVideoUri,
                            onExternalVideoConsumed = { externalVideoUri = null },
                        )
                    }
                }
                if (showUpdateChangelog) {
                    UpdateChangelogDialog(
                        notes = updateNotes,
                        onDismiss = {
                            showUpdateChangelog = false
                            updateScope.launch {
                                settingsRepository.markChangelogSeen(BuildConfig.VERSION_NAME)
                            }
                        },
                    )
                }
                UpdateDialog(
                    state = updateState,
                    onRemindLater = updateCoordinator::remindLater,
                    onRetry = updateCoordinator::retry,
                    onDismiss = updateCoordinator::dismiss,
                )
                if (showSupportReminder) {
                    SaweriaReminderDialog(
                        onOpenSaweria = {
                            SupportLinks.openSaweria(this@MainActivity)
                            showSupportReminder = false
                        },
                        onDismiss = { showSupportReminder = false },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAniList(intent)
        setIntent(intent)
        sharedUrl = extractSharedUrl(intent)
        pendingRoute = intent.getStringExtra(EXTRA_OPEN_ROUTE)
        externalVideoUri = extractVideoUri(intent)
        pendingUpdateCheck = intent.getBooleanExtra(EXTRA_CHECK_UPDATE, false)
    }

    private fun handleAniList(intent: Intent) {
        val uri = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || uri.scheme != "sakura") return
        // Reopening from Recents replays the old login link; it is not a new attempt.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.data = null
        val message = if (aniListAccount.accept(uri)) "AniList terhubung."
            else "Login AniList gagal atau kedaluwarsa. Coba hubungkan lagi."
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlayerPip.inPip = isInPictureInPictureMode
    }

    /** Extracts the first link from text shared through Android's share sheet. */
    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isBlank()) return null
        val match = Regex("https?://\\S+").find(text)?.value ?: return null
        return match.trimEnd('.', ',', ';', ')', ']', '}')
    }

    /**
     * Video opened from a file manager or another app via "Buka dengan".
     *
     * The read grant is persisted when the sender allows it so playback survives a
     * configuration change; sources that only grant a temporary read still play
     * for this session because the activity keeps the intent grant.
     */
    private fun extractVideoUri(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        if (uri.scheme.isNullOrBlank()) return null
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        return uri.toString()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_PERMISSION_REQUEST,
                )
            }
        }
    }

    companion object {
        /** Route opened when the app is launched from a notification. */
        const val EXTRA_OPEN_ROUTE = "app.samehadaku.dl.extra.OPEN_ROUTE"

        /** Asked by the update notification so the dialog opens on arrival. */
        const val EXTRA_CHECK_UPDATE = "app.samehadaku.dl.extra.CHECK_UPDATE"
        const val ROUTE_SUBSCRIPTIONS = "subscriptions"
        const val ROUTE_CLOUDFLARE = "cloudflare"
        const val ROUTE_QUEUE = "queue"
        const val ROUTE_SMART_STORAGE = "smart-storage"
        const val ROUTE_SETTINGS = "settings"

        private const val NOTIFICATION_PERMISSION_REQUEST = 1001
    }
}
