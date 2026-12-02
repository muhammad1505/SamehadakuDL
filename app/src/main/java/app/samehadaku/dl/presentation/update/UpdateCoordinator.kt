package app.samehadaku.dl.presentation.update

import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.update.AppRelease
import app.samehadaku.dl.data.update.AppVersion
import app.samehadaku.dl.data.update.UpdateDownloader
import app.samehadaku.dl.data.update.UpdateRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Single owner of the updater state, shared by the daily launch check and the
 * manual "Periksa pembaruan" entry in Tentang, so both feed the same dialog
 * that the activity shows above every screen.
 */
@Singleton
class UpdateCoordinator @Inject constructor(
    private val repository: UpdateRepository,
    private val downloader: UpdateDownloader,
    private val settings: SettingsRepository,
) {

    enum class Phase { IDLE, CHECKING, AVAILABLE, DOWNLOADING, READY, ERROR }

    data class UiState(
        val visible: Boolean = false,
        val phase: Phase = Phase.IDLE,
        val release: AppRelease? = null,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val apkPath: String? = null,
        val message: String? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var launchCheckDone = false

    /** Called once after the splash so the announcement never covers the logo. */
    fun checkForUpdateOnLaunch() {
        if (launchCheckDone) return
        launchCheckDone = true
        scope.launch {
            val now = System.currentTimeMillis()
            if (now < settings.currentUpdateSnoozeUntil()) return@launch
            // The background worker may have announced a version since the last
            // lookup; showing the dialog is exactly what that notification points
            // at, so the daily cooldown does not apply to that announcement.
            val announced = settings.currentUpdateNotifiedVersion()
            val announcedIsNewer = announced != null &&
                AppVersion.isNewer(announced, BuildConfig.VERSION_NAME)
            if (!announcedIsNewer && now - settings.currentUpdateLastCheckAt() < CHECK_INTERVAL_MS) {
                return@launch
            }
            check(manual = false)
        }
    }

    /** Explicit request from the Tentang card; always answers instead of staying quiet. */
    fun checkNow() {
        scope.launch { check(manual = true) }
    }

    fun download() {
        val release = _state.value.release ?: return
        if (_state.value.phase == Phase.DOWNLOADING) return
        scope.launch {
            _state.update {
                it.copy(
                    phase = Phase.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSize,
                    message = null,
                )
            }
            try {
                val file = downloader.download(release) { downloaded, total ->
                    _state.update {
                        it.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                }
                _state.update { it.copy(phase = Phase.READY, apkPath = file.absolutePath) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.w(error, "Update download failed")
                _state.update {
                    it.copy(
                        phase = Phase.ERROR,
                        message = error.message ?: "Unduhan gagal. Coba lagi.",
                    )
                }
            }
        }
    }

    /** "Ingatkan nanti": stop asking for this version until tomorrow. */
    fun remindLater() {
        val release = _state.value.release
        scope.launch {
            if (release != null) {
                settings.snoozeUpdate(
                    version = release.version,
                    until = System.currentTimeMillis() + SNOOZE_MS,
                )
            }
            _state.update { UiState() }
        }
    }

    fun dismiss() {
        if (_state.value.phase == Phase.DOWNLOADING) return
        _state.update { UiState() }
    }

    /** After a failed download the release is still known, so only retry that step. */
    fun retry() {
        val current = _state.value
        if (current.phase == Phase.ERROR && current.release != null) {
            download()
            return
        }
        checkNow()
    }

    private suspend fun check(manual: Boolean) {
        val current = _state.value
        if (current.phase == Phase.DOWNLOADING || current.phase == Phase.CHECKING) return
        _state.update {
            it.copy(visible = manual, phase = Phase.CHECKING, message = null)
        }
        val release = runCatching { repository.latestRelease() }.getOrNull()
        // A failed lookup must not count as today's check; otherwise one offline
        // launch keeps the announcement away for another 24 hours.
        if (release != null) settings.setUpdateLastCheckAt(System.currentTimeMillis())
        when {
            release == null -> _state.update {
                it.copy(
                    visible = manual,
                    phase = Phase.ERROR,
                    message = if (manual) {
                        "Tidak bisa memeriksa pembaruan. Periksa koneksi lalu coba lagi."
                    } else {
                        null
                    },
                )
            }

            !AppVersion.isNewer(release.version, BuildConfig.VERSION_NAME) -> _state.update {
                it.copy(
                    visible = manual,
                    phase = Phase.ERROR,
                    message = if (manual) {
                        "Kamu sudah memakai versi terbaru (${BuildConfig.VERSION_NAME})."
                    } else {
                        null
                    },
                )
            }

            else -> _state.update {
                it.copy(visible = true, phase = Phase.AVAILABLE, release = release)
            }
        }
    }

    private companion object {
        /** One lookup per day is enough for a project that ships a few builds a week. */
        val CHECK_INTERVAL_MS = TimeUnit.HOURS.toMillis(24)

        val SNOOZE_MS = TimeUnit.HOURS.toMillis(24)
    }
}
