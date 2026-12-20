package app.samehadaku.dl.presentation.update

import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.update.AppRelease
import app.samehadaku.dl.data.update.AppVersion
import app.samehadaku.dl.data.update.UpdateCheckPolicy
import app.samehadaku.dl.data.update.UpdateRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Single owner of the updater state, shared by the daily launch check and the
 * manual "Periksa pembaruan" entry in Tentang, so both feed the same dialog
 * that the activity shows above every screen.
 */
@Singleton
class UpdateCoordinator @Inject constructor(
    private val repository: UpdateRepository,
    private val settings: SettingsRepository,
) {

    enum class Phase { IDLE, CHECKING, AVAILABLE, ERROR }

    data class UiState(
        val visible: Boolean = false,
        val phase: Phase = Phase.IDLE,
        val release: AppRelease? = null,
        val message: String? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /**
     * Called after the splash and every time the app returns to the foreground.
     *
     * The lookup itself is now cheap and only throttled for a few hours: the old
     * one-a-day cooldown meant a release published after the last lookup stayed
     * invisible until the user pressed "Periksa" by hand. What is deduplicated is
     * the announcement, not the network call, so the dialog still appears once per
     * version until the user acts on it.
     */
    fun checkForUpdateOnLaunch() {
        scope.launch {
            val now = System.currentTimeMillis()
            if (now < settings.currentUpdateSnoozeUntil()) return@launch
            val lastSuccess = settings.currentUpdateLastCheckAt()
            val lastFailure = settings.currentUpdateLastFailureAt()
            if (!UpdateCheckPolicy.shouldLookup(now, lastSuccess, lastFailure)) return@launch
            check(manual = false)
        }
    }

    /** Explicit request from the Tentang card; always answers instead of staying quiet. */
    fun checkNow() {
        scope.launch { check(manual = true) }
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
                // Allow the dialog to come back once the snooze expires.
                settings.clearUpdateShownVersion()
            }
            _state.update { UiState() }
        }
    }

    fun dismiss() {
        _state.update { UiState() }
    }

    fun retry() = checkNow()

    private suspend fun check(manual: Boolean) {
        val current = _state.value
        if (current.phase == Phase.CHECKING) return
        // Do not close a sheet the user is still reading when a quiet lookup runs.
        if (!manual && current.visible) return
        _state.update {
            it.copy(visible = manual, phase = Phase.CHECKING, message = null)
        }
        val release = runCatching { repository.latestRelease() }.getOrNull()
        val checkedAt = System.currentTimeMillis()
        // Failed lookups get their own short cooldown instead of counting as a
        // successful check, so an offline launch does not retry on every resume
        // while a quick retry still happens after the connection returns.
        if (release != null) {
            settings.setUpdateLastCheckAt(checkedAt)
        } else {
            settings.setUpdateLastFailureAt(checkedAt)
        }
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
                    // A silent "nothing new" is not an error; showing the settings
                    // card in red after every automatic lookup confused the state.
                    phase = if (manual) Phase.ERROR else Phase.IDLE,
                    message = if (manual) {
                        "Kamu sudah memakai versi terbaru (${BuildConfig.VERSION_NAME})."
                    } else {
                        null
                    },
                    release = null,
                )
            }

            // Already shown once and not acted on; quiet lookups stay quiet.
            !manual && settings.currentUpdateShownVersion() == release.version ->
                _state.update { UiState() }

            else -> {
                if (!manual) settings.setUpdateShownVersion(release.version)
                _state.update {
                    it.copy(visible = true, phase = Phase.AVAILABLE, release = release)
                }
            }
        }
    }

    private companion object {
        val SNOOZE_MS = TimeUnit.HOURS.toMillis(24)
    }
}
