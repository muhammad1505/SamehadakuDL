package app.samehadaku.dl.presentation.settings

import androidx.compose.material.icons.rounded.Wifi
import app.samehadaku.dl.data.download.DownloadRule
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.core.HistoryRetention
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import app.samehadaku.dl.presentation.components.AppBottomBar
import app.samehadaku.dl.presentation.components.AppTab
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.BrandMark
import app.samehadaku.dl.presentation.components.CompactActionButton
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.GradientButton
import app.samehadaku.dl.presentation.components.MetricTile
import app.samehadaku.dl.presentation.components.PillChip
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.SegmentTab
import app.samehadaku.dl.presentation.components.SegmentedTabs
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.Ink
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.presentation.util.formatBytes
import app.samehadaku.dl.presentation.util.shortDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onTabSelected: (AppTab) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSmartStorage: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCleanupConfirm by remember { mutableStateOf(false) }
    val backgroundScope = rememberCoroutineScope()
    val showBackgroundMessage: (String) -> Unit = { message ->
        backgroundScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Some providers grant only temporary access; saving still works for this session.
            }
            viewModel.setFolder(uri.toString())
        }
    }

    val linked by viewModel.aniListAccount.connected.collectAsStateWithLifecycle()
    val weekly by viewModel.weeklyBackup.enabled.collectAsStateWithLifecycle(initialValue = false)
    val backupStatus by viewModel.weeklyBackup.message.collectAsStateWithLifecycle()
    val backupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                viewModel.weeklyBackup.start(uri)
            } catch (_: SecurityException) {
                showBackgroundMessage("Folder tidak memberikan izin tulis permanen. Pilih folder lain.")
            }
        }
    }

    var pendingBackup by remember { mutableStateOf<String?>(null) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingBackup
        pendingBackup = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        backgroundScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(json.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            showBackgroundMessage(
                if (saved) "Backup tersimpan." else "Backup gagal disimpan.",
            )
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        backgroundScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                showBackgroundMessage("File backup tidak bisa dibaca.")
            } else {
                viewModel.restoreBackup(text)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.BackupReady -> {
                    pendingBackup = event.json
                    backupExportLauncher.launch("SaKura_backup.json")
                }
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPosterCache()
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Pengaturan",
                subtitle = "Sesuaikan pengalaman unduhanmu",
            )
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = AppTab.SETTINGS,
                onTabSelected = onTabSelected,
            )
        },
        snackbarHostState = snackbarHostState,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(CompactLayout.itemSpacing),
        ) {
            item {
                SettingsSummary(state)
            }

            item {
                SettingSection(
                    title = "Penyimpanan",
                    subtitle = "Lokasi file hasil unduhan",
                    icon = Icons.Rounded.Folder,
                    tint = BrandPrimary,
                    badge = if (state.treeUri == null) "Default" else "Kustom",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StorageOption(
                            icon = Icons.Rounded.Download,
                            title = "Penyimpanan default",
                            subtitle = "Download/SaKura/<judul anime>",
                            selected = state.treeUri == null,
                            onClick = {
                                if (state.treeUri != null) viewModel.clearFolder()
                            },
                        )
                        StorageOption(
                            icon = Icons.Rounded.Folder,
                            title = "Folder pilihan sendiri",
                            subtitle = state.treeUri?.let(::prettyFolderPath)
                                ?: "Pilih folder di penyimpanan perangkat",
                            selected = state.treeUri != null,
                            badge = if (state.treeUri == null) "Pilih" else "Ganti",
                            onClick = { folderPicker.launch(state.treeUri?.let(Uri::parse)) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Caption(
                        "File episode disimpan ke folder yang dipilih setelah unduhan selesai. " +
                            "Folder pilihan juga menjadi cadangan untuk membaca file lama bila " +
                            "izin akses file tidak diberikan.",
                    )
                }
            }

            item {
                SettingSection(
                    title = "Cache poster",
                    subtitle = "Cover anime yang sudah pernah dibuka",
                    icon = Icons.Rounded.DeleteSweep,
                    tint = BrandGold,
                    badge = formatBytes(state.posterCacheBytes),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Poster tersimpan lokal",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "${state.posterCacheCount} poster. Cover dibaca dari cache " +
                                    "agar Langganan dan pencarian tetap ringan.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        CompactActionButton(
                            text = if (state.posterCacheClearing) "Membersihkan" else "Bersihkan",
                            onClick = viewModel::clearPosterCache,
                            icon = Icons.Rounded.DeleteSweep,
                            enabled = !state.posterCacheClearing && state.posterCacheBytes > 0L,
                            tint = BrandGold,
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Caption(
                        "Cache otomatis menyisakan 300 poster terbaru. Membersihkannya tidak " +
                            "menyentuh video unduhan; poster akan diunduh lagi saat dibutuhkan.",
                    )
                }
            }

            item {
                val graceOptions = SmartStoragePolicy.graceMinuteOptions
                val lastCleanup = if (state.smartLastCleanupAt > 0L) {
                    shortDateTime(state.smartLastCleanupAt)
                } else {
                    "belum pernah"
                }
                SettingSection(
                    title = "Smart Storage",
                    subtitle = "Hapus episode yang sudah ditonton",
                    icon = Icons.Rounded.AutoDelete,
                    tint = BrandAccent,
                    badge = if (state.smartStorageEnabled) "Aktif" else "Nonaktif",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bersihkan otomatis",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Hanya video hasil unduhan aplikasi yang sudah ditandai " +
                                    "tonton. Pembersihan otomatis menunggu masa tenggang; " +
                                    "tombol manual menghapus sekarang.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.smartStorageEnabled,
                            onCheckedChange = viewModel::setSmartStorageEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    if (state.smartStorageEnabled) {
                        Spacer(Modifier.height(9.dp))
                        Text(
                            text = "Masa tenggang pembersihan otomatis",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            graceOptions.forEach { minutes ->
                                PillChip(
                                    label = SmartStoragePolicy.graceLabel(minutes),
                                    selected = state.smartStorageGraceMinutes == minutes,
                                    onClick = {
                                        viewModel.setSmartStorageGraceMinutes(minutes)
                                    },
                                    icon = Icons.Rounded.Schedule,
                                )
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        val limitOptions = SmartStoragePolicy.storageLimitOptions
                        val selectedLimit = limitOptions
                            .indexOf(state.smartStorageLimitGb)
                            .coerceAtLeast(0)
                        Text(
                            text = "Batas penyimpanan episode tonton",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        SegmentedTabs(
                            tabs = limitOptions.map { gigabytes ->
                                SegmentTab(
                                    label = if (gigabytes == 0) "Tanpa batas" else "$gigabytes GB",
                                )
                            },
                            selectedIndex = selectedLimit,
                            onSelect = { index ->
                                viewModel.setSmartStorageLimitGb(limitOptions[index])
                            },
                        )
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricTile(
                                label = "Ditandai",
                                value = state.smartWatchedCount.toString(),
                                icon = Icons.Rounded.Visibility,
                                accent = BrandMint,
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                label = "Terpantau",
                                value = formatBytes(state.smartWatchedBytes),
                                icon = Icons.Rounded.Schedule,
                                accent = BrandAccent,
                                modifier = Modifier.weight(1f),
                            )
                            MetricTile(
                                label = "Dibersihkan",
                                value = formatBytes(state.smartReclaimedBytes),
                                icon = Icons.Rounded.DeleteSweep,
                                accent = BrandGold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Berhenti langganan saat tamat",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Status tamat dan jumlah episode dibaca dari situs " +
                                        "atau AniList bila diperlukan. Setelah semua episode " +
                                        "akhir terunduh dan file dibersihkan, langganan " +
                                        "berhenti otomatis.",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Switch(
                                checked = state.autoUnsubscribeFinished,
                                onCheckedChange = viewModel::setAutoUnsubscribeFinished,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Ink,
                                    checkedTrackColor = BrandMint,
                                    uncheckedThumbColor = TextMuted,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                    uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                                ),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassButton(
                                text = "Kelola episode",
                                onClick = onOpenSmartStorage,
                                icon = Icons.Rounded.Visibility,
                                modifier = Modifier.weight(1f),
                                height = 44.dp,
                            )
                            GlassButton(
                                text = if (state.smartCleaning) {
                                    "Membersihkan…"
                                } else {
                                    "Bersihkan"
                                },
                                onClick = { showCleanupConfirm = true },
                                icon = Icons.Rounded.AutoDelete,
                                modifier = Modifier.weight(1f),
                                height = 44.dp,
                                tint = BrandAccent,
                                enabled = !state.smartCleaning,
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Caption(
                            "Terakhir diperiksa: $lastCleanup • ${state.smartDeletedCount} episode " +
                                "sudah dihapus. Tombol di atas menghapus episode tonton sekarang " +
                                "tanpa menunggu masa tenggang; masa tenggang hanya berlaku untuk " +
                                "pembersihan otomatis. Pemutar internal menandai tonton setelah " +
                                "90% video diputar. Pemutar eksternal hanya mencatat perkiraan di " +
                                "Kelola episode dan tidak menandai tonton otomatis; konfirmasi " +
                                "manual atau tanda dari Koleksi diperlukan. " +
                                "File yang ukurannya berubah atau ditolak penyimpanan tidak akan " +
                                "dihapus.",
                        )
                    } else {
                        Caption(
                            "Nonaktif secara default. Saat diaktifkan, aplikasi hanya menghapus " +
                                "video yang diunduh sendiri setelah ditandai tonton. Pembersihan " +
                                "otomatis menunggu masa tenggang; tombol manual bisa menghapus " +
                                "lebih cepat. Arsip, file pengguna lain, dan video di luar folder " +
                                "unduhan tidak disentuh.",
                        )
                    }
                }
            }

            item {
                SettingSection(
                    title = "Unduhan",
                    subtitle = "Jumlah unduhan bersamaan",
                    icon = Icons.Rounded.Download,
                    tint = BrandMint,
                    badge = "${state.concurrency}x",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unduhan paralel",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = when (state.concurrency) {
                                    1 -> "Paling hemat data"
                                    2 -> "Seimbang"
                                    else -> "Paling cepat"
                                },
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = "Kurangi",
                                onClick = {
                                    if (state.concurrency > 1) {
                                        viewModel.setConcurrency(state.concurrency - 1)
                                    }
                                },
                                tint = if (state.concurrency > 1) TextPrimary else TextMuted,
                                size = 36.dp,
                                iconSize = 17.dp,
                                enabled = state.concurrency > 1,
                            )
                            Text(
                                text = state.concurrency.toString(),
                                color = BrandMint,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Tambah",
                                onClick = {
                                    if (state.concurrency < 3) {
                                        viewModel.setConcurrency(state.concurrency + 1)
                                    }
                                },
                                tint = if (state.concurrency < 3) TextPrimary else TextMuted,
                                size = 36.dp,
                                iconSize = 17.dp,
                                enabled = state.concurrency < 3,
                            )
                        }
                    }
                    Caption("Nilai 1 paling hemat data. Nilai 3 mengunduh hingga tiga episode sekaligus.")
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unduhan turbo",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "File besar diunduh lewat 4 koneksi sekaligus " +
                                    "bila server mendukung",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.turboDownloads,
                            onCheckedChange = viewModel::setTurboDownloads,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    Caption(
                        "Turbo membagi satu file menjadi beberapa bagian yang diunduh " +
                            "bersamaan lalu disatukan, sehingga koneksi HP lebih terpakai. " +
                            "Server yang tidak mendukung unduhan terpisah otomatis kembali " +
                            "ke satu koneksi, dan file kecil tetap memakai satu koneksi. " +
                            "Matikan bila operator atau server membatasi koneksi bersamaan.",
                    )
                }
            }

            item {
                SettingSection(
                    title = "Jaringan unduhan",
                    subtitle = "Hemat kuota data seluler",
                    icon = Icons.Rounded.Wifi,
                    tint = BrandMint,
                    badge = state.downloadRule.label,
                ) {
                    SegmentedTabs(
                        tabs = DownloadRule.entries.map { SegmentTab(label = it.label) },
                        selectedIndex = state.downloadRule.ordinal,
                        onSelect = { index ->
                            viewModel.setDownloadRule(DownloadRule.entries[index])
                        },
                    )
                    Spacer(Modifier.height(9.dp))
                    Caption(
                        "Wi-Fi selalu boleh. 00–06 dan 01–06 juga mengizinkan data seluler " +
                            "pada jam itu. Selama menunggu, HP tetap terjaga, jadi sebaiknya dicas.",
                    )
                }
            }

            item {
                val historyOptions = HistoryRetention.dayOptions
                val selectedHistory = historyOptions
                    .indexOf(state.historyAutoClearDays)
                    .coerceAtLeast(0)
                SettingSection(
                    title = "Riwayat unduhan",
                    subtitle = "Bersihkan daftar lama otomatis",
                    icon = Icons.Rounded.History,
                    tint = BrandGold,
                    badge = if (state.historyAutoClearDays <= 0) {
                        "Nonaktif"
                    } else {
                        "${state.historyAutoClearDays} hari"
                    },
                ) {
                    Text(
                        text = "Hapus riwayat otomatis",
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Entri Selesai, Gagal, dan Dibatalkan yang lebih tua dari " +
                            "batas ini hilang dari daftar tanpa menghapus file unduhan.",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(9.dp))
                    SegmentedTabs(
                        tabs = historyOptions.map { days ->
                            SegmentTab(label = if (days == 0) "Nonaktif" else "$days hari")
                        },
                        selectedIndex = selectedHistory,
                        onSelect = { index ->
                            viewModel.setHistoryAutoClearDays(historyOptions[index])
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hapus riwayat setelah selesai",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Baris unduhan langsung hilang dari daftar begitu " +
                                    "selesai. File di penyimpanan dan Koleksi tetap ada.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.historyClearOnDone,
                            onCheckedChange = viewModel::setHistoryClearOnDone,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Caption(
                        "Pembersihan berjalan saat aplikasi dibuka. Unduhan yang sedang " +
                            "berjalan, dijeda, atau menunggu tidak pernah disentuh, dan file " +
                            "di Download/SaKura tetap utuh. Tombol “Bersihkan” di layar " +
                            "Unduhan tetap bisa dipakai kapan saja.",
                    )
                }
            }

            item {
                val intervals = listOf(15, 30, 60, 180)
                val selectedIntervalIndex = intervals.indexOf(state.autoCheckIntervalMinutes)
                    .takeIf { it >= 0 }
                    ?: intervals.indices.minByOrNull {
                        kotlin.math.abs(intervals[it] - state.autoCheckIntervalMinutes)
                    } ?: 0
                val lastChecked = if (state.lastAutoCheckAt > 0L) {
                    shortDateTime(state.lastAutoCheckAt)
                } else {
                    "belum pernah"
                }
                val lastSucceeded = if (state.lastAutoCheckSuccessAt > 0L) {
                    shortDateTime(state.lastAutoCheckSuccessAt)
                } else {
                    "belum pernah"
                }
                SettingSection(
                    title = "Cek otomatis",
                    subtitle = "Episode baru dari anime yang diikuti",
                    icon = Icons.Rounded.NotificationsActive,
                    tint = BrandMint,
                    badge = if (state.autoCheckEnabled) {
                        intervalLabel(state.autoCheckIntervalMinutes)
                    } else {
                        "Nonaktif"
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Periksa di latar belakang",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Episode baru otomatis diunduh dengan kualitas " +
                                    "tersimpan, lalu notifikasi membuka antrean Unduhan.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.autoCheckEnabled,
                            onCheckedChange = viewModel::setAutoCheckEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    if (state.autoCheckEnabled) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Interval pemeriksaan",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(7.dp))
                        SegmentedTabs(
                            tabs = intervals.map { minutes ->
                                SegmentTab(label = intervalLabel(minutes))
                            },
                            selectedIndex = selectedIntervalIndex,
                            onSelect = { index ->
                                viewModel.setAutoCheckInterval(intervals[index])
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        GlassButton(
                            text = "Cek sekarang",
                            onClick = viewModel::runAutoCheckNow,
                            icon = Icons.Rounded.Sync,
                            modifier = Modifier.fillMaxWidth(),
                            height = 44.dp,
                            tint = BrandMint,
                        )
                        Spacer(Modifier.height(9.dp))
                        Caption(
                            "Terakhir dicoba: $lastChecked. Terakhir berhasil: " +
                                "$lastSucceeded. Percobaan offline tetap dicatat agar tidak " +
                                "diulang setiap aplikasi dibuka; pemeriksaan juga dijalankan " +
                                "saat aplikasi dibuka bila jadwalnya sudah lewat. Jika cek " +
                                "sering tertunda, atur izin di panel “Latar belakang & " +
                                "autostart” di bawah.",
                        )
                    } else {
                        Caption(
                            "Aktifkan agar aplikasi memeriksa episode baru secara berkala " +
                                "dan memberi notifikasi. Izin agar pemeriksaan tidak tertunda " +
                                "diatur di panel “Latar belakang & autostart” di bawah.",
                        )
                    }
                }
            }

            item {
                BackgroundAccessSection(onMessage = showBackgroundMessage)
            }

            item {
                SettingSection(
                    title = "Coba ulang otomatis",
                    subtitle = "Unduhan yang gagal karena link mati",
                    icon = Icons.Rounded.Restore,
                    tint = Warning,
                    badge = if (state.failedRetryEnabled) "Aktif" else "Nonaktif",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ulangi unduhan gagal",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Link host sering diunggah ulang beberapa jam kemudian. " +
                                    "Aplikasi memeriksa ulang lalu mengunduhnya sendiri.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.failedRetryEnabled,
                            onCheckedChange = viewModel::setFailedRetryEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    Caption(
                        "Maksimal 3 kali per episode, dengan jeda 12 jam sejak percobaan " +
                            "terakhir. Hanya unduhan gagal atau link mati yang diulang.",
                    )
                }
            }

            item {
                val quality = state.quality
                val resolutions = listOf("360p", "480p", "720p", "1080p")
                SettingSection(
                    title = "Kualitas unduhan",
                    subtitle = "Format, resolusi, dan server pilihan",
                    icon = Icons.Rounded.Download,
                    tint = BrandGold,
                    badge = quality?.let { "${it.resolution} • ${it.host.label}" } ?: "Otomatis",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Otomatis",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (quality == null) {
                                    "Format, resolusi, dan server diambil dari link terbaik " +
                                        "yang tersedia untuk tiap episode."
                                } else {
                                    "Matikan untuk mengunci format, resolusi, dan server sendiri."
                                },
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = quality == null,
                            onCheckedChange = { automatic ->
                                if (automatic) {
                                    viewModel.clearQualityPreference()
                                } else {
                                    viewModel.useManualQuality()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    if (quality == null) {
                        Spacer(Modifier.height(9.dp))
                        Caption(
                            "Biarkan otomatis bila tidak ingin memilih manual. Unduhan " +
                                "manual dan cek otomatis sama-sama mengikuti pengaturan ini.",
                        )
                    }
                    if (quality != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Format",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        SegmentedTabs(
                            tabs = VideoFormat.entries.map { format ->
                                SegmentTab(label = format.label)
                            },
                            selectedIndex = VideoFormat.entries.indexOf(quality.format),
                            onSelect = { index ->
                                viewModel.setQualityFormat(VideoFormat.entries[index])
                            },
                        )
                        if (quality.format == VideoFormat.X265) {
                            Spacer(Modifier.height(6.dp))
                            Caption(
                                "X265 hanya ada di Samehadaku. Unduhan dari Kuramanime " +
                                    "memakai MKV pada resolusi yang sama.",
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Resolusi",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        SegmentedTabs(
                            tabs = resolutions.map { resolution ->
                                SegmentTab(label = resolution.uppercase())
                            },
                            selectedIndex = resolutions.indexOf(quality.resolution),
                            onSelect = { index ->
                                viewModel.setQualityResolution(resolutions[index])
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Server",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Host.entries.filter { it.isDownloadable }.forEach { host ->
                                PillChip(
                                    label = host.label,
                                    selected = quality.host == host,
                                    onClick = { viewModel.setQualityHost(host) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingSection(
                    title = "Host didukung",
                    subtitle = "Server unduhan yang dikenali",
                    icon = Icons.Rounded.CloudDone,
                    tint = BrandMint,
                    badge = "${Host.entries.count { it.isDownloadable }} host",
                ) {
                    Host.entries.filter { it.isDownloadable }.chunked(3).forEach { hosts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            hosts.forEach { host ->
                                StatusPill(
                                    text = host.label,
                                    color = if (host == state.quality?.host) {
                                        BrandMint
                                    } else {
                                        TextSecondary
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Caption(
                        "Server pilihan dipakai lebih dulu. Bila link mati, aplikasi " +
                            "berpindah otomatis ke server lain pada format dan resolusi yang sama. " +
                            "PikPak dan Transfer.it dikenali dari link Kuramanime tetapi belum " +
                            "bisa diunduh, jadi keduanya tidak muncul di pilihan server.",
                    )
                }
            }

            item {
                SettingSection(
                    title = "Sesuaikan kualitas otomatis",
                    subtitle = "Bila format atau resolusi pilihan tidak tersedia",
                    icon = Icons.Rounded.Tune,
                    tint = BrandAccent,
                    badge = if (state.qualityDowngrade) "Otomatis" else "Tetap",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pakai link terdekat yang tersedia",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Misalnya pilihan X265 480p Pixeldrain tidak ada, " +
                                    "episode baru diunduh lewat MKV 480p Pixeldrain.",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = state.qualityDowngrade,
                            onCheckedChange = viewModel::setQualityDowngrade,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = BrandMint,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                                uncheckedBorderColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                }
            }

            item {
                SettingSection(
                    title = "AniList",
                    subtitle = "Kirim progres episode setelah selesai ditonton di pemutar SaKura",
                    icon = Icons.Rounded.Sync,
                    tint = BrandMint,
                    badge = if (linked) "Terhubung" else "Opsional",
                ) {
                    GlassButton(
                        text = if (linked) "Putuskan akun" else "Hubungkan AniList",
                        onClick = {
                            if (linked) viewModel.aniListAccount.disconnect()
                            else try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, viewModel.aniListAccount.authorizationUri()))
                            } catch (_: android.content.ActivityNotFoundException) {
                                showBackgroundMessage("Browser untuk login AniList tidak tersedia.")
                            }
                        },
                    )
                }
            }
            item {
                SettingSection(
                    title = "Backup & pemulihan",
                    subtitle = "Pengaturan, riwayat tonton, dan langganan",
                    icon = Icons.Rounded.Restore,
                    tint = BrandMint,
                    badge = "JSON",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassButton(
                            text = "Ekspor backup",
                            onClick = viewModel::exportBackup,
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.weight(1f),
                            height = 44.dp,
                        )
                        GlassButton(
                            text = "Pulihkan",
                            onClick = { backupImportLauncher.launch(arrayOf("*/*")) },
                            icon = Icons.Rounded.Restore,
                            modifier = Modifier.weight(1f),
                            height = 44.dp,
                        )
                    }
                    GlassButton(
                        text = if (weekly) "Matikan backup mingguan" else "Aktifkan backup mingguan",
                        onClick = {
                            if (weekly) viewModel.weeklyBackup.stop() else backupFolder.launch(null)
                        },
                    )
                    Caption("Backup otomatis membuat file JSON baru setiap minggu di folder pilihanmu.")
                    if (backupStatus.isNotEmpty()) Caption(backupStatus)
                    Spacer(Modifier.height(7.dp))
                    Caption(
                        "Satu file JSON berisi pengaturan, riwayat Lanjut Nonton, dan " +
                            "langganan. File video, izin folder unduhan, dan tanda Smart " +
                            "Storage tidak ikut dipindahkan. Pemulihan menggabungkan data " +
                            "lama dengan isi backup.",
                    )
                }
            }

            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenLogs,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            BrandAccent.copy(alpha = 0.24f),
                                            BrandAccent.copy(alpha = 0.06f),
                                        ),
                                    ),
                                )
                                .border(1.dp, BrandAccent.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = null,
                                tint = BrandAccent,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Log aplikasi",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Pantau proses pencarian, mirror, host, dan unduhan",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = "Buka",
                            color = BrandAccent,
                        )
                    }
                }
            }

            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(14.dp),
                    onClick = onOpenAbout,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            BrandGold.copy(alpha = 0.26f),
                                            BrandGold.copy(alpha = 0.07f),
                                        ),
                                    ),
                                )
                                .border(1.dp, BrandGold.copy(alpha = 0.30f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = BrandGold,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tentang aplikasi",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = BuildConfig.APPLICATION_ID,
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = BrandGold,
                        )
                    }
                    Spacer(Modifier.height(11.dp))
                    Text(
                        text = "Pengunduh episode Samehadaku untuk penggunaan pribadi. " +
                            "Aplikasi tidak meng-host konten apa pun. Hormati hak cipta pemilik konten.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

        }
    }

    if (showCleanupConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanupConfirm = false },
            title = {
                Text(
                    text = "Hapus episode tonton sekarang?",
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Episode yang ditandai tonton akan dihapus sekarang tanpa " +
                        "menunggu masa tenggang. Tindakan ini tidak bisa dibatalkan. " +
                        "Hanya video hasil unduhan aplikasi dengan ukuran yang masih " +
                        "sama yang dihapus.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCleanupConfirm = false
                        viewModel.cleanWatchedNow()
                    },
                ) {
                    Text("Hapus sekarang", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupConfirm = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsSummary(state: SettingsUiState) {
    val storageLabel = if (state.treeUri == null) "Default" else "Kustom"
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(12.dp),
        glow = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = TextPrimary)) { append("Samehadaku ") }
                        withStyle(SpanStyle(color = BrandPrimary)) { append("Downloader") }
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Pengaturan • v${BuildConfig.VERSION_NAME}",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(9.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricTile(
                label = "Lokasi",
                value = storageLabel,
                icon = Icons.Rounded.Folder,
                accent = BrandPrimary,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Paralel",
                value = "${state.concurrency}x",
                icon = Icons.Rounded.Download,
                accent = BrandMint,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Kualitas",
                value = if (state.qualityDowngrade) "Otomatis" else "Tetap",
                icon = Icons.Rounded.Tune,
                accent = BrandAccent,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(BrandMint),
            )
            Text(
                text = state.treeUri?.let(::prettyFolderPath) ?: "Download/SaKura",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StatusPill(
                text = if (state.autoCheckEnabled) "Cek otomatis aktif" else "Cek otomatis mati",
                color = if (state.autoCheckEnabled) BrandMint else Warning,
            )
        }
    }
}

@Composable
private fun StorageOption(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    badge: String? = null,
) {
    val shape = RoundedCornerShape(13.dp)
    val iconTint = if (selected) BrandPrimary else TextSecondary
    Row(
        modifier = Modifier
            .pressable(role = Role.Button, onClick = onClick)
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (selected) {
                        listOf(BrandPrimary.copy(alpha = 0.15f), BrandAccent.copy(alpha = 0.05f))
                    } else {
                        listOf(Color.White.copy(alpha = 0.045f), Color.White.copy(alpha = 0.018f))
                    },
                ),
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    BrandPrimary.copy(alpha = 0.34f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                },
                shape = shape,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (selected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(BrandPrimary.copy(alpha = 0.18f))
                    .border(1.dp, BrandPrimary.copy(alpha = 0.34f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Dipilih",
                    tint = BrandPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }
        } else if (badge != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BrandPrimary.copy(alpha = 0.12f))
                    .border(1.dp, BrandPrimary.copy(alpha = 0.24f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge,
                    color = BrandPrimary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun intervalLabel(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60} jam" else "$minutes mnt"

private fun prettyFolderPath(treeUri: String): String {
    val documentId = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(treeUri))
    }.getOrNull()
    if (documentId.isNullOrBlank()) return "Folder kustom aktif"
    val volume = documentId.substringBefore(':', missingDelimiterValue = "")
    val path = documentId.substringAfter(':', missingDelimiterValue = "")
    val root = when (volume.lowercase()) {
        "primary" -> "Penyimpanan internal"
        "home" -> "Beranda"
        else -> "Penyimpanan"
    }
    return if (path.isBlank()) root else "$root/$path"
}

@Composable
internal fun SettingSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    badge: String? = null,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.07f)),
                        ),
                    )
                    .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tint),
                    )
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                Spacer(Modifier.width(8.dp))
                StatusPill(text = badge, color = tint)
            }
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
internal fun Caption(text: String) {
    Spacer(Modifier.height(2.dp))
    Text(
        text = text,
        color = TextMuted,
        style = MaterialTheme.typography.bodySmall,
    )
}
