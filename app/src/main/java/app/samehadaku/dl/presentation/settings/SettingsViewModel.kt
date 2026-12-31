package app.samehadaku.dl.presentation.settings

import app.samehadaku.dl.data.backup.WeeklyBackup
import app.samehadaku.dl.data.anilist.AniListAccount
import app.samehadaku.dl.data.download.DownloadRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.data.autocheck.AutoCheckScheduler
import app.samehadaku.dl.data.backup.BackupRepository
import app.samehadaku.dl.data.backup.RestoreSummary
import app.samehadaku.dl.data.repository.AnimeCoverRepository
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.smartstorage.SmartStorageManager
import app.samehadaku.dl.data.smartstorage.SmartStorageScheduler
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.QualityPreference
import app.samehadaku.dl.domain.model.VideoFormat
import app.samehadaku.dl.domain.usecase.CleanWatchedFilesUseCase
import app.samehadaku.dl.domain.usecase.SmartStorageCleanupResult
import app.samehadaku.dl.presentation.update.UpdateCoordinator
import app.samehadaku.dl.presentation.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val treeUri: String? = null,
    val concurrency: Int = 1,
    val qualityDowngrade: Boolean = true,
    val quality: QualityPreference? = null,
    val autoCheckEnabled: Boolean = true,
    val autoCheckIntervalMinutes: Int = 60,
    val failedRetryEnabled: Boolean = true,
    val historyAutoClearDays: Int = 0,
    val downloadRule: DownloadRule = DownloadRule.ANY,
    val historyClearOnDone: Boolean = false,
    val autoUnsubscribeFinished: Boolean = true,
    val turboDownloads: Boolean = true,
    val lastAutoCheckAt: Long = 0L,
    val lastAutoCheckSuccessAt: Long = 0L,
    val smartStorageEnabled: Boolean = false,
    val smartStorageGraceMinutes: Int = SmartStoragePolicy.defaultGraceMinutes,
    val smartStorageLimitGb: Int = 0,
    val smartWatchedCount: Int = 0,
    val smartWatchedBytes: Long = 0L,
    val smartDeletedCount: Int = 0,
    val smartReclaimedBytes: Long = 0L,
    val smartLastCleanupAt: Long = 0L,
    val smartCleaning: Boolean = false,
    val posterCacheBytes: Long = 0L,
    val posterCacheCount: Int = 0,
    val posterCacheClearing: Boolean = false,
    val loading: Boolean = true,
    val message: String? = null,
)

