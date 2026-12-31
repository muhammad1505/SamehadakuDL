package app.samehadaku.dl.presentation.collections

import androidx.lifecycle.compose.LifecycleResumeEffect
import android.app.Activity
import android.Manifest
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.data.download.StoredFile
import app.samehadaku.dl.data.download.StoredFolder
import app.samehadaku.dl.presentation.components.AppBottomBar
import app.samehadaku.dl.presentation.components.AppTab
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.MetricTile
import app.samehadaku.dl.presentation.components.PullRefresh
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.components.pressableCombined
import app.samehadaku.dl.presentation.components.SearchField
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.titleAccent
import app.samehadaku.dl.presentation.util.formatBytes
import app.samehadaku.dl.presentation.util.prettyName
import app.samehadaku.dl.presentation.util.shortDate

@Composable
fun CollectionsScreen(
    onTabSelected: (AppTab) -> Unit,
    onBrowse: () -> Unit,
    onPlay: (folderName: String, fileName: String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var expandedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<StoredFolder?>(null) }
    var pendingDeleteFile by remember { mutableStateOf<PendingFileDelete?>(null) }

    val context = LocalContext.current
    // Android only lets an app read another installation's MediaStore rows with a
    // media permission. Ask for it when Koleksi opens so old episodes reappear
    // without the user picking the download folder through SAF.
    val readPermission = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
            Manifest.permission.READ_MEDIA_VIDEO
        // Android 10 with legacy storage: the storage permission alone lets the app read
        // and delete Download/SaKura through File APIs, so the system dialog is the
        // normal "Izinkan/Tolak" popup instead of the SAF folder picker.
        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ->
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        else -> Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var access by remember { mutableStateOf(videoAccess(context, readPermission)) }
    val storageDenied = access == VideoAccess.NONE
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = videoAccess(context, readPermission)
        viewModel.refresh()
    }
    val requestAccess: () -> Unit = {
        permissionLauncher.launch(permissionsToRequest(readPermission))
    }

    LaunchedEffect(Unit) {
        // A partial selection is the user's choice; only ask when there is no access.
        if (access == VideoAccess.NONE) requestAccess()
    }

    // The permission can change in system settings while the app is in the background.
    LifecycleResumeEffect(Unit) {
        val now = videoAccess(context, readPermission)
        if (now != access) {
            access = now
            viewModel.refresh()
        }
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        viewModel.refresh()
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // MediaStore can refuse a silent delete for files written by an earlier install;
    // the provider hands us a confirmation intent that has to run as an activity
    // result before the same delete is allowed.
    val startConfirmation = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.retryPendingDelete()
    }

    LaunchedEffect(Unit) {
        viewModel.confirmationRequests.collect { sender ->
            runCatching {
                startConfirmation.launch(
                    IntentSenderRequest.Builder(sender).build(),
                )
            }
        }
    }

    // Older releases cannot delete files from an earlier installation through
    // MediaStore at all; letting the user pick the download folder once is the only
    // way to finish the delete there.
    var folderPrompt by remember { mutableStateOf(false) }
    // Opening the picker at the storage root is what pushed users into granting Download
    // itself, which is refused on Android 11+ and useless here. Start where the episode
    // folders live instead.
    var folderPickerStart by remember { mutableStateOf<Uri?>(null) }
    LaunchedEffect(folderPrompt) {
        if (folderPrompt) folderPickerStart = viewModel.pickerInitialUri()
    }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Some providers grant temporary access only; the retry still works now.
        }
        viewModel.onFolderPicked(uri.toString())
    }

    LaunchedEffect(Unit) {
        viewModel.folderAccessRequests.collect { folderPrompt = true }
    }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
    }

    if (folderPrompt) {
        AlertDialog(
            onDismissRequest = { folderPrompt = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Izin folder diperlukan") },
            text = {
                Text(
                    "Android ${Build.VERSION.RELEASE} meminta izin folder untuk menghapus file " +
                        "dari instalasi sebelumnya. Ketuk \"Pilih folder\", pilih " +
                        "Download/SaKura atau folder lama SamehadakuDL, lalu ketuk " +
                        "\"Izinkan\" satu kali. Penghapusan dilanjutkan otomatis.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        folderPrompt = false
                        folderPicker.launch(folderPickerStart)
                    },
                ) {
                    Text("Pilih folder", color = BrandPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderPrompt = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    pendingDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus folder ${prettyName(folder.name)}?") },
            text = {
                Text(
                    "${folder.files.size} file (${formatBytes(folder.totalBytes)}) di folder ini " +
                        "akan dihapus permanen dari penyimpanan. Tindakan ini tidak bisa dibatalkan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteFolder(folder)
                    },
                ) {
                    Text("Hapus folder", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    pendingDeleteFile?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFile = null },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus file ini?") },
            text = {
                Text(
                    "${pending.file.name} (${formatBytes(pending.file.size)}) akan dihapus " +
                        "permanen dari penyimpanan. Tindakan ini tidak bisa dibatalkan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteFile = null
                        viewModel.deleteFile(pending.folder, pending.file)
                    },
                ) {
                    Text("Hapus file", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFile = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Koleksi",
                subtitle = when {
                    state.loading && state.allFolders.isEmpty() -> "Memindai penyimpanan…"
                    state.folders.isEmpty() -> "Folder anime hasil unduhan"
                    else -> "${state.folders.size} folder • ${state.fileCount} file"
                },
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang koleksi",
                        onClick = viewModel::refresh,
                        tint = TextSecondary,
                    )
                },
            )
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = AppTab.COLLECTIONS,
                onTabSelected = onTabSelected,
            )
        },
        snackbarHostState = snackbarHostState,
    ) { padding ->
        when {
            state.loading && state.allFolders.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = BrandPrimary,
                    strokeWidth = 3.dp,
                )
            }

            state.isEmpty -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                if (storageDenied) {
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Izin akses file diperlukan",
                        message = "Koleksi perlu izin baca video/penyimpanan untuk menampilkan " +
                            "episode lama di Download/SaKura (dan folder lama SamehadakuDL). " +
                            "Tanpa izin, hanya file " +
                            "baru milik aplikasi ini yang terlihat.\n\nJika dialog izin tidak " +
                            "muncul, buka Pengaturan › Aplikasi › SaKura › Izin.",
                        actionLabel = "Beri izin",
                        onAction = requestAccess,
                    )
                } else if (access == VideoAccess.PARTIAL) {
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Hanya video tertentu yang diizinkan",
                        message = "Episode lama yang tidak dipilih tidak akan muncul. " +
                            "Tambahkan videonya atau izinkan semua video.",
                        actionLabel = "Ubah izin video",
                        onAction = requestAccess,
                    )
                } else {
                    EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Koleksi masih kosong",
                        message = buildString {
                            append("File episode yang selesai diunduh otomatis muncul di sini ")
                            append("sebagai folder per judul anime. Tekan lama folder untuk aksi cepat.")
                            if (state.location.isNotBlank()) {
                                append("\n\nLokasi dipindai: ")
                                append(state.location)
                            }
                            append("\n\nFile lama atau hasil install ulang tidak terlihat? ")
                            append("Pastikan izin akses file masih aktif di Pengaturan aplikasi. ")
                            append("Folder pilihan lewat SAF tetap bisa dipakai sebagai cadangan.")
                            if (state.location.startsWith("Folder kustom")) {
                                append("\nFolder kustom tidak terbaca? Pilih ulang folder di ")
                                append("Pengaturan › Penyimpanan agar izinnya segar.")
                            }
                        },
                        actionLabel = "Mulai unduh",
                        onAction = onBrowse,
                    )
                }
            }

            else -> PullRefresh(
                refreshing = state.loading,
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(CompactLayout.itemSpacing),
                ) {
                    item {
                        CollectionsSummary(
                            folders = state.totalFolders,
                            files = state.totalFiles,
                            bytes = state.totalBytes,
                            location = state.location,
                            updatedAt = state.latestModified,
                        )
                    }

                    if (access == VideoAccess.PARTIAL) {
                        item { PartialAccessNotice(onChange = requestAccess) }
                    }

                    item {
                        SearchField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChange,
                            placeholder = "Cari judul anime atau nama file...",
                        )
                    }

                    if (state.hasNoMatch) {
                        item {
                            Box(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = tween(durationMillis = 220),
                                        fadeOutSpec = tween(durationMillis = 140),
                                    )
                                    .fillMaxWidth(),
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.FolderOpen,
                                    title = "Koleksi tidak ditemukan",
                                    message = "Coba kata kunci lain untuk menemukan folder anime.",
                                )
                            }
                        }
                    } else {
                        items(state.folders, key = { it.name }) { folder ->
                            FolderGroup(
                                // Folders fade in/out and the list reflows smoothly while
                                // the user types in the search field.
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(durationMillis = 240),
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                    ),
                                    fadeOutSpec = tween(durationMillis = 160),
                                ),
                                folder = folder,
                                cover = state.covers[folder.name],
                                expanded = expandedFolder == folder.name,
                                onToggle = {
                                    expandedFolder = if (expandedFolder == folder.name) {
                                        null
                                    } else {
                                        folder.name
                                    }
                                },
                                onOpenLatest = { viewModel.openLatest(folder) },
                                onShareLatest = { viewModel.shareLatest(folder) },
                                onDeleteFolder = { pendingDelete = folder },
                                watchedCount = folder.files.count { file ->
                                    state.isWatched(folder.name, file.name)
                                },
                                isWatched = { file -> state.isWatched(folder.name, file.name) },
                                onMarkAllWatched = { viewModel.markAllWatched(folder) },
                                onClearWatched = { viewModel.clearWatched(folder) },
                                onPlayFile = { file -> onPlay(folder.name, file.name) },
                                onShareFile = { file -> viewModel.shareFile(folder, file) },
                                onToggleWatched = { file -> viewModel.toggleWatched(folder, file) },
                                onDeleteFile = { file ->
                                    pendingDeleteFile = PendingFileDelete(folder, file)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionsSummary(
    folders: Int,
    files: Int,
    bytes: Long,
    location: String,
    updatedAt: Long,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(CompactLayout.cardPadding),
        glow = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDot(
                icon = Icons.Rounded.FolderOpen,
                size = 32.dp,
                tint = BrandPrimary,
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Koleksi Tersimpan",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$folders folder • $files file",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (updatedAt > 0L) {
                Spacer(Modifier.width(8.dp))
                StatusPill(text = "Diperbarui ${shortDate(updatedAt)}", color = BrandMint)
            }
        }

        Spacer(Modifier.height(9.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricTile(
                label = "Folder",
                value = folders.toString(),
                icon = Icons.Rounded.Folder,
                accent = BrandPrimary,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "File",
                value = files.toString(),
                icon = Icons.Rounded.Movie,
                accent = BrandMint,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Ukuran",
                value = formatBytes(bytes),
                icon = Icons.Rounded.Storage,
                accent = BrandGold,
                modifier = Modifier.weight(1f),
            )
        }

        if (location.isNotBlank()) {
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
                    text = location,
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class PendingFileDelete(
    val folder: StoredFolder,
    val file: StoredFile,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGroup(
    modifier: Modifier = Modifier,
    folder: StoredFolder,
    cover: Bitmap?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenLatest: () -> Unit,
    onShareLatest: () -> Unit,
    onDeleteFolder: () -> Unit,
    watchedCount: Int,
    isWatched: (StoredFile) -> Boolean,
    onMarkAllWatched: () -> Unit,
    onClearWatched: () -> Unit,
    onPlayFile: (StoredFile) -> Unit,
    onShareFile: (StoredFile) -> Unit,
    onToggleWatched: (StoredFile) -> Unit,
    onDeleteFile: (StoredFile) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val accent = titleAccent(folder.name)
    val videoCount = folder.files.count { it.isVideo }
    val meta = buildList {
        if (folder.totalBytes > 0L) add(formatBytes(folder.totalBytes))
        if (folder.lastModified > 0L) add(shortDate(folder.lastModified))
        if (watchedCount > 0) add("$watchedCount ditonton")
    }.joinToString(" • ")

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        highlighted = expanded,
    ) {
        Row(
            modifier = Modifier
                .pressableCombined(
                    onClickLabel = if (expanded) "Tutup folder" else "Buka folder",
                    onLongClickLabel = "Aksi folder",
                    pressedScale = 0.99f,
                    onClick = onToggle,
                    onLongClick = { menuOpen = true },
                )
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolderThumbnail(
                folder = folder,
                cover = cover,
                accent = accent,
                expanded = expanded,
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prettyName(folder.name),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 24.dp,
                    ),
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
                            .background(accent),
                    )
                    Text(
                        text = meta.ifBlank { "Episode tersimpan" },
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = if (watchedCount > 0 && videoCount > 0) {
                    "$watchedCount/$videoCount tonton"
                } else {
                    "${folder.files.size} EP"
                },
                color = if (watchedCount > 0) BrandMint else accent,
            )
            Spacer(Modifier.width(2.dp))
            Box {
                GlassIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "Aksi folder ${prettyName(folder.name)}",
                    onClick = { menuOpen = true },
                    size = 30.dp,
                    iconSize = 16.dp,
                    tint = TextSecondary,
                )
                FolderMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    canOpen = folder.files.isNotEmpty(),
                    videoCount = videoCount,
                    watchedCount = watchedCount,
                    onOpenLatest = {
                        menuOpen = false
                        onOpenLatest()
                    },
                    onShareLatest = {
                        menuOpen = false
                        onShareLatest()
                    },
                    onMarkAllWatched = {
                        menuOpen = false
                        onMarkAllWatched()
                    },
                    onClearWatched = {
                        menuOpen = false
                        onClearWatched()
                    },
                    onDeleteFolder = {
                        menuOpen = false
                        onDeleteFolder()
                    },
                )
            }
            GlassIconButton(
                icon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Tutup daftar episode" else "Lihat daftar episode",
                onClick = onToggle,
                size = 30.dp,
                iconSize = 18.dp,
                tint = if (expanded) accent else TextMuted,
            )
        }

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(accent.copy(alpha = 0.18f)),
            )
            Spacer(Modifier.height(7.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                folder.files.forEach { file ->
                    FileRow(
                        file = file,
                        accent = accent,
                        watched = file.isVideo && isWatched(file),
                        onToggleWatched = { onToggleWatched(file) },
                        onOpen = { onPlayFile(file) },
                        onShare = { onShareFile(file) },
                        onDelete = { onDeleteFile(file) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    canOpen: Boolean,
    videoCount: Int,
    watchedCount: Int,
    onOpenLatest: () -> Unit,
    onShareLatest: () -> Unit,
    onMarkAllWatched: () -> Unit,
    onClearWatched: () -> Unit,
    onDeleteFolder: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Putar dengan aplikasi lain") },
            enabled = canOpen,
            leadingIcon = {
                Icon(
                    Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onOpenLatest,
        )
        DropdownMenuItem(
            text = { Text("Bagikan file terakhir") },
            enabled = canOpen,
            leadingIcon = {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onShareLatest,
        )
        if (videoCount > 0) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (watchedCount >= videoCount) {
                            "Semua episode sudah ditandai"
                        } else {
                            "Tandai semua sudah ditonton"
                        },
                    )
                },
                enabled = watchedCount < videoCount,
                leadingIcon = {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = BrandMint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onMarkAllWatched,
            )
        }
        if (watchedCount > 0) {
            DropdownMenuItem(
                text = { Text("Hapus semua tanda tonton") },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onClearWatched,
            )
        }
        DropdownMenuItem(
            text = { Text("Hapus folder beserta file", color = Danger) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = Danger,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = onDeleteFolder,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    file: StoredFile,
    accent: Color,
    watched: Boolean,
    onToggleWatched: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val rowAccent = if (watched) BrandMint else accent
    Row(
        modifier = Modifier
            .pressable(
                onClickLabel = "Putar ${file.name}",
                pressedScale = 0.98f,
                onClick = onOpen,
            )
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TextPrimary.copy(alpha = 0.035f))
            .border(1.dp, rowAccent.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(rowAccent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (watched) Icons.Rounded.CheckCircle else Icons.Rounded.Movie,
                contentDescription = null,
                tint = rowAccent,
                modifier = Modifier.size(13.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = TextPrimary,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = 24.dp,
                ),
            )
            Text(
                text = buildString {
                    append(formatBytes(file.size))
                    if (file.modifiedAt > 0L) {
                        append(" • ")
                        append(shortDate(file.modifiedAt))
                    }
                    if (watched) append(" • Ditonton")
                },
                color = if (watched) BrandMint else TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (file.isVideo) {
            GlassIconButton(
                icon = if (watched) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = if (watched) {
                    "Batalkan tanda tonton ${file.name}"
                } else {
                    "Tandai ${file.name} sudah ditonton"
                },
                onClick = onToggleWatched,
                tint = if (watched) BrandMint else TextMuted,
                size = 28.dp,
                iconSize = 14.dp,
            )
        }
        GlassIconButton(
            icon = Icons.Rounded.PlayArrow,
            contentDescription = "Buka ${file.name}",
            onClick = onOpen,
            tint = rowAccent,
            size = 28.dp,
            iconSize = 14.dp,
        )
        GlassIconButton(
            icon = Icons.Rounded.Share,
            contentDescription = "Bagikan ${file.name}",
            onClick = onShare,
            tint = TextSecondary,
            size = 28.dp,
            iconSize = 14.dp,
        )
        GlassIconButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = "Hapus ${file.name}",
            onClick = onDelete,
            tint = Danger,
            size = 28.dp,
            iconSize = 14.dp,
        )
    }
}

@Composable
private fun FolderThumbnail(
    folder: StoredFolder,
    cover: Bitmap?,
    accent: Color,
    expanded: Boolean,
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.07f)),
                ),
            )
            .border(1.dp, accent.copy(alpha = 0.30f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(
                bitmap = cover.asImageBitmap(),
                contentDescription = "Cover ${prettyName(folder.name)}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (expanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
