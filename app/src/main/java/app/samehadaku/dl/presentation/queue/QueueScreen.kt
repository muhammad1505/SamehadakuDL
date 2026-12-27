package app.samehadaku.dl.presentation.queue

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.presentation.components.AppBottomBar
import app.samehadaku.dl.presentation.components.AppTab
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.MetricTile
import app.samehadaku.dl.presentation.components.PullRefresh
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.components.SearchField
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.SiteTag
import app.samehadaku.dl.presentation.components.SegmentTab
import app.samehadaku.dl.presentation.components.SegmentedTabs
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.presentation.theme.titleAccent
import app.samehadaku.dl.presentation.util.dateGroupLabel
import app.samehadaku.dl.presentation.util.formatBytes
import app.samehadaku.dl.presentation.util.formatSpeed
import app.samehadaku.dl.presentation.util.prettyName
import app.samehadaku.dl.presentation.util.shortDateTime
import app.samehadaku.dl.presentation.util.stateLabel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import app.samehadaku.dl.core.EpisodeNumbers

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    onTabSelected: (AppTab) -> Unit,
    onBrowse: () -> Unit,
    onManualDownload: () -> Unit,
    onPlay: (folderName: String, fileName: String) -> Unit,
    viewModel: QueueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmCancelAll by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DownloadTask?>(null) }
    // A long history reads as dated sections instead of one endless list, and the
    // date is taken from when the download finished (created time while running).
    val groups = remember(state.tasks) {
        state.tasks.groupBy { dateGroupLabel(it.finishedAt ?: it.createdAt) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // A file written by an earlier installation cannot be deleted silently; the
    // provider sends a confirmation intent that has to run before the retry.
    val startConfirmation = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) viewModel.retryPendingDelete()
    }

    LaunchedEffect(Unit) {
        viewModel.confirmationRequests.collect { sender ->
            runCatching {
                startConfirmation.launch(IntentSenderRequest.Builder(sender).build())
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Bersihkan riwayat?") },
            text = {
                Text(
                    "Semua entri selesai dan gagal dihapus dari daftar. " +
                        "File yang sudah diunduh tetap tersimpan di penyimpanan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        viewModel.clearFinished()
                    },
                ) {
                    Text("Bersihkan", color = BrandAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    if (confirmCancelAll) {
        val affected = state.activeCount + state.pausedCount
        AlertDialog(
            onDismissRequest = { confirmCancelAll = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Batalkan semua unduhan?") },
            text = {
                Text(
                    "$affected unduhan yang sedang berjalan, menunggu, atau dijeda " +
                        "akan dibatalkan. Bagian yang sudah terunduh tidak disimpan, dan " +
                        "episode bisa diantrekan lagi kapan saja. Riwayat selesai dan " +
                        "gagal tidak disentuh.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancelAll = false
                        viewModel.cancelAll()
                    },
                ) {
                    Text("Batalkan semua", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancelAll = false }) {
                    Text("Tutup", color = TextSecondary)
                }
            },
        )
    }

    pendingDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Hapus file episode ${EpisodeNumbers.format(task.episodeNumber)}?") },
            text = {
                Text(
                    "File ${task.fileName.orEmpty()} akan dihapus permanen dari " +
                        "penyimpanan dan entri ini hilang dari riwayat.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        viewModel.deleteFile(task)
                    },
                ) {
                    Text("Hapus file", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Unduhan",
                subtitle = when {
                    state.runningCount > 0 ->
                        "${state.runningCount} berjalan • ${state.finishedCount} di riwayat"
                    state.pausedCount > 0 -> "${state.pausedCount} dijeda"
                    state.finishedCount > 0 ->
                        "${state.finishedCount} unduhan tersimpan di riwayat"
                    else -> "Antrean, progres, dan riwayat unduhan"
                },
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.CloudDownload,
                        contentDescription = "Buka Download Manager",
                        onClick = onManualDownload,
                        tint = TextSecondary,
                    )
                },
            )
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = AppTab.QUEUE,
                onTabSelected = onTabSelected,
            )
        },
        snackbarHostState = snackbarHostState,
    ) { padding ->
        if (state.totalCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Rounded.Download,
                    title = "Belum ada unduhan",
                    message = "Tempel URL Samehadaku atau Kuramanime lewat Download Manager di " +
                        "kanan atas, pilih episode, lalu mulai unduh. Unduhan yang selesai tetap " +
                        "tersimpan di tab ini sebagai riwayat.",
                    actionLabel = "Jelajahi anime",
                    onAction = onBrowse,
                )
            }
        } else PullRefresh(
            refreshing = refreshing,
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
                    QueueSummary(state = state)
                }
                item {
                    BulkActions(
                        state = state,
                        onPauseAll = viewModel::pauseAll,
                        onResumeAll = viewModel::resumeAll,
                        onRetryFailed = viewModel::retryFailed,
                        onRequestClear = { confirmClearHistory = true },
                        onRequestCancelAll = { confirmCancelAll = true },
                    )
                }
                item {
                    SearchField(
                        value = state.query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = "Cari episode di unduhan dan riwayat...",
                    )
                }
                item {
                    SegmentedTabs(
                        tabs = listOf(
                            SegmentTab(QueueTab.ALL.label),
                            SegmentTab(QueueTab.ACTIVE.label, state.runningCount + state.pausedCount),
                            SegmentTab(QueueTab.DONE.label, state.doneCount),
                            SegmentTab(QueueTab.FAILED.label, state.failedCount),
                        ),
                        selectedIndex = state.tab.ordinal,
                        onSelect = viewModel::onTabSelected,
                    )
                }

                if (state.tasks.isEmpty()) {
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
                                icon = Icons.Rounded.Download,
                                title = "Tidak ada task di tab ini",
                                message = "Ganti tab atau hapus filter pencarian untuk " +
                                    "melihat task lainnya.",
                            )
                        }
                    }
                } else {
                    groups.forEach { (dateLabel, dayTasks) ->
                        item(key = "date-$dateLabel") {
                            DownloadDateHeader(label = dateLabel, count = dayTasks.size)
                        }
                        items(dayTasks, key = { it.id }) { task ->
                            QueueTaskCard(
                                task = task,
                                cover = state.covers[task.animeSlug],
                                // New cards fade in and the list reflows smoothly whenever
                                // the filter tab or the search query changes the result set.
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(durationMillis = 240),
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                    ),
                                    fadeOutSpec = tween(durationMillis = 160),
                                ),
                                onPause = { viewModel.pause(task.id) },
                                onResume = { viewModel.resume(task.id) },
                                onCancel = { viewModel.cancel(task.id) },
                                onRetry = { viewModel.retry(task.id) },
                                onOpen = {
                                    // Finished files belong to the internal player, the
                                    // same one Koleksi opens; the external viewer is
                                    // still reachable for a file without a local name.
                                    val fileName = task.fileName
                                    if (fileName.isNullOrBlank()) {
                                        viewModel.open(task)
                                    } else {
                                        onPlay(task.animeSlug, fileName)
                                    }
                                },
                                onShare = { viewModel.share(task) },
                                onDeleteFile = { pendingDelete = task },
                                onRemove = { viewModel.remove(task.id) },
                                onOpenEpisode = {
                                    val opened = runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(task.episodeUrl)),
                                        )
                                    }.isSuccess
                                    if (!opened) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Tidak ada browser untuk membuka halaman episode",
                                            )
                                        }
                                    }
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
private fun QueueSummary(state: QueueUiState) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(CompactLayout.cardPadding),
        glow = state.hasActive,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDot(
                icon = Icons.Rounded.Download,
                size = 32.dp,
                tint = BrandPrimary,
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Progres Unduhan",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${state.totalCount} task • ${state.concurrency} paralel",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = "${(state.overallProgress * 100).roundToInt()}%",
                color = BrandPrimary,
            )
        }

        Spacer(Modifier.height(9.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricTile(
                label = "Aktif",
                value = state.runningCount.toString(),
                icon = Icons.Rounded.Download,
                accent = BrandPrimary,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Selesai",
                value = state.doneCount.toString(),
                icon = Icons.Rounded.CheckCircle,
                accent = BrandMint,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "Gagal",
                value = state.failedCount.toString(),
                icon = Icons.Rounded.ErrorOutline,
                accent = Danger,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(9.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(state.overallProgress.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(BrandPrimary, Color(0xFFFF6BD6), BrandAccent),
                        ),
                    ),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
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
                text = "${formatBytes(state.doneBytes)} / ${formatBytes(state.totalBytes)} tersimpan",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.pausedCount > 0) {
                StatusPill(text = "${state.pausedCount} dijeda", color = Warning)
            }
        }
    }
}