sealed interface SettingsEvent {
    data class BackupReady(val json: String) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val autoCheckScheduler: AutoCheckScheduler,
    private val smartStorage: SmartStorageManager,
    private val cleanWatchedFiles: CleanWatchedFilesUseCase,
    private val smartStorageScheduler: SmartStorageScheduler,
    private val covers: AnimeCoverRepository,
    private val updates: UpdateCoordinator,
    val weeklyBackup: WeeklyBackup,
    val aniListAccount: AniListAccount,
    private val backup: BackupRepository,
) : ViewModel() {

    /** Shared with the launch check so the same dialog answers either request. */
    val updateState: StateFlow<UpdateCoordinator.UiState> = updates.state

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            settings.qualityPreference.collect { preference ->
                _state.update { it.copy(quality = preference) }
            }
        }
        viewModelScope.launch {
            combine(
                combine(
                    settings.downloadTreeUri,
                    settings.concurrency,
                    settings.qualityDowngrade,
                    settings.autoCheckEnabled,
                    settings.autoCheckIntervalMinutes,
                ) { treeUri, concurrency, downgrade, autoEnabled, autoMinutes ->
                    SettingsValues(treeUri, concurrency, downgrade, autoEnabled, autoMinutes)
                },
                settings.failedRetryEnabled,
                settings.lastAutoCheckAt,
                settings.lastAutoCheckSuccessAt,
            ) { values, retryEnabled, lastCheck, lastSuccess ->
                SettingsCheckValues(values, retryEnabled, lastCheck, lastSuccess)
            }.collect { (values, retryEnabled, lastCheck, lastSuccess) ->
                _state.update {
                    it.copy(
                        treeUri = values.treeUri,
                        concurrency = values.concurrency,
                        qualityDowngrade = values.downgrade,
                        autoCheckEnabled = values.autoEnabled,
                        autoCheckIntervalMinutes = values.autoMinutes,
                        failedRetryEnabled = retryEnabled,
                        lastAutoCheckAt = lastCheck,
                        lastAutoCheckSuccessAt = lastSuccess,
                        loading = false,
                    )
                }
            }
        }
        viewModelScope.launch {
            settings.downloadRule.collect { rule ->
                _state.update { it.copy(downloadRule = rule) }
            }
        }
        viewModelScope.launch {
            settings.historyAutoClearDays.collect { days ->
                _state.update { it.copy(historyAutoClearDays = days) }
            }
        }
        viewModelScope.launch {
            settings.historyClearOnDone.collect { enabled ->
                _state.update { it.copy(historyClearOnDone = enabled) }
            }
        }
        viewModelScope.launch {
            settings.autoUnsubscribeFinished.collect { enabled ->
                _state.update { it.copy(autoUnsubscribeFinished = enabled) }
            }
        }
        viewModelScope.launch {
            settings.turboDownloads.collect { enabled ->
                _state.update { it.copy(turboDownloads = enabled) }
            }
        }
        viewModelScope.launch {
            combine(
                smartStorage.settings,
                smartStorage.stats,
            ) { smart, stats -> smart to stats }
                .collect { (smart, stats) ->
                    _state.update {
                        it.copy(
                            smartStorageEnabled = smart.enabled,
                            smartStorageGraceMinutes = smart.graceMinutes,
                            smartStorageLimitGb = smart.maxStorageGb,
                            smartWatchedCount = stats.watchedCount,
                            smartWatchedBytes = stats.watchedBytes,
                            smartDeletedCount = stats.deletedCount,
                            smartReclaimedBytes = stats.reclaimedBytes,
                            smartLastCleanupAt = stats.lastCleanupAt,
                        )
                    }
                }
        }
        refreshPosterCache()
    }

    /** Reads the poster cache size off the main thread; the settings row shows it. */
    fun refreshPosterCache() {
        viewModelScope.launch {
            val bytes = runCatching { covers.diskCacheSize() }.getOrDefault(0L)
            val count = runCatching { covers.diskCacheCount() }.getOrDefault(0)
            _state.update {
                it.copy(posterCacheBytes = bytes, posterCacheCount = count)
            }
        }
    }

    fun clearPosterCache() {
        if (_state.value.posterCacheClearing) return
        viewModelScope.launch {
            _state.update { it.copy(posterCacheClearing = true) }
            runCatching { covers.clearCache() }
            val bytes = runCatching { covers.diskCacheSize() }.getOrDefault(0L)
            val count = runCatching { covers.diskCacheCount() }.getOrDefault(0)
            _state.update {
                it.copy(
                    posterCacheBytes = bytes,
                    posterCacheCount = count,
                    posterCacheClearing = false,
                    message = "Cache poster dibersihkan; poster diunduh lagi saat dibutuhkan.",
                )
            }
        }
    }

    fun setFolder(uri: String) {
        viewModelScope.launch {
            runCatching { settings.setDownloadTreeUri(uri) }
                .onSuccess {
                    _state.update { it.copy(message = "Folder tujuan disimpan.") }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(message = "Gagal menyimpan folder: ${error.message}")
                    }
                }
        }
    }

    fun clearFolder() {
        viewModelScope.launch {
            runCatching { settings.setDownloadTreeUri(null) }
                .onSuccess {
                    _state.update {
                        it.copy(message = "Folder default digunakan (Download/SaKura).")
                    }
                }
        }
    }

    fun setConcurrency(value: Int) {
        viewModelScope.launch {
            settings.setConcurrency(value)
        }
    }

    fun setQualityDowngrade(enabled: Boolean) {
        viewModelScope.launch {
            settings.setQualityDowngrade(enabled)
        }
    }

    fun setQualityFormat(format: VideoFormat) {
        updateQuality { it.copy(format = format) }
    }

    fun setQualityResolution(resolution: String) {
        updateQuality { it.copy(resolution = resolution) }
    }

    fun setQualityHost(host: Host) {
        updateQuality { it.copy(host = host) }
    }

    fun clearQualityPreference() {
        viewModelScope.launch {
            settings.clearQualityPreference()
            _state.update { it.copy(message = "Kualitas unduhan kembali otomatis.") }
        }
    }

    /** Switches from automatic to manual quality, seeding a sensible starting point. */
    fun useManualQuality() {
        if (_state.value.quality != null) return
        viewModelScope.launch {
            runCatching {
                settings.saveQualityPreference(
                    DEFAULT_QUALITY.format,
                    DEFAULT_QUALITY.resolution,
                    DEFAULT_QUALITY.host,
                )
            }.onSuccess {
                _state.update {
                    it.copy(message = "Kualitas manual aktif. Pilih format, resolusi, dan server.")
                }
            }
        }
    }

    private fun updateQuality(transform: (QualityPreference) -> QualityPreference) {
        viewModelScope.launch {
            val updated = transform(_state.value.quality ?: DEFAULT_QUALITY)
            runCatching {
                settings.saveQualityPreference(updated.format, updated.resolution, updated.host)
            }.onSuccess {
                _state.update {
                    it.copy(
                        quality = updated,
                        message = "Kualitas unduhan: ${updated.format.label} • " +
                            "${updated.resolution} • ${updated.host.label}.",
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(message = "Gagal menyimpan kualitas: ${error.message}")
                }
            }
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setAutoCheckEnabled(enabled)
            runCatching { autoCheckScheduler.sync() }
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Cek episode baru otomatis diaktifkan."
                    } else {
                        "Cek episode baru otomatis dimatikan."
                    },
                )
            }
        }
    }

    fun setAutoCheckInterval(minutes: Int) {
        viewModelScope.launch {
            settings.setAutoCheckIntervalMinutes(minutes)
            runCatching { autoCheckScheduler.sync() }
            _state.update {
                it.copy(message = "Cek otomatis dijadwalkan setiap ${intervalLabel(minutes)}.")
            }
        }
    }

    fun setFailedRetryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setFailedRetryEnabled(enabled)
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Percobaan ulang otomatis diaktifkan."
                    } else {
                        "Percobaan ulang otomatis dimatikan."
                    },
                )
            }
        }
    }

    fun setTurboDownloads(enabled: Boolean) {
        viewModelScope.launch {
            settings.setTurboDownloads(enabled)
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Unduhan turbo aktif: file besar diunduh lewat beberapa koneksi."
                    } else {
                        "Unduhan turbo dimatikan: setiap file memakai satu koneksi."
                    },
                )
            }
        }
    }

    fun setDownloadRule(rule: DownloadRule) {
        viewModelScope.launch { settings.setDownloadRule(rule) }
    }

    fun setHistoryAutoClearDays(days: Int) {
        viewModelScope.launch {
            settings.setHistoryAutoClearDays(days)
            _state.update {
                it.copy(
                    message = if (days <= 0) {
                        "Auto clear riwayat unduhan dimatikan."
                    } else {
                        "Riwayat unduhan lebih lama dari $days hari dibersihkan otomatis " +
                            "saat aplikasi dibuka. File unduhan tetap tersimpan."
                    },
                )
            }
        }
    }

    fun setHistoryClearOnDone(enabled: Boolean) {
        viewModelScope.launch {
            settings.setHistoryClearOnDone(enabled)
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Baris riwayat dihapus otomatis setelah unduhan selesai. " +
                            "File unduhan tetap tersimpan."
                    } else {
                        "Riwayat unduhan selesai tetap tampil di daftar."
                    },
                )
            }
        }
    }

    fun setAutoUnsubscribeFinished(enabled: Boolean) {
        viewModelScope.launch {
            settings.setAutoUnsubscribeFinished(enabled)
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Anime yang sudah tamat berhenti diikuti otomatis setelah " +
                            "episodenya dibersihkan."
                    } else {
                        "Langganan anime tamat tetap tersimpan sampai dihentikan manual."
                    },
                )
            }
        }
    }

    fun setSmartStorageEnabled(enabled: Boolean) {
        viewModelScope.launch {
            smartStorage.setEnabled(enabled)
            // Enabling also arms the cleanup for episodes that are already past
            // their grace period, so it runs right away.
            runCatching { smartStorageScheduler.sync() }
            _state.update {
                it.copy(
                    message = if (enabled) {
                        "Smart Storage diaktifkan. Pembersihan otomatis menghapus episode " +
                            "tonton setelah ${SmartStoragePolicy.graceLabel(it.smartStorageGraceMinutes)}; " +
                            "tombol manual menghapus sekarang."
                    } else {
                        "Smart Storage dimatikan. Tidak ada file yang dihapus otomatis."
                    },
                )
            }
        }
    }

    fun setSmartStorageGraceMinutes(minutes: Int) {
        viewModelScope.launch {
            smartStorage.setGraceMinutes(minutes)
            // A shorter grace can make an episode due immediately, and a longer one
            // moves its deadline.
            runCatching { smartStorageScheduler.sync() }
            _state.update {
                it.copy(
                    message = "Masa tenggang pembersihan otomatis: " +
                        "${SmartStoragePolicy.graceLabel(minutes)}.",
                )
            }
        }
    }

    fun setSmartStorageLimitGb(gigabytes: Int) {
        viewModelScope.launch {
            smartStorage.setMaxStorageGb(gigabytes)
            runCatching { smartStorageScheduler.sync() }
            _state.update {
                it.copy(
                    message = if (gigabytes <= 0) {
                        "Batas penyimpanan Smart Storage dimatikan."
                    } else {
                        "Batas penyimpanan Smart Storage: $gigabytes GB. Episode tonton " +
                            "tertua dihapus lebih awal bila totalnya melebihi batas."
                    },
                )
            }
        }
    }

    fun cleanWatchedNow() {
        if (!_state.value.smartStorageEnabled || _state.value.smartCleaning) return
        viewModelScope.launch {
            _state.update { it.copy(smartCleaning = true) }
            // The button is an explicit user action, so it must not be blocked by
            // the grace period that only applies to automatic background cleanup.
            val result = runCatching { cleanWatchedFiles(ignoreGrace = true) }
            // Deleted markers change the next deadline; keep the timer honest.
            runCatching { smartStorageScheduler.sync() }
            _state.update { current ->
                current.copy(
                    smartCleaning = false,
                    message = result.fold(
                        onSuccess = ::cleanupMessage,
                        onFailure = { error ->
                            "Gagal membersihkan Smart Storage: ${error.message}"
                        },
                    ),
                )
            }
        }
    }

    /** Manual app-update check from Pengaturan; the announcement dialog answers it. */
    fun checkForUpdate() {
        updates.checkNow()
    }

    /** Builds the full backup JSON; the screen asks for a file location next. */
    fun exportBackup() {
        viewModelScope.launch {
            runCatching { backup.exportJson() }
                .onSuccess { json -> _events.send(SettingsEvent.BackupReady(json)) }
                .onFailure { error ->
                    _state.update {
                        it.copy(message = error.message ?: "Gagal menyiapkan backup.")
                    }
                }
        }
    }

    fun restoreBackup(json: String) {
        viewModelScope.launch {
            runCatching { backup.restoreJson(json) }
                .onSuccess { summary ->
                    runCatching { autoCheckScheduler.sync() }
                    _state.update { it.copy(message = restoreMessage(summary)) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(message = error.message ?: "Gagal memulihkan backup.")
                    }
                }
        }
    }

    private fun restoreMessage(summary: RestoreSummary): String {
        val parts = buildList {
            if (summary.history > 0) add("${summary.history} riwayat tonton")
            if (summary.settings > 0) add("${summary.settings} pengaturan")
            val subCount = summary.subscriptionsImported + summary.subscriptionsUpdated
            if (subCount > 0) add("$subCount langganan")
        }
        return if (parts.isEmpty()) {
            "Backup terbaca, tetapi tidak ada data yang bisa dipulihkan."
        } else {
            "Backup dipulihkan: ${parts.joinToString(", ")}."
        }
    }

    fun runAutoCheckNow() {
        // The user asked explicitly, so ignore the backoff left by a failed run.
        autoCheckScheduler.runNow(force = true)
        _state.update {
            it.copy(
                message = "Cek episode diminta. Pemeriksaan yang sedang berjalan tidak diulang.",
            )
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private data class SettingsValues(
        val treeUri: String?,
        val concurrency: Int,
        val downgrade: Boolean,
        val autoEnabled: Boolean,
        val autoMinutes: Int,
    )

    private data class SettingsCheckValues(
        val values: SettingsValues,
        val retryEnabled: Boolean,
        val lastCheckAt: Long,
        val lastSuccessAt: Long,
    )

    private fun intervalLabel(minutes: Int): String =
        if (minutes % 60 == 0) "${minutes / 60} jam" else "$minutes menit"

    private fun cleanupMessage(result: SmartStorageCleanupResult): String {
        if (result.disabled) return "Aktifkan Smart Storage terlebih dahulu."
        val parts = buildList {
            if (result.deletedFiles > 0) {
                add(
                    "${result.deletedFiles} episode dihapus " +
                        "(${formatBytes(result.reclaimedBytes)}).",
                )
            }
            if (result.blockedFiles > 0) {
                add(
                    "${result.blockedFiles} file menunggu izin penyimpanan; " +
                        "hapus manual dari Koleksi bila perlu.",
                )
            }
            if (result.skippedFiles > 0) {
                add(
                    "${result.skippedFiles} file dilewati karena ukuran atau bentuk " +
                        "file tidak lagi cocok.",
                )
            }
            if (isEmpty()) {
                add("Belum ada episode yang ditandai tonton.")
            }
        }
        return parts.joinToString(" ")
    }

    private companion object {
        val DEFAULT_QUALITY = QualityPreference(
            format = VideoFormat.X265,
            resolution = "480p",
            host = Host.PIXELDRAIN,
        )
    }
}
