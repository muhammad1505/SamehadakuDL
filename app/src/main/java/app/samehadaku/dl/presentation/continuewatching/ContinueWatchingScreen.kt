package app.samehadaku.dl.presentation.continuewatching

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.util.formatPlaybackClock

/** Full list of "Lanjut Nonton": one row per anime title, newest first. */
@Composable
fun ContinueWatchingScreen(
    onBack: () -> Unit,
    onPlay: (String, String) -> Unit,
    onPlayStream: (String) -> Unit,
    onBrowse: () -> Unit,
    viewModel: ContinueWatchingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAvailability()
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message -> snackbar.showSnackbar(message) }
    }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ContinueWatchingEvent.PlayFile -> onPlay(event.folderName, event.fileName)
                is ContinueWatchingEvent.PlayStream -> onPlayStream(event.episodeUrl)
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Bersihkan riwayat tonton?") },
            text = {
                Text(
                    "Semua anime hilang dari Lanjut Nonton. File episode yang sudah " +
                        "diunduh tetap tersimpan di penyimpanan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearAll()
                    },
                ) {
                    Text("Bersihkan", color = BrandAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Lanjut Nonton",
                subtitle = if (state.count > 0) {
                    "${state.count} anime • riwayat aktif 30 hari"
                } else {
                    "Episode terakhir yang kamu tonton • aktif 30 hari"
                },
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "Bersihkan riwayat tonton",
                        enabled = state.hasStoredHistory,
                        onClick = { confirmClear = true },
                        tint = TextSecondary,
                        size = 40.dp,
                        iconSize = 19.dp,
                    )
                },
            )
        },
        snackbarHostState = snackbar,
    ) { padding ->
        when {
            state.loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(22.dp),
                    glow = true,
                ) {
                    CircularProgressIndicator(
                        color = BrandPrimary,
                        trackColor = Color.White.copy(alpha = 0.10f),
                        strokeWidth = 3.dp,
                    )
                }
            }

            state.items.isEmpty() -> EmptyState(
                icon = Icons.Rounded.PlayCircle,
                title = if (state.hasStoredHistory) {
                    "Tidak ada riwayat aktif"
                } else {
                    "Belum ada Lanjut Nonton"
                },
                message = if (state.hasStoredHistory) {
                    "Riwayat yang lebih lama dari 30 hari atau episode selesai " +
                        "disembunyikan otomatis. Data posisi tetap tersimpan."
                } else {
                    "Episode yang kamu putar dari pemutar akan muncul di sini, " +
                        "satu kartu untuk setiap judul anime."
                },
                modifier = Modifier
                    .padding(padding)
                    .padding(top = 26.dp),
                actionLabel = if (state.hasStoredHistory) "Bersihkan riwayat" else "Cari anime",
                onAction = {
                    if (state.hasStoredHistory) confirmClear = true else onBrowse()
                },
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(CompactLayout.itemSpacing),
            ) {
                items(state.items, key = { it.key }) { item ->
                    ContinueWatchingRow(
                        item = item,
                        cover = state.covers[item.key],
                        busy = state.busyKey == item.key,
                        onOpen = {
                            if (item.isStream) {
                                onPlayStream(item.progress.episodeUrl)
                            } else {
                                onPlay(item.progress.folderName, item.progress.fileName)
                            }
                        },
                        onNext = { viewModel.playNext(item) },
                        onRemove = { viewModel.remove(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingRow(
    item: ContinueWatchingItem,
    cover: Bitmap?,
    busy: Boolean,
    onOpen: () -> Unit,
    onNext: () -> Unit,
    onRemove: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(7.dp),
        highlighted = true,
        onClick = onOpen,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 58.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(BrandPrimary.copy(alpha = 0.5f), BrandPink.copy(alpha = 0.35f)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover.asImageBitmap(),
                        contentDescription = "Cover ${item.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    color = TextPrimary,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.episodeLabel} • ${if (item.isStream) "Streaming" else "Unduhan"}",
                    color = TextSecondary,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.fraction.coerceAtLeast(0.03f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(listOf(BrandPrimary, BrandPink)),
                            ),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Berhenti di ${formatPlaybackClock(item.positionMs)}",
                        color = BrandMint,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    Text(
                        text = if (item.durationMs > 0L) {
                            "${(item.fraction * 100).toInt()}%"
                        } else {
                            "Lanjutkan"
                        },
                        color = TextPrimary,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(BrandPink, BrandPrimary)))
                        .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Putar episode",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .pressable(
                                enabled = !busy,
                                role = Role.Button,
                                pressedScale = 0.90f,
                                onClick = onNext,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                color = BrandMint,
                                trackColor = Color.White.copy(alpha = 0.10f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Episode berikutnya ${item.title}",
                                tint = BrandMint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .pressable(
                                role = Role.Button,
                                pressedScale = 0.90f,
                                onClick = onRemove,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus ${item.title} dari Lanjut Nonton",
                            tint = Danger.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