@Composable
private fun BulkActions(
    state: QueueUiState,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryFailed: () -> Unit,
    onRequestClear: () -> Unit,
    onRequestCancelAll: () -> Unit,
) {
    val showHistoryActions = state.hasFailed || state.hasFinished
    val showPlaybackActions = state.hasActive || state.hasPaused

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showPlaybackActions) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QueuePlaybackAction(
                    state = state,
                    onPauseAll = onPauseAll,
                    onResumeAll = onResumeAll,
                    modifier = Modifier.weight(1f),
                )
                if (state.activeCount > 0 || state.pausedCount > 0) {
                    GlassButton(
                        text = "Batalkan semua",
                        onClick = onRequestCancelAll,
                        icon = Icons.Rounded.Close,
                        modifier = Modifier.weight(1f),
                        height = 38.dp,
                        tint = Danger,
                    )
                }
            }
        }
        if (showHistoryActions) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.hasFailed) {
                    GlassButton(
                        text = "Ulangi gagal",
                        onClick = onRetryFailed,
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f),
                        height = 38.dp,
                        tint = BrandGold,
                    )
                }
                if (state.hasFinished) {
                    GlassButton(
                        text = "Bersihkan riwayat",
                        onClick = onRequestClear,
                        icon = Icons.Rounded.History,
                        modifier = Modifier.weight(1f),
                        height = 38.dp,
                        tint = BrandAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun QueuePlaybackAction(
    state: QueueUiState,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.hasActive) {
        GlassButton(
            text = "Jeda semua",
            onClick = onPauseAll,
            icon = Icons.Rounded.Pause,
            modifier = modifier,
            height = 38.dp,
            tint = Warning,
        )
    } else if (state.hasPaused) {
        GlassButton(
            text = "Lanjutkan",
            onClick = onResumeAll,
            icon = Icons.Rounded.PlayArrow,
            modifier = modifier,
            height = 38.dp,
            tint = BrandMint,
        )
    }
}

private data class TaskStyle(
    val color: Color,
    val icon: ImageVector,
)

/** Date rule between download sections; the line makes the day break obvious. */
@Composable
private fun DownloadDateHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            color = TextSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f)),
        )
        Text(
            text = if (count == 1) "1 episode" else "$count episode",
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun styleFor(state: DownloadState): TaskStyle = when (state) {
    DownloadState.DONE -> TaskStyle(BrandMint, Icons.Rounded.CheckCircle)
    DownloadState.FAILED -> TaskStyle(Danger, Icons.Rounded.ErrorOutline)
    DownloadState.PAUSED -> TaskStyle(Warning, Icons.Rounded.Pause)
    DownloadState.RESOLVING -> TaskStyle(BrandGold, Icons.Rounded.Wifi)
    DownloadState.DOWNLOADING -> TaskStyle(BrandPrimary, Icons.Rounded.Download)
    DownloadState.CANCELED -> TaskStyle(TextMuted, Icons.Rounded.Block)
    else -> TaskStyle(TextSecondary, Icons.Rounded.Download)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QueueTaskCard(
    task: DownloadTask,
    cover: Bitmap?,
    modifier: Modifier = Modifier,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDeleteFile: () -> Unit,
    onRemove: () -> Unit,
    onOpenEpisode: () -> Unit,
) {
    var expanded by remember(task.id) { mutableStateOf(false) }
    val style = styleFor(task.state)
    val accent = titleAccent(task.animeSlug)
    // Colour and length transition instead of snapping when a task changes phase.
    val statusColor by animateColorAsState(
        targetValue = style.color,
        animationSpec = tween(durationMillis = 380),
        label = "taskStatusColor",
    )
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "taskProgress",
    )
    val active = task.state.isActive
    val showProgress = active || task.state == DownloadState.PAUSED ||
        task.state == DownloadState.DONE || task.bytesDone > 0L

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
        highlighted = active,
        onClick = if (task.state == DownloadState.DONE) onOpen else null,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.07f)),
                        ),
                    )
                    .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover.asImageBitmap(),
                        contentDescription = "Cover ${prettyName(task.animeSlug)}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                // Semantic status dot keeps the state readable on the tinted tile.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(statusColor)
                        .border(1.5.dp, SlateSurface, RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SiteTag(task.site)
                    Text(
                        text = prettyName(task.animeSlug),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            velocity = 24.dp,
                        ).weight(1f),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TaskStatusBadge(text = stateLabel(task.state), color = style.color)
                if (task.alreadyExisted) {
                    StatusPill(text = "Sudah ada", color = BrandGold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        task.state == DownloadState.DOWNLOADING ||
                            task.state == DownloadState.QUEUED ||
                            task.state == DownloadState.RESOLVING -> {
                            GlassIconButton(
                                icon = Icons.Rounded.Pause,
                                contentDescription = "Jeda Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onPause,
                                tint = Warning,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Batalkan Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onCancel,
                                tint = Danger,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                        task.state == DownloadState.PAUSED -> {
                            GlassIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = "Lanjutkan Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onResume,
                                tint = BrandMint,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Batalkan Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onCancel,
                                tint = Danger,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                        task.state == DownloadState.DONE && task.fileName != null -> {
                            GlassIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = "Putar Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onOpen,
                                tint = BrandMint,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = "Bagikan Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onShare,
                                tint = TextSecondary,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.DeleteForever,
                                contentDescription = "Hapus file Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onDeleteFile,
                                tint = Danger,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                        task.state == DownloadState.DONE -> {
                            GlassIconButton(
                                icon = Icons.Rounded.History,
                                contentDescription = "Hapus dari riwayat",
                                onClick = onRemove,
                                tint = TextSecondary,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                        else -> {
                            GlassIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Ulangi Episode ${EpisodeNumbers.format(task.episodeNumber)}",
                                onClick = onRetry,
                                tint = BrandGold,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.History,
                                contentDescription = "Hapus dari riwayat",
                                onClick = onRemove,
                                tint = TextSecondary,
                                size = 28.dp,
                                iconSize = 15.dp,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfoChip(
                icon = Icons.Rounded.Download,
                text = "${task.format.label} • ${task.resolution.uppercase()}",
                color = accent,
            )
            InfoChip(
                icon = Icons.Rounded.Event,
                text = shortDateTime(task.finishedAt ?: task.createdAt),
                color = TextSecondary,
            )
            task.currentHost?.let { host ->
                InfoChip(icon = Icons.Rounded.Wifi, text = host.label, color = TextSecondary)
            }
            if (task.state == DownloadState.DOWNLOADING && task.speedBytesPerSecond > 0L) {
                InfoChip(
                    icon = Icons.Rounded.Speed,
                    text = formatSpeed(task.speedBytesPerSecond),
                    color = BrandMint,
                )
            }
        }

        AnimatedVisibility(visible = showProgress) {
            Column {
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(statusColor, BrandPrimary)),
                            ),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (task.totalBytes > 0L) {
                            "${formatBytes(task.bytesDone)} / ${formatBytes(task.totalBytes)}"
                        } else {
                            formatBytes(task.bytesDone)
                        },
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(animatedProgress * 100).roundToInt()}%",
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (task.note != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (task.alreadyExisted) {
                            BrandGold.copy(alpha = 0.10f)
                        } else {
                            BrandPrimary.copy(alpha = 0.08f)
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (task.alreadyExisted) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Download
                    },
                    contentDescription = null,
                    tint = if (task.alreadyExisted) BrandGold else BrandPrimary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = task.note.orEmpty(),
                    color = if (task.alreadyExisted) BrandGold else BrandPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 24.dp,
                    ).weight(1f),
                )
            }
        }

        if (task.mirrorSource != null) {
            Spacer(Modifier.height(8.dp))
            MirrorInfoSection(task = task)
        }

        if (task.failureReasons.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .pressable(pressedScale = 0.99f) { expanded = !expanded }
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Alasan kegagalan (${task.failureReasons.size})",
                    color = Danger,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Sembunyikan" else "Tampilkan",
                    tint = Danger,
                    modifier = Modifier.size(17.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    task.failureReasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        if (task.state == DownloadState.FAILED || task.state == DownloadState.SKIPPED) {
            Spacer(Modifier.height(6.dp))
            GlassButton(
                text = "Buka halaman episode di browser",
                onClick = onOpenEpisode,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.OpenInBrowser,
                height = 40.dp,
                tint = BrandAccent,
            )
        }

    }
}

/**
 * Collapsible explanation shown when the main Samehadaku domain had no live links and
 * the file was fetched through a mirror. Kept collapsed by default so the queue stays
 * compact, but names the mirror site, the download host, and the quality that was used.
 */
@Composable
private fun MirrorInfoSection(task: DownloadTask) {
    val source = task.mirrorSource ?: return
    var expanded by remember(task.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BrandAccent.copy(alpha = 0.07f))
            .border(1.dp, BrandAccent.copy(alpha = 0.20f), shape),
    ) {
        Row(
            modifier = Modifier
                .pressable(pressedScale = 0.99f) { expanded = !expanded }
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tint = BrandAccent,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Link diambil dari mirror",
                    color = BrandAccent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "$source \u2022 ${task.currentHost?.label ?: "host unduhan"}",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (expanded) "Tutup" else "Detail",
                color = BrandAccent,
                style = MaterialTheme.typography.labelSmall,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Sembunyikan detail mirror" else "Tampilkan detail mirror",
                tint = BrandAccent,
                modifier = Modifier.size(17.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(start = 9.dp, end = 9.dp, bottom = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Link di domain utama mati semua, jadi sistem mengambil link " +
                        "dari situs mirror dengan kualitas, tipe, dan resolusi yang sama.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(2.dp))
                MirrorDetailRow(label = "Situs mirror", value = source)
                MirrorDetailRow(
                    label = "Penyedia (host)",
                    value = task.currentHost?.label ?: "Tidak diketahui",
                )
                MirrorDetailRow(label = "Tipe", value = task.format.label)
                MirrorDetailRow(
                    label = "Kualitas / resolusi",
                    value = task.resolution.uppercase(),
                )
            }
        }
    }
}

@Composable
private fun MirrorDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TaskStatusBadge(
    text: String,
    color: Color,
) {
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(durationMillis = 380),
        label = "statusBadgeColor",
    )
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(animatedColor.copy(alpha = 0.14f))
            .border(1.dp, animatedColor.copy(alpha = 0.32f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(animatedColor),
        )
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (fadeIn(tween(durationMillis = 200)) +
                    scaleIn(initialScale = 0.9f, animationSpec = tween(durationMillis = 200)))
                    .togetherWith(fadeOut(tween(durationMillis = 120)))
            },
            contentAlignment = Alignment.Center,
            label = "statusBadgeLabel",
        ) { label ->
            Text(
                text = label,
                color = animatedColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InfoChip(
    icon: ImageVector,
    text: String,
    color: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}
