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


internal const val SEEK_STEP_MS = 10_000L
internal const val SEEK_SWIPE_MS = 90_000f
internal const val AUTO_NEXT_SECONDS = 5
internal const val MAX_SUBTITLE_SYNC_MS = 5_000L
internal const val HUD_HIDE_DELAY_MS = 3_000L
internal val PanelWidth = 285.dp

internal val PlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
internal val ResizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "FIT",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "ZOOM",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "FILL",
)
internal val SubtitleSizes = listOf(0.85f to "S", 1f to "M", 1.3f to "L")

internal enum class PanelTab(val label: String, val icon: ImageVector) {
    EPISODES("Eps", Icons.AutoMirrored.Rounded.PlaylistPlay),
    SERVER("Server", Icons.Rounded.Dns),
    SUBTITLE("CC", Icons.Rounded.ClosedCaption),
    AUDIO("Audio", Icons.Rounded.GraphicEq),
    SETTINGS("Setelan", Icons.Rounded.Settings),
}

/** Both files and streams have an episode playlist; streams add the host picker. */
internal val LocalPanelTabs =
    listOf(PanelTab.EPISODES, PanelTab.SUBTITLE, PanelTab.AUDIO, PanelTab.SETTINGS)
internal val StreamPanelTabs =
    listOf(PanelTab.EPISODES, PanelTab.SERVER, PanelTab.SUBTITLE, PanelTab.AUDIO, PanelTab.SETTINGS)

/** Sleep timer choices in minutes; 0 is off. The chips and the pill share them. */
internal val SleepPresets = listOf(0, 15, 30, 45, 60, 90, 120)
internal const val SLEEP_MIN_MINUTES = 5
internal const val SLEEP_MAX_MINUTES = 180
internal const val SLEEP_STEP_MINUTES = 5

internal fun sleepLabel(minutes: Int): String =
    if (minutes <= 0) "Mati" else "$minutes mnt"

/** Next preset above the current value, wrapping back to off. */
internal fun nextSleepMinutes(minutes: Int): Int =
    SleepPresets.firstOrNull { it > minutes } ?: 0

internal enum class SubtitleMode { AUTO, OFF, EMBEDDED, EXTERNAL }

internal data class SubtitleTrackOption(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
    val id: String?,
    val language: String? = null,
    val codec: String? = null,
    val isDefault: Boolean = false,
) {
    /** Short metadata line shown under the track name in the subtitle tab. */
    val metadata: String
        get() = listOfNotNull(
            "Softsub",
            codec,
            language,
            "Bawaan".takeIf { isDefault },
        ).joinToString(" • ")
}

internal enum class LevelKind { BRIGHTNESS, VOLUME }

internal data class LevelOverlay(val kind: LevelKind, val value: Float)

internal data class SeekPreview(val targetMs: Long, val deltaMs: Long)

internal data class PlayerBanner(
    val icon: ImageVector,
    val title: String,
    val message: String,
)

internal data class AudioOption(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
)

internal enum class DragAxis { NONE, SEEK, BRIGHTNESS, VOLUME }

/** How long the landscape entrance holds before rotation follows the sensor. */
internal const val LANDSCAPE_START_MS = 1_500L
