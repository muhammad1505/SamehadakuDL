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


@Composable
internal fun GridChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (selected) playerAccent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                )
                .border(
                    1.dp,
                    if (selected) playerAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.08f),
                    RoundedCornerShape(9.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                // A chip that cannot be picked is dimmed instead of looking tappable.
                color = when {
                    !enabled -> TextSecondary.copy(alpha = 0.45f)
                    selected -> playerAccent
                    else -> TextPrimary
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

/** Rounded glass circle used by the top bar, ticker row and transport. */
@Composable
internal fun PlayerCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color.White,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    touchSize: Dp = 46.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val accent = playerAccent
    val gesture = if (onLongClick != null) {
        Modifier.pressableCombined(
            pressedScale = 0.92f,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.pressable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
    }
    Box(
        modifier = modifier
            .then(gesture)
            .defaultMinSize(minWidth = touchSize, minHeight = touchSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (active) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f),
                )
                .border(
                    width = 1.dp,
                    color = if (active) accent.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.10f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> tint.copy(alpha = 0.35f)
                    active -> accent
                    else -> tint
                },
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Labelled glass pill for the deck and the top bar. [value] shows a short mode
 * next to the label (decoder badge, episode count, EQ preset) and the whole
 * pill tints with the player accent when [active].
 */
@Composable
internal fun PlayerPillButton(
    icon: ImageVector,
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    active: Boolean = false,
    height: Dp = 34.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val accent = playerAccent
    val shape = RoundedCornerShape(11.dp)
    val gesture = if (onLongClick != null) {
        Modifier.pressableCombined(
            pressedScale = 0.94f,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.pressable(pressedScale = 0.94f, onClick = onClick)
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .then(gesture),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(height)
                .clip(shape)
                .background(
                    if (active) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                )
                .border(
                    width = 1.dp,
                    color = if (active) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                    shape = shape,
                )
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) accent else Color.White,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = text,
                color = if (active) accent else Color.White.copy(alpha = 0.95f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (value != null) {
                Text(
                    text = value,
                    color = if (active) accent else TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Gradient play/pause disc at the centre of the deck, as in the reference. */
@Composable
internal fun PlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val accent = playerAccent
    val secondary = playerAccentSecondary
    Box(
        modifier = Modifier
            .pressable(pressedScale = 0.92f, onClick = onClick)
            .size(50.dp)
            .shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = accent.copy(alpha = 0.55f),
                spotColor = secondary.copy(alpha = 0.45f),
            )
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent, secondary)))
            .border(1.dp, Color.White.copy(alpha = 0.32f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Jeda" else "Putar",
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
    }
}

/** Previous, ±10s, play and next; centred in landscape, full row in portrait. */
@Composable
internal fun PlayerTransport(
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
) {
    Row(
        modifier = modifier,
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerCircleButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = "Episode sebelumnya",
            onClick = onPrevious,
            enabled = hasPrevious,
            size = 34.dp,
            iconSize = 20.dp,
            touchSize = 44.dp,
        )
        PlayerCircleButton(
            icon = Icons.Rounded.Replay10,
            contentDescription = "Mundur 10 detik",
            onClick = onRewind,
            size = 40.dp,
            iconSize = 22.dp,
            touchSize = 44.dp,
        )
        PlayButton(isPlaying = isPlaying, onClick = onPlayPause)
        PlayerCircleButton(
            icon = Icons.Rounded.Forward10,
            contentDescription = "Maju 10 detik",
            onClick = onForward,
            size = 40.dp,
            iconSize = 22.dp,
            touchSize = 44.dp,
        )
        PlayerCircleButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = "Episode berikutnya",
            onClick = onNext,
            enabled = hasNext,
            size = 34.dp,
            iconSize = 20.dp,
            touchSize = 44.dp,
        )
    }
}

/** Mute toggle plus a slim slider for the media stream, landscape only. */
@Composable
internal fun VolumeControl(
    level: Float,
    muted: Boolean,
    onMute: () -> Unit,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = playerAccent
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        PlayerCircleButton(
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (muted) "Nyalakan suara" else "Bisukan suara",
            onClick = onMute,
            tint = if (muted) TextSecondary else Color.White,
            size = 30.dp,
            iconSize = 17.dp,
            touchSize = 38.dp,
        )
        PlayerScrubber(
            value = (level * 100f).coerceIn(0f, 100f),
            duration = 100f,
            onScrub = onVolume,
            onScrubFinished = {},
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 2.dp),
            trackColor = Color.White.copy(alpha = 0.22f),
            activeColor = accent,
            thumbColor = accent,
            trackHeight = 3.dp,
            thumbRadius = 4.dp,
            touchHeight = 34.dp,
            contentDescription = "Volume media",
            stateDescription = "${(level * 100).roundToInt()}%",
        )
    }
}

/** One labelled action in the landscape rail. */
@Composable
internal fun RailAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val accent = playerAccent
    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(13.dp))
            .pressable(pressedScale = 0.92f, onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color.White,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) accent else Color.White.copy(alpha = 0.88f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Row inside the overflow menu; [value] shows the current state on the right. */
@Composable
internal fun MenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    value: String? = null,
    active: Boolean = false,
) {
    val accent = playerAccent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else TextSecondary,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = TextPrimary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Text(
                text = value,
                color = if (active) accent else TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

/** Small resolution badge next to the title (for example 720p or 1080p). */
@Composable
internal fun QualityBadge(label: String) {
    val accent = playerAccent
    val shape = RoundedCornerShape(5.dp)
    Text(
        text = label,
        color = accent,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}
