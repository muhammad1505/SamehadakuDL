@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package app.samehadaku.dl.presentation.player

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.samehadaku.dl.R
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.domain.model.StreamHostLink
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.SystemOptimizationHint
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.components.pressableCombined
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.presentation.util.formatBytes
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber
import app.samehadaku.dl.core.EpisodeNumbers


/** Side panel in landscape, bottom sheet in portrait; both expose the same tabs. */
@Composable
internal fun BoxScope.PlayerSidePanel(
    tab: PanelTab,
    tabs: List<PanelTab>,
    onTab: (PanelTab) -> Unit,
    onClose: () -> Unit,
    isLandscape: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = if (isLandscape) {
        RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    }
    Surface(
        modifier = if (isLandscape) {
            Modifier
                .fillMaxHeight()
                .width(PanelWidth)
                .align(Alignment.CenterEnd)
                .shadow(24.dp, shape)
                .pointerInput(Unit) { detectTapGestures { } }
        } else {
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .align(Alignment.BottomCenter)
                .shadow(24.dp, shape)
                .pointerInput(Unit) { detectTapGestures { } }
        },
        color = Color(0xF210151C),
        contentColor = TextPrimary,
        shape = shape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(playerAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = playerAccent,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when (tab) {
                        PanelTab.EPISODES -> "Daftar episode"
                        PanelTab.SERVER -> "Server & resolusi"
                        PanelTab.SUBTITLE -> "Subtitle"
                        PanelTab.AUDIO -> "Audio & EQ"
                        PanelTab.SETTINGS -> "Pengaturan video"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Tutup panel",
                    onClick = onClose,
                    size = 34.dp,
                    iconSize = 18.dp,
                    touchSize = 48.dp,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEach { item ->
                    val selected = item == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) playerAccent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f),
                            )
                            .clickable { onTab(item) }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (selected) playerAccent else TextSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            color = if (selected) playerAccent else TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
internal fun ColumnScope.EpisodesTab(
    state: PlayerUiState,
    onOpen: (Int) -> Unit,
) {
    val streamMode = state.isStream && state.streamEpisodes.isNotEmpty()
    val currentIndex = if (streamMode) state.streamIndex else state.index
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassButton(
            text = "Sebelum",
            icon = Icons.Rounded.SkipPrevious,
            enabled = state.hasPrevious,
            onClick = { onOpen(currentIndex - 1) },
            height = 48.dp,
            modifier = Modifier.weight(1f),
        )
        GlassButton(
            text = "Berikut",
            icon = Icons.Rounded.SkipNext,
            enabled = state.hasNext,
            onClick = { onOpen(currentIndex + 1) },
            height = 48.dp,
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        text = "${state.episodeCount} episode • ${state.folderLabel}",
        color = TextSecondary,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
        if (state.isStream && !streamMode) {
            item {
                Text(
                    text = "Daftar episode belum tersedia. Coba muat ulang episode ini.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else if (streamMode) {
            itemsIndexed(state.streamEpisodes, key = { _, episode -> episode.url }) { index, episode ->
                val current = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(index) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = EpisodeNumbers.format(episode.number),
                        color = if (current) playerAccent else TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(28.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Episode ${EpisodeNumbers.format(episode.number)}",
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (current) "Sedang diputar" else "Streaming",
                            color = if (current) playerAccent else TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (current) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = playerAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        } else {
            itemsIndexed(state.entries, key = { _, entry -> entry.fileName }) { index, entry ->
                val current = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(index) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${index + 1}",
                        color = if (current) playerAccent else TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(28.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (current) "Sedang diputar" else formatBytes(entry.size),
                            color = if (current) playerAccent else TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (current) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = playerAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.ServerTab(
    servers: List<StreamServerOption>,
    activeHost: String?,
    activeResolution: String?,
    busy: Boolean,
    embedded: Boolean,
    pageUrl: String?,
    onSelect: (StreamHostLink) -> Unit,
    onResolution: (String) -> Unit,
    onSitePlayer: () -> Unit,
    onBrowser: () -> Unit,
) {
    val resolutions = servers.map { it.link.resolution }.distinct()
    // Follow the playing quality, but let the user look at another quality
    // without leaving the player. A switch resets this to the live one.
    var resolution by rememberSaveable(activeResolution) {
        mutableStateOf(activeResolution ?: resolutions.firstOrNull().orEmpty())
    }
    val visible = servers.filter { it.link.resolution == resolution }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (servers.isEmpty()) {
            Text(
                text = "Episode ini tidak menyertakan server unduhan yang bisa diputar.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        } else {
            Text("Resolusi", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                resolutions.forEach { item ->
                    // Only a quality that can actually be switched to is offered: with a
                    // single resolution there is nothing to pick, and while another
                    // stream is resolving a second tap would fight it.
                    val switchable = resolutions.size > 1 && !busy
                    GridChip(
                        text = item,
                        selected = item == resolution,
                        enabled = switchable,
                        // Picking a quality switches the video, not just the list.
                        onClick = {
                            resolution = item
                            onResolution(item)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (resolutions.size == 1) {
                // Nothing to switch to: say so instead of letting the single chip
                // look like a broken picker.
                Text(
                    text = "Situs hanya menyediakan resolusi ${resolutions.first()} " +
                        "untuk episode ini, jadi pilihan lain dimatikan.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Text(
                text = "Server",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (visible.size == 1) {
                Text(
                    text = "Halaman episode hanya menyertakan satu server di $resolution.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (visible.isEmpty()) {
                Text(
                    text = "Tidak ada server untuk $resolution.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            visible.forEach { option ->
                ServerChoiceRow(
                    option = option,
                    active = option.link.host.label == activeHost &&
                        option.link.resolution == activeResolution,
                    enabled = !busy,
                    onClick = { onSelect(option.link) },
                )
            }
        }
        if (embedded) {
            GlassButton(
                text = "Putar player situs",
                icon = Icons.Rounded.Language,
                onClick = onSitePlayer,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (pageUrl != null) {
            GlassButton(
                text = "Buka di browser",
                icon = Icons.Rounded.OpenInNew,
                onClick = onBrowser,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun ServerChoiceRow(
    option: StreamServerOption,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) {
                    playerAccent.copy(alpha = 0.12f)
                } else {
                    Color.White.copy(alpha = 0.04f)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = option.link.host.label,
                color = if (active) playerAccent else TextPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when (option.status) {
                    StreamServerStatus.RESOLVING -> "Menyiapkan tautan…"
                    StreamServerStatus.FAILED -> "Gagal diputar, ketuk untuk coba lagi"
                    StreamServerStatus.READY -> if (active) {
                        "Sedang diputar • ${option.link.format.label}"
                    } else {
                        option.link.format.label
                    }
                },
                color = if (option.status == StreamServerStatus.FAILED) Warning else TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        when (option.status) {
            StreamServerStatus.RESOLVING -> CircularProgressIndicator(
                color = playerAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )

            StreamServerStatus.FAILED -> Icon(
                imageVector = Icons.Rounded.Replay,
                contentDescription = "Coba lagi ${option.link.host.label}",
                tint = Warning,
                modifier = Modifier.size(18.dp),
            )

            StreamServerStatus.READY -> if (active) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Sedang diputar",
                    tint = playerAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** Hands the episode page to the system browser; playback leaves the app. */
internal fun openBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
internal fun ColumnScope.SubtitleTab(
    embedded: List<SubtitleTrackOption>,
    selectedEmbedded: SubtitleTrackOption?,
    mode: SubtitleMode,
    externalLabel: String?,
    cuesCount: Int,
    subtitleSize: Float,
    subtitleBottom: Float,
    syncMs: Long,
    font: SubtitleFont,
    textColor: Int,
    outline: Boolean,
    background: Boolean,
    onSelectEmbedded: (SubtitleTrackOption) -> Unit,
    onDisable: () -> Unit,
    onUseExternal: () -> Unit,
    onPickFile: () -> Unit,
    onRemove: () -> Unit,
    onSize: (Float) -> Unit,
    onBottom: (Float) -> Unit,
    onSync: (Long) -> Unit,
    onSyncReset: () -> Unit,
    onFont: (SubtitleFont) -> Unit,
    onColor: (Int) -> Unit,
    onOutline: (Boolean) -> Unit,
    onBackground: (Boolean) -> Unit,
) {
    val hasExternal = externalLabel != null && cuesCount > 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (embedded.isEmpty()) {
                "Hardsub • tidak ada trek teks di file"
            } else {
                "Softsub • ${embedded.size} trek teks terbaca"
            },
            color = if (embedded.isEmpty()) BrandGold else playerAccent,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (embedded.isEmpty() && !hasExternal) {
            Text(
                text = "Kalau video ini hardsub, teksnya sudah menyatu di gambar. " +
                    "Muat file SRT, VTT, atau ASS untuk menambah terjemahan lain.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        SubtitleChoiceRow(
            title = "Mati",
            subtitle = "Tanpa teks subtitle",
            selected = mode == SubtitleMode.OFF,
            onClick = onDisable,
        )
        embedded.forEach { option ->
            SubtitleChoiceRow(
                title = option.label,
                subtitle = option.metadata,
                selected = (mode == SubtitleMode.EMBEDDED || mode == SubtitleMode.AUTO) &&
                    sameSubtitleTrack(selectedEmbedded, option),
                onClick = { onSelectEmbedded(option) },
            )
        }
        if (hasExternal) {
            SubtitleChoiceRow(
                title = externalLabel ?: "File subtitle",
                subtitle = "$cuesCount baris • File eksternal",
                selected = mode == SubtitleMode.EXTERNAL,
                onClick = onUseExternal,
            )
        }
        GlassButton(
            text = if (hasExternal) {
                "Ganti file subtitle"
            } else {
                "Muat file subtitle (.srt/.vtt/ass)"
            },
            icon = Icons.Rounded.FolderOpen,
            onClick = onPickFile,
            height = 48.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        if (hasExternal) {
            GlassButton(
                text = "Lepas file subtitle",
                icon = Icons.Rounded.Close,
                onClick = onRemove,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // Size and position apply to both renderers, so the controls stay
        // visible for softsub tracks too.
        val showsTrack = mode == SubtitleMode.EXTERNAL ||
            ((mode == SubtitleMode.EMBEDDED || mode == SubtitleMode.AUTO) && embedded.isNotEmpty())
        if (showsTrack) {
            Spacer(Modifier.height(2.dp))
            Text("Ukuran teks", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitleSizes.forEach { (value, label) ->
                    GridChip(
                        text = label,
                        selected = subtitleSize == value,
                        onClick = { onSize(value) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = "Posisi subtitle • ${(subtitleBottom * 100).roundToInt()}%",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
            // Same drawing as the playback seek bar, so the panel and the
            // player bar do not use two different slider styles.
            PlayerScrubber(
                value = subtitleBottom,
                duration = MAX_SUBTITLE_BOTTOM,
                onScrub = onBottom,
                onScrubFinished = {},
                activeColor = playerAccent,
                thumbColor = playerAccent,
                contentDescription = "Posisi subtitle",
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Geser ke kanan untuk menaikkan teks dari tepi bawah. Pilihan ini dipakai " +
                    "lagi di episode berikutnya.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(Modifier.height(2.dp))
            Text("Jenis huruf", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitleFont.entries.forEach { choice ->
                    GridChip(
                        text = choice.label,
                        selected = font == choice,
                        onClick = { onFont(choice) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                text = font.hint,
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            Text("Warna teks", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SubtitleColorChoices.forEach { (label, argb) ->
                    SubtitleColorSwatch(
                        label = label,
                        color = Color(argb),
                        selected = textColor == argb,
                        onClick = { onColor(argb) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GridChip(
                    text = "Garis tepi",
                    selected = outline,
                    onClick = { onOutline(!outline) },
                    modifier = Modifier.weight(1f),
                )
                GridChip(
                    text = "Latar gelap",
                    selected = background,
                    onClick = { onBackground(!background) },
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = "Garis tepi hitam dan latar gelap membuat teks tetap terbaca di adegan " +
                    "terang. Semua pilihan gaya dipakai lagi di episode berikutnya.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (mode == SubtitleMode.EXTERNAL) {
            Text(
                text = "Sinkronisasi subtitle",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassButton(
                    text = "−0.1s",
                    onClick = { onSync(-100L) },
                    height = 48.dp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatSync(syncMs),
                    color = playerAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 58.dp),
                )
                GlassButton(
                    text = "+0.1s",
                    onClick = { onSync(100L) },
                    height = 48.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            GlassButton(
                text = "Reset sinkronisasi",
                onClick = onSyncReset,
                height = 48.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Format yang dibaca: SRT, WebVTT, SSA/ASS. Sinkronisasi menggeser waktu " +
                    "teks tanpa memuat ulang video; ukuran, posisi, dan offset dipakai lagi di " +
                    "episode berikutnya.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        } else if (embedded.isNotEmpty()) {
            Text(
                text = "Subtitle bawaan mengikuti ukuran dan posisi di atas. Sinkronisasi waktu " +
                    "hanya tersedia untuk file subtitle eksternal.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun SubtitleChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) playerAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) playerAccent else TextPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = subtitle, color = TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = playerAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun ColumnScope.AudioTab(
    options: List<AudioOption>,
    selected: AudioOption?,
    onSelect: (AudioOption?) -> Unit,
    preset: EqPreset,
    onPreset: (EqPreset) -> Unit,
    bands: List<Int>,
    onBand: (index: Int, level: Int) -> Unit,
    boost: Int,
    onBoost: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Track audio", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        AudioRow(
            title = "Otomatis",
            subtitle = "Ikuti track utama file",
            selected = selected == null,
            onClick = { onSelect(null) },
        )
        options.forEach { option ->
            AudioRow(
                title = option.label,
                subtitle = "Track ${option.trackIndex + 1}",
                selected = selected?.let { it.label == option.label && it.trackIndex == option.trackIndex } == true,
                onClick = { onSelect(option) },
            )
        }
        if (options.isEmpty()) {
            Text(
                text = "File ini belum memuat track audio yang terbaca.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("Preset equalizer", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        EqPreset.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (preset == item) playerAccent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                            )
                            .border(
                                1.dp,
                                if (preset == item) playerAccent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onPreset(item) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = item.label,
                            color = if (preset == item) playerAccent else TextPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.badge,
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (preset == EqPreset.CUSTOM) {
            Text("Band kustom", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            val maxDb = EqPreset.CUSTOM_MAX_DB
            EqPreset.CUSTOM_BANDS.forEachIndexed { index, label ->
                val level = bands.getOrElse(index) { 0 }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = label,
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(34.dp),
                    )
                    PlayerScrubber(
                        value = (level + maxDb).toFloat(),
                        duration = (maxDb * 2).toFloat(),
                        onScrub = { onBand(index, it.roundToInt() - maxDb) },
                        onScrubFinished = {},
                        modifier = Modifier.weight(1f),
                        activeColor = playerAccent,
                        thumbColor = playerAccent,
                        contentDescription = "Band $label",
                        stateDescription = "$level dB",
                    )
                    Text(
                        text = if (level > 0) "+$level" else "$level",
                        color = if (level != 0) playerAccent else TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(30.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "−12 sampai +12 dB per band, disimpan untuk episode berikutnya.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Rata",
                    color = playerAccent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable { EqPreset.CUSTOM_BANDS.indices.forEach { onBand(it, 0) } }
                        .padding(4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Loudness boost",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$boost%",
                color = if (boost > 100) playerAccent else TextSecondary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        // Same scrubber as the seek bar, so both sliders feel identical.
        PlayerScrubber(
            value = (boost - 100).toFloat(),
            duration = 50f,
            onScrub = { onBoost(100 + it.roundToInt().coerceIn(0, 50)) },
            onScrubFinished = {},
            activeColor = playerAccent,
            thumbColor = playerAccent,
            contentDescription = "Loudness boost",
            stateDescription = "$boost%",
        )
        Text(
            text = "Hingga +150% untuk dialog pelan. Boost di atas 100% menambah gain " +
                "audio dan bisa memotong suara keras; preset EQ diterapkan lewat audio session ExoPlayer.",
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
internal fun AudioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) playerAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) playerAccent else TextPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = subtitle, color = TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = playerAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun ColumnScope.SettingsTab(
    speed: Float,
    onSpeed: (Float) -> Unit,
    heights: List<Int>,
    qualityHeight: Int,
    onQuality: (Int) -> Unit,
    subtitleSummary: String,
    audioSummary: String,
    onTab: (PanelTab) -> Unit,
    theme: PlayerTheme,
    onTheme: (PlayerTheme) -> Unit,
    backgroundPlay: Boolean,
    onMessage: (String) -> Unit,
    onBackgroundPlay: () -> Unit,
    sleepMinutes: Int,
    sleepRemainingMs: Long,
    onSleep: (Int) -> Unit,
    dndActive: Boolean,
    onDnd: () -> Unit,
    resizeMode: Int,
    onResize: (Int) -> Unit,
) {
    // One section opens at a time: the panel stays a short list of rows that
    // shows the current value, like the reference design, instead of a wall of
    // chips the user has to scroll past.
    var expanded by remember { mutableStateOf<SettingsSection?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SettingRow(
            icon = Icons.Rounded.HighQuality,
            title = "Kualitas video",
            value = if (qualityHeight > 0) "${qualityHeight}p" else "Auto",
            expanded = expanded == SettingsSection.QUALITY,
            onClick = {
                expanded = if (expanded == SettingsSection.QUALITY) null else SettingsSection.QUALITY
            },
        )
        if (expanded == SettingsSection.QUALITY) {
            val qualityOptions = listOf(0) + heights
            qualityOptions.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { height ->
                        GridChip(
                            text = if (height == 0) "Auto" else "${height}p",
                            selected = qualityHeight == height,
                            onClick = { onQuality(height) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (heights.size <= 1) {
                Text(
                    text = "File lokal umumnya hanya punya satu resolusi; pilihan mengikuti track " +
                        "yang tersedia.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        SettingRow(
            icon = Icons.Rounded.Speed,
            title = "Kecepatan putaran",
            value = speedLabel(speed),
            expanded = expanded == SettingsSection.SPEED,
            onClick = {
                expanded = if (expanded == SettingsSection.SPEED) null else SettingsSection.SPEED
            },
        )
        if (expanded == SettingsSection.SPEED) {
            PlaybackSpeeds.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { value ->
                        GridChip(
                            text = speedLabel(value),
                            selected = speed == value,
                            onClick = { onSpeed(value) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        SettingRow(
            icon = Icons.Rounded.AspectRatio,
            title = "Mode tampilan",
            value = resizeLabel(resizeMode),
            expanded = expanded == SettingsSection.RATIO,
            onClick = {
                expanded = if (expanded == SettingsSection.RATIO) null else SettingsSection.RATIO
            },
        )
        if (expanded == SettingsSection.RATIO) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ResizeModes.forEach { (mode, label) ->
                    GridChip(
                        text = label,
                        selected = resizeMode == mode,
                        onClick = { onResize(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        SettingRow(
            icon = Icons.Rounded.ClosedCaption,
            title = "Subtitle / CC",
            value = subtitleSummary,
            onClick = { onTab(PanelTab.SUBTITLE) },
        )
        SettingRow(
            icon = Icons.Rounded.GraphicEq,
            title = "Track audio",
            value = audioSummary,
            onClick = { onTab(PanelTab.AUDIO) },
        )
        ThemeSettingRow(theme = theme, onTheme = onTheme)
        Spacer(Modifier.height(4.dp))
        UtilityCard(
            icon = Icons.Rounded.Headphones,
            title = "Background play",
            value = if (backgroundPlay) "Audio tetap berbunyi" else "Video dijeda saat keluar",
            active = backgroundPlay,
            onClick = onBackgroundPlay,
        )
        if (backgroundPlay) {
            SystemOptimizationHint(
                title = "Izin latar untuk background play",
                reason = "Agar audio tetap berbunyi saat layar mati atau aplikasi " +
                    "ditinggalkan tanpa ditunda penghemat baterai.",
                onMessage = onMessage,
            )
        }
        SettingRow(
            icon = Icons.Rounded.Bedtime,
            title = "Sleep timer",
            value = if (sleepMinutes <= 0) {
                "Mati"
            } else {
                "${sleepLabel(sleepMinutes)} • ${formatTime(sleepRemainingMs)}"
            },
            active = sleepMinutes > 0,
            expanded = expanded == SettingsSection.SLEEP,
            onClick = {
                expanded = if (expanded == SettingsSection.SLEEP) null else SettingsSection.SLEEP
            },
        )
        if (expanded == SettingsSection.SLEEP) {
            SleepPresets.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { minutes ->
                        GridChip(
                            text = if (minutes <= 0) "Mati" else "${minutes}m",
                            selected = sleepMinutes == minutes,
                            onClick = { onSleep(minutes) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Durasi sendiri",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
                PlayerCircleButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Kurangi 5 menit",
                    size = 28.dp,
                    iconSize = 15.dp,
                    touchSize = 34.dp,
                    onClick = {
                        onSleep(
                            if (sleepMinutes <= 0) {
                                0
                            } else {
                                (sleepMinutes - SLEEP_STEP_MINUTES).coerceAtLeast(0)
                            },
                        )
                    },
                )
                Text(
                    text = if (sleepMinutes <= 0) "Mati" else "${sleepMinutes} mnt",
                    color = if (sleepMinutes > 0) playerAccent else TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.widthIn(min = 52.dp),
                    textAlign = TextAlign.Center,
                )
                PlayerCircleButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Tambah 5 menit",
                    size = 28.dp,
                    iconSize = 15.dp,
                    touchSize = 34.dp,
                    onClick = {
                        onSleep(
                            if (sleepMinutes <= 0) {
                                SLEEP_MIN_MINUTES
                            } else {
                                (sleepMinutes + SLEEP_STEP_MINUTES)
                                    .coerceAtMost(SLEEP_MAX_MINUTES)
                            },
                        )
                    },
                )
            }
            Text(
                text = "Pilih 5–$SLEEP_MAX_MINUTES menit. Mengganti durasi menghitung ulang " +
                    "sisa waktu dari awal; pill Timer di bar atas juga berganti cepat.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        UtilityCard(
            icon = Icons.Rounded.DoNotDisturbOn,
            title = "Cinema DND",
            value = if (dndActive) "Notifikasi melayang ditahan" else "Notifikasi normal",
            active = dndActive,
            onClick = onDnd,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Background play berjalan lewat layanan media foreground saat aplikasi " +
                "di rumah atau layar mati; menggeser aplikasi keluar dari Recents " +
                "menghentikan pemutaran. Tahan lama tombol CC atau Audio di dek bawah " +
                "untuk membuka opsi lengkap. Pada perangkat dengan penghemat agresif, izin " +
                "baterai di atas tetap diperlukan.",
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/** Sections that open their chips inline inside the settings list. */
internal enum class SettingsSection { QUALITY, SPEED, RATIO, SLEEP }

/**
 * One settings entry: icon, label, current value and a chevron that turns down
 * when the chips underneath are open. Rows without [expanded] navigate instead.
 */
@Composable
internal fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    expanded: Boolean = false,
    active: Boolean = false,
) {
    val accent = playerAccent
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) accent.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = TextPrimary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 104.dp),
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier
                .padding(start = 2.dp)
                .size(16.dp)
                .graphicsLayer { rotationZ = if (expanded) 90f else 0f },
        )
    }
}

/** Theme swatches: the three accent pairs of [PlayerTheme], set in one tap. */
@Composable
internal fun ThemeSettingRow(
    theme: PlayerTheme,
    onTheme: (PlayerTheme) -> Unit,
) {
    val accent = playerAccent
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Tema player",
            color = TextPrimary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        PlayerTheme.entries.forEach { entry ->
            val selected = entry == theme
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onTheme(entry) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 20.dp else 15.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(entry.accent, entry.secondary)))
                        .then(
                            if (selected) {
                                Modifier.border(1.5.dp, Color.White, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
    }
}


@Composable
internal fun UtilityCard(
    icon: ImageVector,
    title: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) playerAccent.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                if (active) playerAccent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) playerAccent else TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
            Text(text = value, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        }
        Text(
            text = if (active) "AKTIF" else "OFF",
            color = if (active) playerAccent else TextMuted,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Round colour dot with a 44dp touch target; the label is read by TalkBack. */
@Composable
internal fun SubtitleColorSwatch(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accentColor = LocalPlayerAccent.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(onClickLabel = "Warna $label", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentColor else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(50),
                ),
        )
    }
}
