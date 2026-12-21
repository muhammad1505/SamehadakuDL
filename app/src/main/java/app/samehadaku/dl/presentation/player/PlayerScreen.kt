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

private const val SEEK_STEP_MS = 10_000L
private const val SEEK_SWIPE_MS = 90_000f
private const val AUTO_NEXT_SECONDS = 5
private const val MAX_SUBTITLE_SYNC_MS = 5_000L
private const val HUD_HIDE_DELAY_MS = 3_000L
private val PanelWidth = 285.dp

private val PlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val ResizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "FIT",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "ZOOM",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "FILL",
)
private val SubtitleSizes = listOf(0.85f to "S", 1f to "M", 1.3f to "L")

private enum class PanelTab(val label: String, val icon: ImageVector) {
    EPISODES("Eps", Icons.AutoMirrored.Rounded.PlaylistPlay),
    SERVER("Server", Icons.Rounded.Dns),
    SUBTITLE("CC", Icons.Rounded.ClosedCaption),
    AUDIO("Audio", Icons.Rounded.GraphicEq),
    SETTINGS("Setelan", Icons.Rounded.Settings),
}

/** Both files and streams have an episode playlist; streams add the host picker. */
private val LocalPanelTabs =
    listOf(PanelTab.EPISODES, PanelTab.SUBTITLE, PanelTab.AUDIO, PanelTab.SETTINGS)
private val StreamPanelTabs =
    listOf(PanelTab.EPISODES, PanelTab.SERVER, PanelTab.SUBTITLE, PanelTab.AUDIO, PanelTab.SETTINGS)

/** Sleep timer choices in minutes; 0 is off. The chips and the pill share them. */
private val SleepPresets = listOf(0, 15, 30, 45, 60, 90, 120)
private const val SLEEP_MIN_MINUTES = 5
private const val SLEEP_MAX_MINUTES = 180
private const val SLEEP_STEP_MINUTES = 5

private fun sleepLabel(minutes: Int): String =
    if (minutes <= 0) "Mati" else "$minutes mnt"

/** Next preset above the current value, wrapping back to off. */
private fun nextSleepMinutes(minutes: Int): Int =
    SleepPresets.firstOrNull { it > minutes } ?: 0

private enum class SubtitleMode { AUTO, OFF, EMBEDDED, EXTERNAL }

private data class SubtitleTrackOption(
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

private enum class LevelKind { BRIGHTNESS, VOLUME }

private data class LevelOverlay(val kind: LevelKind, val value: Float)

private data class SeekPreview(val targetMs: Long, val deltaMs: Long)

private data class PlayerBanner(
    val icon: ImageVector,
    val title: String,
    val message: String,
)

private data class AudioOption(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
)

private enum class DragAxis { NONE, SEEK, BRIGHTNESS, VOLUME }

/** How long the landscape entrance holds before rotation follows the sensor. */
private const val LANDSCAPE_START_MS = 1_500L

/**
 * Full-screen internal player.
 *
 * The chrome follows one control deck: a top bar with the back button, title,
 * resolution badge, speed, subtitles, settings and the overflow menu; then a
 * timeline row with position / duration, the seek track, the decoder badge and
 * the fit mode; and finally a row with the quick actions, the transport and —
 * in landscape — the volume slider. On phones held sideways the labelled lock,
 * PiP, screenshot and DND buttons sit in a rail on the left; portrait keeps
 * them in the overflow menu. Quality, speed, ratio, subtitle, audio, theme,
 * sleep timer and background play sit in the top bar on landscape and in the
 * overflow menu everywhere, with the full explanations in the settings panel,
 * which slides in from the right in landscape and from the bottom in portrait.
 * The picture
 * always fills the window, opens in landscape and then follows the sensor, so
 * there is no fullscreen toggle. A feature that is not in its default state
 * marks its button with the player accent, and the banner in the middle of the
 * screen says what the last switch did.
 *
 * Gestures: vertical drag on the left half sets brightness, on the right half
 * sets system volume, horizontal drag scrubs with a time preview, single tap
 * toggles the HUD and double tap on either side seeks ±10 seconds. Screen lock
 * disables every touch apart from the unlock capsule.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    /** Opens the site's own embed player when no download host can play. */
    onOpenSitePlayer: (String) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val preferences = remember(context) { PlayerPreferences(context) }
    val pipSupported = remember(context) { PlayerPip.isSupported(context) }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var decoderMode by remember { mutableStateOf(DecoderMode.from(preferences.decoderMode)) }
    val exoPlayer = remember(decoderMode) { buildPlayer(context, decoderMode) }
    val playerViewRef = remember { mutableStateOf<PlayerView?>(null) }
    val audioEffects = remember { PlayerAudioEffects() }

    // Hand the player to the foreground media service; this is what keeps audio
    // alive in the background and lets PiP/the notification drive playback.
    LaunchedEffect(exoPlayer) {
        PlaybackEngine.register(context, exoPlayer)
    }

    var speed by remember { mutableFloatStateOf(preferences.speed) }
    var resizeMode by remember { mutableIntStateOf(preferences.resizeMode) }
    var eqPreset by remember {
        mutableStateOf(EqPreset.entries.firstOrNull { it.name == preferences.eqPreset } ?: EqPreset.NORMAL)
    }
    var boostPercent by remember { mutableIntStateOf(preferences.loudnessBoost) }
    var eqBands by remember { mutableStateOf(EqPreset.parseBands(preferences.eqCustomBands)) }
    var backgroundPlay by remember { mutableStateOf(preferences.backgroundPlay) }
    var subtitleSize by remember { mutableFloatStateOf(preferences.subtitleSize) }
    // Extra lift above the default line, as a fraction of the screen height.
    var subtitleBottom by remember { mutableFloatStateOf(preferences.subtitleBottom) }
    var subtitleSyncMs by remember { mutableLongStateOf(preferences.subtitleSyncMs) }
    var subtitleFont by remember { mutableStateOf(SubtitleFont.fromId(preferences.subtitleFont)) }
    var subtitleColor by remember { mutableIntStateOf(preferences.subtitleColor) }
    var subtitleOutline by remember { mutableStateOf(preferences.subtitleOutline) }
    var subtitleBackground by remember { mutableStateOf(preferences.subtitleBackground) }
    // The player keeps its own accent palette so the cinema chrome can follow
    // the reference design without touching the brand cyan of the rest of the app.
    var playerTheme by remember {
        mutableStateOf(
            PlayerTheme.entries.firstOrNull { it.name == preferences.playerTheme } ?: PlayerTheme.NEON,
        )
    }
    val accent = playerTheme.accent
    var menuOpen by remember { mutableStateOf(false) }

    var playerError by remember { mutableStateOf<String?>(null) }
    var decoderFallbackTried by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var screenVisible by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
    var loadedUri by remember { mutableStateOf<Uri?>(null) }
    var loadedPlaybackId by remember { mutableIntStateOf(-1) }
    var loadedIdentity by remember { mutableStateOf<String?>(null) }
    var pendingResumeCheckMs by remember { mutableLongStateOf(-1L) }
    var pendingResumePlayWhenReady by remember { mutableStateOf(true) }
    var pendingResumeMs by remember { mutableLongStateOf(-1L) }
    var pendingPlayWhenReady by remember { mutableStateOf<Boolean?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    // Tapping the time switches between "pos / durasi" and "sisa waktu / durasi".
    var showRemaining by remember { mutableStateOf(false) }
    var unlockVisible by remember { mutableStateOf(false) }
    var unlockToken by remember { mutableIntStateOf(0) }
    var panelTab by remember { mutableStateOf<PanelTab?>(null) }
    var lastPanelTab by remember { mutableStateOf(PanelTab.EPISODES) }
    // Streams keep the episode playlist and add the server picker next to it.
    val panelTabs = if (state.isStream) StreamPanelTabs else LocalPanelTabs
    val activePanelTab = (panelTab ?: lastPanelTab).takeIf { it in panelTabs } ?: panelTabs.first()
    var banner by remember { mutableStateOf<PlayerBanner?>(null) }
    var bannerToken by remember { mutableIntStateOf(0) }
    var screenshotToken by remember { mutableIntStateOf(0) }
    var screenshotSaving by remember { mutableStateOf(false) }
    var levelOverlay by remember { mutableStateOf<LevelOverlay?>(null) }
    var seekPreview by remember { mutableStateOf<SeekPreview?>(null) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(0L) }
    var autoNextCancelled by remember { mutableStateOf(false) }
    var autoNextCountdown by remember { mutableIntStateOf(-1) }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var sleepRemainingMs by remember { mutableLongStateOf(0L) }

    var audioOptions by remember { mutableStateOf<List<AudioOption>>(emptyList()) }
    var selectedAudio by remember { mutableStateOf<AudioOption?>(null) }
    var videoHeights by remember { mutableStateOf<List<Int>>(emptyList()) }
    var qualityHeight by remember { mutableIntStateOf(0) }

    var subtitleUri by remember { mutableStateOf<Uri?>(null) }
    var subtitleLabel by remember { mutableStateOf<String?>(null) }
    var subtitleCues by remember { mutableStateOf<List<TextCue>>(emptyList()) }
    // Softsub text read from the player instead of letting Media3 paint it:
    // the parsers always set Cue.line, so Media3's own position settings are
    // ignored and the app's text layer would have no control over the caption.
    var embeddedCueText by remember { mutableStateOf("") }
    var subtitleLoading by remember { mutableStateOf(false) }
    var subtitleMode by remember { mutableStateOf(SubtitleMode.AUTO) }
    var embeddedSubtitles by remember { mutableStateOf<List<SubtitleTrackOption>>(emptyList()) }
    var selectedEmbeddedSubtitle by remember { mutableStateOf<SubtitleTrackOption?>(null) }

    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f,
        )
    }
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    // Mirrors the media stream so the deck slider shows the real level, including
    // changes made with the hardware keys or the brightness/volume drag gesture.
    var volumeLevel by remember {
        mutableFloatStateOf(
            if (maxVolume <= 0) {
                0f
            } else {
                audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
            },
        )
    }
    var lastAudibleVolume by remember { mutableFloatStateOf(0.5f) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val dnd = remember(context) { DoNotDisturb(context) }
    var dndActive by remember { mutableStateOf(dnd.isActive()) }
    var dndPending by remember { mutableStateOf(false) }
    var dndGranted by remember { mutableStateOf(dnd.hasAccess()) }

    fun showBanner(icon: ImageVector, title: String, message: String) {
        banner = PlayerBanner(icon, title, message)
        bannerToken++
    }

    fun setSleepTimer(minutes: Int) {
        sleepMinutes = minutes.coerceIn(0, SLEEP_MAX_MINUTES)
        if (sleepMinutes <= 0) {
            showBanner(Icons.Rounded.Timer, "Sleep timer mati", "Tidak ada jeda otomatis")
        } else {
            showBanner(
                Icons.Rounded.Bedtime,
                "Sleep timer: ${sleepLabel(sleepMinutes)}",
                "Pemutaran dijeda otomatis saat waktu habis",
            )
        }
    }

    fun setBrightness(value: Float) {
        val window = activity?.window ?: return
        val clamped = value.coerceIn(0.01f, 1f)
        val attributes = window.attributes
        attributes.screenBrightness = clamped
        window.attributes = attributes
        brightness = clamped
    }

    fun volumeFraction(): Float =
        if (maxVolume <= 0) 0f else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume

    fun setVolume(value: Float) {
        val target = (value.coerceIn(0f, 1f) * maxVolume).roundToInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        volumeLevel = if (maxVolume <= 0) 0f else target.toFloat() / maxVolume
    }

    fun toggleMute() {
        if (volumeLevel > 0f) {
            lastAudibleVolume = volumeLevel
            setVolume(0f)
        } else {
            setVolume(lastAudibleVolume.coerceAtLeast(0.15f))
        }
    }

    fun seekTo(targetMs: Long) {
        val duration = exoPlayer.duration
        val target = if (duration > 0L) targetMs.coerceIn(0L, duration) else targetMs.coerceAtLeast(0L)
        exoPlayer.seekTo(target)
        positionMs = target
    }

    fun openEntry(index: Int) {
        panelTab = null
        if (state.isStream) {
            if (index !in state.streamEpisodes.indices || index == state.streamIndex) return
            viewModel.playStreamEpisode(index, exoPlayer.currentPosition)
        } else {
            if (index !in state.entries.indices || index == state.index) return
            viewModel.playIndex(index, exoPlayer.currentPosition)
        }
        ended = false
        autoNextCancelled = false
        // A pending decoder fallback belongs to the episode being left.
        pendingResumeMs = -1L
        pendingPlayWhenReady = null
        // An automatic software fallback covers only the file that failed; the
        // next episode starts with the decoder the user picked again.
        val chosen = DecoderMode.from(preferences.decoderMode)
        if (decoderMode != chosen) decoderMode = chosen
        subtitleUri = null
        subtitleLabel = null
        subtitleCues = emptyList()
        embeddedCueText = ""
        subtitleMode = SubtitleMode.AUTO
        selectedEmbeddedSubtitle = null
        selectedAudio = null
        // The old media item's track overrides cannot apply to the next file.
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        controlsVisible = true
    }

    /** Moves one episode forward or backward in the current list (local or stream). */
    fun stepEntry(delta: Int) {
        val currentIndex = if (state.isStream) state.streamIndex else state.index
        openEntry(currentIndex + delta)
    }

    fun replay() {
        autoNextCancelled = true
        ended = false
        seekTo(0L)
        exoPlayer.play()
    }

    /**
     * Track groups and overrides belong to a single ExoPlayer instance. After a
     * decoder switch the replacement must start from its own embedded defaults
     * instead of selections that point at the player that was just released.
     */
    fun resetTrackStateForNewPlayer() {
        // The override holds a TrackGroup from the old player; default to Auto
        // so the new player picks the embedded track again.
        if (subtitleMode == SubtitleMode.EMBEDDED) {
            subtitleMode = SubtitleMode.AUTO
        }
        // Track groups belong to the old player, so the lists start empty on the
        // replacement instead of offering stale selections.
        selectedEmbeddedSubtitle = null
        selectedAudio = null
        embeddedCueText = ""
        audioOptions = emptyList()
        embeddedSubtitles = emptyList()
        videoHeights = emptyList()
    }

    fun cycleDecoder() {
        pendingResumeMs = exoPlayer.currentPosition
        pendingPlayWhenReady = exoPlayer.playWhenReady
        resetTrackStateForNewPlayer()
        val next = decoderMode.next()
        decoderMode = next
        preferences.decoderMode = next.name
        controlsVisible = true
        showBanner(Icons.Rounded.Memory, "Dekoder ${next.label}", next.description)
    }

    fun setEq(preset: EqPreset) {
        eqPreset = preset
        preferences.eqPreset = preset.name
        showBanner(Icons.Rounded.GraphicEq, "Audio ${preset.label}", preset.description)
    }

    fun selectAudio(option: AudioOption?) {
        selectedAudio = option
        exoPlayer.trackSelectionParameters = if (option == null) {
            exoPlayer.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .build()
        } else {
            exoPlayer.trackSelectionParameters.buildUpon()
                .setOverrideForType(TrackSelectionOverride(option.group, option.trackIndex))
                .build()
        }
        showBanner(
            Icons.Rounded.GraphicEq,
            "Track audio",
            option?.label ?: "Otomatis mengikuti file",
        )
    }

    fun setQuality(height: Int) {
        qualityHeight = height
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(
                Int.MAX_VALUE,
                if (height > 0) height else Int.MAX_VALUE,
            )
            .build()
        showBanner(
            Icons.Rounded.HighQuality,
            "Kualitas: ${if (height > 0) "${height}p" else "Auto"}",
            if (height > 0) "Batas resolusi ${height}p" else "Mengikuti resolusi terbaik file",
        )
    }

    fun selectEmbeddedSubtitle(option: SubtitleTrackOption) {
        subtitleUri = null
        subtitleLabel = null
        subtitleCues = emptyList()
        selectedEmbeddedSubtitle = option
        subtitleMode = SubtitleMode.EMBEDDED
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(option.group, option.trackIndex))
            .build()
        showBanner(
            Icons.Rounded.ClosedCaption,
            "Subtitle ${option.label}",
            option.metadata,
        )
    }

    fun disableSubtitles() {
        subtitleUri = null
        subtitleLabel = null
        subtitleCues = emptyList()
        selectedEmbeddedSubtitle = null
        subtitleMode = SubtitleMode.OFF
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        showBanner(
            Icons.Rounded.ClosedCaption,
            "Subtitle dimatikan",
            "Tidak ada teks subtitle yang ditampilkan",
        )
    }

    fun useExternalSubtitle() {
        if (subtitleCues.isEmpty()) return
        selectedEmbeddedSubtitle = null
        subtitleMode = SubtitleMode.EXTERNAL
        showBanner(
            Icons.Rounded.ClosedCaption,
            "Subtitle file",
            subtitleLabel ?: "File eksternal",
        )
    }

    fun removeExternalSubtitle() {
        subtitleUri = null
        subtitleLabel = null
        subtitleCues = emptyList()
        selectedEmbeddedSubtitle = null
        subtitleMode = if (embeddedSubtitles.isNotEmpty()) SubtitleMode.AUTO else SubtitleMode.OFF
        showBanner(
            Icons.Rounded.ClosedCaption,
            "Subtitle file dilepas",
            if (subtitleMode == SubtitleMode.AUTO) {
                "Kembali ke trek bawaan video"
            } else {
                "File eksternal tidak lagi ditampilkan"
            },
        )
    }

    fun cycleEq() {
        val presets = EqPreset.entries
        setEq(presets[(presets.indexOf(eqPreset) + 1) % presets.size])
    }

    fun cycleSpeed() {
        val index = PlaybackSpeeds.indexOf(speed).takeIf { it >= 0 } ?: 0
        speed = PlaybackSpeeds[(index + 1) % PlaybackSpeeds.size]
        showBanner(
            Icons.Rounded.Speed,
            "Kecepatan ${speedLabel(speed)}",
            "Ketuk pill kecepatan lagi untuk mengganti, tahan untuk panel",
        )
    }

    fun cycleResize() {
        val index = ResizeModes.indexOfFirst { it.first == resizeMode }
        val (mode, label) = ResizeModes[((index + 1).coerceAtLeast(0)) % ResizeModes.size]
        resizeMode = mode
        showBanner(
            Icons.Rounded.AspectRatio,
            "Rasio $label",
            "Ketuk lagi untuk berpindah FIT, ZOOM, dan FILL",
        )
    }

    fun toggleSubtitles() {
        if (embeddedSubtitles.isEmpty() && subtitleCues.isEmpty()) {
            // Hardsub: nothing to toggle, so the click opens the file loader instead.
            panelTab = PanelTab.SUBTITLE
            showBanner(
                Icons.Rounded.ClosedCaption,
                "Hardsub",
                "Tidak ada trek teks, muat file subtitle di sini",
            )
            return
        }
        if (subtitleMode != SubtitleMode.OFF) {
            disableSubtitles()
            return
        }
        if (subtitleCues.isNotEmpty()) {
            useExternalSubtitle()
        } else {
            selectEmbeddedSubtitle(selectedEmbeddedSubtitle ?: embeddedSubtitles.first())
        }
    }

    fun toggleDnd() {
        when {
            dndActive -> {
                dnd.release()
                // Turning it off by hand also clears the memory, so the next
                // playback does not turn the filter on behind the user's back.
                dnd.wanted = false
                dndActive = false
                showBanner(Icons.Rounded.DoNotDisturbOn, "Jangan ganggu: mati", "Notifikasi kembali normal")
            }
            dnd.hasAccess() -> {
                dndActive = dnd.activate()
                dnd.wanted = dndActive
                dndGranted = dndActive
                showBanner(
                    Icons.Rounded.DoNotDisturbOn,
                    if (dndActive) "Cinema DND aktif" else "Jangan ganggu gagal aktif",
                    "Notifikasi, pesan, dan panggilan ditahan; alarm tetap berbunyi",
                )
            }
            else -> {
                dndPending = true
                showBanner(
                    Icons.Rounded.DoNotDisturbOn,
                    "Jangan ganggu",
                    "Izinkan akses kebijakan notifikasi di pengaturan",
                )
                dnd.requestAccess()
            }
        }
    }

    fun leave() {
        viewModel.onStop(
            exoPlayer.currentPosition,
            exoPlayer.duration.coerceAtLeast(0L),
            loadedIdentity,
        )
        onBack()
    }

    fun toggleLock() {
        locked = !locked
        controlsVisible = false
        panelTab = null
        unlockVisible = false
    }

    val screenshotPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            screenshotToken++
        } else {
            showBanner(
                Icons.Rounded.PhotoCamera,
                "Screenshot butuh izin",
                "Izinkan penyimpanan agar gambar bisa masuk galeri",
            )
        }
    }

    fun takeScreenshot() {
        if (screenshotSaving) return
        // Android 10+ writes screenshots through MediaStore without a runtime
        // permission. Android 8-9 still needs the legacy write grant.
        val needsLegacyPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            screenshotPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            screenshotToken++
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        subtitleUri = uri
    }

    BackHandler {
        when {
            locked -> locked = false
            menuOpen -> menuOpen = false
            panelTab != null -> panelTab = null
            else -> leave()
        }
    }

    LaunchedEffect(bannerToken) {
        if (banner != null) {
            delay(1_500)
            banner = null
        }
    }

    LaunchedEffect(screenshotToken) {
        if (screenshotToken == 0) return@LaunchedEffect
        val textureView = playerViewRef.value?.videoSurfaceView as? TextureView
        val bitmap = textureView?.bitmap
        if (bitmap == null) {
            showBanner(
                Icons.Rounded.PhotoCamera,
                "Screenshot belum siap",
                "Tunggu gambar video muncul lalu coba lagi",
            )
            return@LaunchedEffect
        }
        screenshotSaving = true
        val saved = try {
            withContext(Dispatchers.IO) {
                PlayerScreenshots.save(context, bitmap, state.title)
            }
        } finally {
            bitmap.recycle()
            screenshotSaving = false
        }
        if (saved != null) {
            showBanner(
                Icons.Rounded.PhotoCamera,
                "Screenshot tersimpan",
                PlayerScreenshots.GALLERY_PATH,
            )
        } else {
            showBanner(
                Icons.Rounded.PhotoCamera,
                "Screenshot gagal",
                "Penyimpanan tidak bisa ditulis",
            )
        }
    }

    LaunchedEffect(unlockToken) {
        if (unlockVisible) {
            delay(2_500)
            unlockVisible = false
        }
    }

    // Tell first-time viewers about the long press once; the pills look like
    // plain cycle buttons otherwise.
    LaunchedEffect(Unit) {
        if (!preferences.longPressHintSeen) {
            delay(900)
            showBanner(
                Icons.Rounded.Settings,
                "Tips kontrol",
                "Tahan pill CC atau Audio untuk opsi lengkap",
            )
            preferences.longPressHintSeen = true
        }
    }

    // Preferences persist so the next episode keeps the chosen look and sound.
    LaunchedEffect(resizeMode) { preferences.resizeMode = resizeMode }
    LaunchedEffect(playerTheme) { preferences.playerTheme = playerTheme.name }
    LaunchedEffect(exoPlayer, speed) {
        preferences.speed = speed
        // A decoder switch builds a new player, which starts at 1x.
        exoPlayer.setPlaybackSpeed(speed)
    }
    LaunchedEffect(subtitleSize) { preferences.subtitleSize = subtitleSize }
    LaunchedEffect(subtitleBottom) { preferences.subtitleBottom = subtitleBottom }
    LaunchedEffect(subtitleSyncMs) { preferences.subtitleSyncMs = subtitleSyncMs }
    LaunchedEffect(subtitleFont) { preferences.subtitleFont = subtitleFont.id }
    LaunchedEffect(subtitleColor) { preferences.subtitleColor = subtitleColor }
    LaunchedEffect(subtitleOutline) { preferences.subtitleOutline = subtitleOutline }
    LaunchedEffect(subtitleBackground) { preferences.subtitleBackground = subtitleBackground }
    LaunchedEffect(eqPreset, boostPercent, eqBands) {
        preferences.loudnessBoost = boostPercent
        preferences.eqCustomBands = eqBands.joinToString(",")
        audioEffects.apply(eqPreset, boostPercent, eqBands)
    }

    // The audio session id can arrive late (or be missed by the deprecated
    // callback), so retry while playing instead of leaving EQ/loudness detached.
    LaunchedEffect(exoPlayer, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            audioEffects.attach(exoPlayer.audioSessionId)
            delay(2_000L)
        }
    }

    // Some devices ship no equalizer in their audio HAL; say so once instead of
    // letting the preset pills look broken.
    LaunchedEffect(eqPreset, isPlaying) {
        if (eqPreset == EqPreset.NORMAL || !isPlaying) return@LaunchedEffect
        delay(3_000L)
        if (!audioEffects.hasEqualizer) {
            showBanner(
                Icons.Rounded.GraphicEq,
                "Equalizer tidak tersedia",
                "Perangkat ini tidak menyediakan efek EQ; boost volume tetap berjalan",
            )
        }
    }
    LaunchedEffect(backgroundPlay) { preferences.backgroundPlay = backgroundPlay }

    // Rebuild the media item when the episode changes or the decoder was
    // re-created; a decoder switch keeps the exact position.
    LaunchedEffect(exoPlayer, state.uri, state.playbackId, state.current?.fileName, state.index) {
        val videoUri = state.uri ?: return@LaunchedEffect
        val targetIdentity = state.mediaIdentity
        // A server switch always rebuilds the item: the same URL can come back with
        // different headers, and the pick must never leave the previous video on
        // screen. Only a decoder rebuild keeps the exact item.
        val sameItem = state.playbackId == loadedPlaybackId &&
            loadedUri == videoUri &&
            exoPlayer.mediaItemCount > 0
        val resumeFromPending = pendingResumeMs >= 0L
        val resume = when {
            sameItem -> exoPlayer.currentPosition
            resumeFromPending -> pendingResumeMs
            else -> state.resumeMs
        }
        pendingResumeMs = -1L
        val playAfterSetup = pendingPlayWhenReady ?: true
        pendingPlayWhenReady = null
        // A saved resume position is validated against the real media duration
        // once the player is ready. Deferring it avoids seeking past the end of a
        // replaced/shorter file, which would fire ENDED and mark it watched.
        val deferResume = !sameItem && !resumeFromPending && resume > 0L
        pendingResumePlayWhenReady = playAfterSetup
        pendingResumeCheckMs = if (deferResume) resume else -1L
        playerError = null
        decoderFallbackTried = false
        ended = false
        buffering = true
        autoNextCancelled = false
        // A new episode or server has its own tracks; keeping the previous
        // heights would keep advertising the old resolution until ExoPlayer
        // reports the new ones.
        if (!sameItem) videoHeights = emptyList()
        // Stay paused while the new item prepares so a deferred resume cannot
        // start playback from the beginning (or the end) before it is validated.
        exoPlayer.playWhenReady = false
        loadedUri = videoUri
        loadedPlaybackId = state.playbackId
        loadedIdentity = targetIdentity
        if (state.isStream) {
            exoPlayer.setStreamMediaItem(videoUri.toString(), state.streamHeaders)
        } else {
            exoPlayer.setMediaItem(MediaItem.fromUri(videoUri))
        }
        exoPlayer.prepare()
        // The video quality cap is part of the player's track parameters, so a
        // decoder switch builds a fresh player without it. Reapply after the new
        // media item is in place to keep the chosen resolution.
        if (qualityHeight > 0) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(Int.MAX_VALUE, qualityHeight)
                .build()
        }
        if (resume > 0L && !deferResume) exoPlayer.seekTo(resume)
        if (!deferResume) {
            // Switching decoder while paused must not start the video again.
            exoPlayer.playWhenReady = playAfterSetup
        }
    }

    // Embedded tracks are rendered by Media3; external files are rendered by
    // this screen so the sync stepper can shift their timing. Auto lets the
    // player pick the default embedded track.
    LaunchedEffect(exoPlayer, subtitleMode) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (subtitleMode == SubtitleMode.AUTO) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        }
        exoPlayer.trackSelectionParameters = builder
            .setTrackTypeDisabled(
                C.TRACK_TYPE_TEXT,
                subtitleMode == SubtitleMode.OFF || subtitleMode == SubtitleMode.EXTERNAL,
            )
            .build()
    }

    LaunchedEffect(subtitleUri) {
        val uri = subtitleUri
        if (uri == null) {
            subtitleCues = emptyList()
            subtitleLabel = null
            return@LaunchedEffect
        }
        subtitleLoading = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val name = DocumentFile.fromSingleUri(context, uri)?.name
                    ?: uri.lastPathSegment
                    ?: "subtitle"
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: error("File subtitle tidak bisa dibaca")
                name to parseSubtitleContent(name, text)
            }
        }
        subtitleLoading = false
        result.onSuccess { (name, cues) ->
            if (cues.isEmpty()) {
                subtitleUri = null
                subtitleCues = emptyList()
                subtitleMode = if (embeddedSubtitles.isNotEmpty()) {
                    SubtitleMode.AUTO
                } else {
                    SubtitleMode.OFF
                }
                showBanner(Icons.Rounded.ClosedCaption, "Subtitle kosong", "Format tidak dikenali atau tidak ada teks")
            } else {
                subtitleLabel = name
                subtitleCues = cues
                selectedEmbeddedSubtitle = null
                subtitleMode = SubtitleMode.EXTERNAL
                showBanner(Icons.Rounded.ClosedCaption, "Subtitle dimuat", "$name • ${cues.size} baris")
            }
        }.onFailure { error ->
            subtitleUri = null
            subtitleCues = emptyList()
            subtitleMode = if (embeddedSubtitles.isNotEmpty()) SubtitleMode.AUTO else SubtitleMode.OFF
            showBanner(
                Icons.Rounded.ClosedCaption,
                "Subtitle gagal dimuat",
                error.message ?: "Coba file lain",
            )
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, screenVisible) {
        while (true) {
            val playing = exoPlayer.isPlaying
            val visible = screenVisible || PlayerPip.inPip
            // The screen can stay composed while the app is in the background
            // with background play, or while the screen is off. Updating the HUD
            // three times a second there only wakes the main thread; positions are
            // still saved below so resuming stays accurate. Paused in the
            // background there is nothing to poll at all, so stop until playback
            // or visibility changes.
            if (!visible && !playing) return@LaunchedEffect
            if (visible) {
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                if (!scrubbing) positionMs = exoPlayer.currentPosition
                volumeLevel = if (maxVolume <= 0) {
                    0f
                } else {
                    audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                }
            }
            if (playing) {
                viewModel.onPosition(
                    positionMs = exoPlayer.currentPosition,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L),
                    mediaIdentity = loadedIdentity,
                )
            }
            // Subtitles need a finer clock while the video is on screen; nothing
            // needs ten updates per second once it is hidden.
            delay(
                when {
                    !visible -> 1_000L
                    subtitleCues.isNotEmpty() && playing -> 100L
                    !playing && !buffering -> 1_000L
                    else -> 300L
                },
            )
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                ended = playbackState == Player.STATE_ENDED
                // Apply a saved resume only after the real duration is known, so
                // an out-of-range or near-end position is rejected safely.
                if (playbackState == Player.STATE_READY) {
                    val pendingResume = pendingResumeCheckMs
                    if (pendingResume > 0L) {
                        pendingResumeCheckMs = -1L
                        val actualDuration = exoPlayer.duration
                        val safeResume = when {
                            actualDuration > 0L -> SmartStoragePolicy.resumablePositionMs(
                                pendingResume,
                                actualDuration,
                            )
                            // A stream may not report a duration yet; resuming it is
                            // harmless because streams never create file markers.
                            state.isStream -> pendingResume
                            else -> 0L
                        }
                        if (safeResume > 0L) exoPlayer.seekTo(safeResume)
                        ended = false
                        exoPlayer.playWhenReady = pendingResumePlayWhenReady
                    }
                    // The audio session exists once playback is ready; attaching here
                    // covers devices whose session-id callback arrives too early.
                    audioEffects.attach(exoPlayer.audioSessionId)
                }
                if (ended) viewModel.onPlaybackEnded(loadedIdentity)
            }

            override fun onPlayerError(error: PlaybackException) {
                Timber.w(error, "Pemutar internal gagal memutar video")
                // Hardware decoders on older phones reject some HEVC/AV1 files.
                // Try the software decoder once automatically instead of making
                // the user discover the decoder pill after the video fails.
                if (decoderMode != DecoderMode.SOFTWARE &&
                    !decoderFallbackTried &&
                    error.isDecoderError()
                ) {
                    decoderFallbackTried = true
                    // Keep -1 when the failure happened before the resume seek, so
                    // the replacement still starts at the saved position instead
                    // of the beginning.
                    pendingResumeMs = exoPlayer.currentPosition.takeIf { it > 0L } ?: -1L
                    pendingPlayWhenReady = exoPlayer.playWhenReady
                    playerError = null
                    // Selections from the failed player are stale now; the
                    // replacement starts from its own embedded tracks.
                    resetTrackStateForNewPlayer()
                    decoderMode = DecoderMode.SOFTWARE
                    // Do not persist the automatic fallback: closing the player
                    // returns to the user's chosen decoder.
                    controlsVisible = true
                    showBanner(
                        Icons.Rounded.Memory,
                        "Dekoder software",
                        "Dekoder perangkat gagal; video dicoba ulang otomatis",
                    )
                    return
                }
                playerError = playbackErrorMessage(error)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffects.attach(audioSessionId)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspect = videoSize.width.toFloat() / videoSize.height
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                embeddedCueText = cueGroup.cues
                    .mapNotNull { cue -> cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
                    .joinToString("\n")
            }

            override fun onTracksChanged(tracks: Tracks) {
                val options = mutableListOf<AudioOption>()
                val heights = mutableListOf<Int>()
                val subtitles = mutableListOf<SubtitleTrackOption>()
                var defaultSubtitle: SubtitleTrackOption? = null
                tracks.groups.forEach { group ->
                    when (group.type) {
                        C.TRACK_TYPE_AUDIO -> {
                            for (index in 0 until group.length) {
                                val format = group.getTrackFormat(index)
                                val label = format.label
                                    ?: format.language?.uppercase()
                                    ?: "Track ${index + 1}"
                                options += AudioOption(group.mediaTrackGroup, index, label)
                            }
                        }
                        C.TRACK_TYPE_VIDEO -> {
                            for (index in 0 until group.length) {
                                val height = group.getTrackFormat(index).height
                                if (height > 0) heights += height
                            }
                        }
                        C.TRACK_TYPE_TEXT -> {
                            for (index in 0 until group.length) {
                                val format = group.getTrackFormat(index)
                                val base = format.label?.takeIf { it.isNotBlank() }
                                    ?: subtitleLanguageName(format.language)
                                    ?: "Subtitle ${index + 1}"
                                val option = SubtitleTrackOption(
                                    group = group.mediaTrackGroup,
                                    trackIndex = index,
                                    label = base,
                                    id = format.id,
                                    language = subtitleLanguageName(format.language),
                                    codec = subtitleCodecName(format.sampleMimeType),
                                    isDefault = group.isTrackSelected(index),
                                )
                                subtitles += option
                                if (group.isTrackSelected(index)) defaultSubtitle = option
                            }
                        }
                    }
                }
                audioOptions = options
                videoHeights = heights.distinct().sortedDescending()
                embeddedSubtitles = subtitles
                if (subtitleMode == SubtitleMode.AUTO && defaultSubtitle != null) {
                    selectedEmbeddedSubtitle = defaultSubtitle
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            // A rebuilt player or a switched episode must not save the previous
            // file's position under the new one; the view model checks identity.
            viewModel.onStop(
                exoPlayer.currentPosition,
                exoPlayer.duration.coerceAtLeast(0L),
                loadedIdentity,
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEffects.release()
            PlaybackEngine.release(context)
            PlayerPip.inPip = false
        }
    }

    SideEffect {
        PlayerPip.aspectRatio = videoAspect
    }

    // Full-screen playback: hide the system bars and show them again on exit.
    DisposableEffect(view) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            val attributes = window.attributes
            attributes.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = attributes
        }
    }

    // Playback is a cinematic surface, so the player opens in landscape instead
    // of waiting for the phone to be turned. That entrance is deliberately
    // short-lived: after a moment the player follows the sensor in both
    // directions (portrait <-> landscape) however the phone is held. SENSOR is
    // what 2.7.7 did and it keeps working when the device auto-rotate switch is
    // off; USER was tried in 2.7.9 and left such phones stuck in one
    // orientation for the whole session.
    var rotationHandedOff by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        // A theme/locale recreation during the entrance must not restart it.
        activity?.requestedOrientation =
            if (rotationHandedOff) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        onDispose {
            activity?.requestedOrientation =
                previous ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(activity) {
        if (rotationHandedOff) return@LaunchedEffect
        // Long enough to read as a landscape start, short enough that a phone
        // held upright returns to portrait almost immediately.
        delay(LANDSCAPE_START_MS)
        rotationHandedOff = true
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
    }

    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(orientation) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(dnd, activity) {
        onDispose {
            // Theme, locale or font-size changes recreate the activity while the
            // video keeps playing. Releasing here would silently drop the filter
            // the user enabled, so only release when the screen really goes away.
            if (activity?.isChangingConfigurations != true) dnd.release()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        screenVisible = false
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        screenVisible = true
        dndGranted = dnd.hasAccess()
        when {
            dndPending && dndGranted -> {
                dndPending = false
                dndActive = dnd.activate()
            }
            dndPending -> {
                // Back from the system screen without granting access; do not
                // keep the request queued for an unrelated later resume.
                dndPending = false
                dndActive = dnd.isActive()
            }
            else -> {
                // After a recreation the stored filter is still applied; read it
                // back instead of showing the toggle as off.
                dndActive = dnd.isActive()
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.onStop(
            exoPlayer.currentPosition,
            exoPlayer.duration.coerceAtLeast(0L),
            loadedIdentity,
        )
        // Background play keeps audio running; without it the video pauses as
        // soon as the app leaves the foreground. Picture-in-Picture also reports
        // ON_STOP on some ROMs while its window is still visible, so keep playing
        // there regardless of the background setting.
        if (!backgroundPlay && !PlayerPip.inPip) exoPlayer.pause()
        // Cinema DND follows playback, not the window: while background audio or
        // PiP keeps running the filter stays on, and it is restored as soon as
        // the video is really paused.
        val keepsPlaying = backgroundPlay || PlayerPip.inPip
        if (!keepsPlaying && activity?.isChangingConfigurations != true) {
            dnd.release()
            dndActive = false
        }
    }

    // The filter is remembered across player sessions: leaving restores the phone
    // for other apps, but the next episode turns Cinema DND on again instead of
    // making the user hunt for the toggle every time.
    LaunchedEffect(Unit) {
        if (dndActive || !dnd.wanted || !dnd.hasAccess()) return@LaunchedEffect
        dndActive = dnd.activate()
        if (dndActive) {
            showBanner(
                Icons.Rounded.DoNotDisturbOn,
                "Cinema DND aktif",
                "Notifikasi ditahan seperti tontonan sebelumnya",
            )
        }
    }

    // Sleep timer: any duration between 5 and 180 minutes. Picking a new value
    // restarts the deadline from that moment, and the countdown stays in state
    // so the player button and the menu show the live remaining time.
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes <= 0) {
            sleepRemainingMs = 0L
            return@LaunchedEffect
        }
        val total = sleepMinutes * 60_000L
        val deadline = SystemClock.elapsedRealtime() + total
        sleepRemainingMs = total
        while (true) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            sleepRemainingMs = remaining.coerceAtLeast(0L)
            if (remaining <= 0L) break
            delay(1_000L)
        }
        exoPlayer.pause()
        sleepMinutes = 0
        showBanner(Icons.Rounded.Bedtime, "Sleep timer", "Waktu habis, pemutaran dijeda")
    }

    LaunchedEffect(controlsVisible, isPlaying, scrubbing, locked, panelTab, seekPreview, menuOpen) {
        if (controlsVisible && isPlaying && !scrubbing && !locked && panelTab == null &&
            seekPreview == null && !menuOpen
        ) {
            delay(HUD_HIDE_DELAY_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(ended, state.index) {
        autoNextCancelled = false
        autoNextCountdown = -1
        if (ended && state.hasNext) {
            for (second in AUTO_NEXT_SECONDS downTo 1) {
                if (autoNextCancelled) break
                autoNextCountdown = second
                delay(1_000)
            }
            // Without background play, finishing while the app is in the
            // background must not start the next episode's audio silently.
            val canAdvance = backgroundPlay || PlayerPip.inPip ||
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (!autoNextCancelled && ended && state.hasNext && canAdvance) {
                autoNextCountdown = -1
                stepEntry(1)
            }
        }
    }

    LaunchedEffect(panelTab) {
        panelTab?.let {
            lastPanelTab = it
            menuOpen = false
        }
    }

    val currentCue = activeTextCue(subtitleCues, positionMs, subtitleSyncMs)
    // User-chosen lift, shared by the side-loaded text and the softsub cues.
    val subtitleLift = (configuration.screenHeightDp * subtitleBottom).dp

    // Short states for the settings rows, so the panel shows the current value
    // without opening each tab.
    val subtitleSummary = when {
        subtitleMode == SubtitleMode.EXTERNAL -> subtitleLabel ?: "File"
        subtitleMode == SubtitleMode.OFF -> "Mati"
        selectedEmbeddedSubtitle != null -> selectedEmbeddedSubtitle?.label ?: "Bawaan"
        embeddedSubtitles.isNotEmpty() -> "Bawaan"
        else -> "Hardsub"
    }
    val audioSummary = selectedAudio?.label ?: "Default"

    // Resolution badge next to the title. A stream shows the resolution of the
    // server that is actually playing, so the badge can never disagree with the
    // server panel. A local file shows the chosen cap when the user picked one
    // and the best track in the file otherwise. The exact height is shown
    // instead of the SD/HD/FHD/4K bands, which read as unexplained
    // abbreviations next to an episode title.
    val qualityLabel = remember(
        state.isStream,
        state.streamResolution,
        qualityHeight,
        videoHeights,
    ) {
        if (state.isStream) {
            state.streamResolution
        } else {
            val height = if (qualityHeight > 0) qualityHeight else videoHeights.maxOrNull() ?: 0
            height.takeIf { it > 0 }?.let { "${it}p" }
        }
    }
    // Phones held sideways can still be only 568dp wide; there the deck drops
    // the audio pill and the volume slider instead of overlapping the transport.
    val compactBar = isLandscape && configuration.screenWidthDp < 640

    CompositionLocalProvider(
        LocalPlayerAccent provides playerTheme.accent,
        LocalPlayerAccentSecondary provides playerTheme.secondary,
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (state.uri != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_player, null) as PlayerView).apply {
                        player = exoPlayer
                        // Media3 paints softsubs itself, always anchored to the
                        // cue's own line, so size and position settings cannot
                        // touch it. Its renderer is hidden and the app's text
                        // layer draws the cues instead.
                        subtitleView?.visibility = View.GONE
                        styleEmbeddedSubtitles(subtitleSize)
                    }
                },
                update = { playerView ->
                    playerViewRef.value = playerView
                    playerView.player = exoPlayer
                    playerView.resizeMode = resizeMode
                    // The overlay that draws softsubs is not composed inside
                    // Picture-in-Picture, so Media3 takes over there.
                    playerView.subtitleView?.visibility =
                        if (PlayerPip.inPip) View.VISIBLE else View.GONE
                    playerView.styleEmbeddedSubtitles(
                        subtitleSize,
                        subtitleColor,
                        subtitleOutline,
                        subtitleBackground,
                    )
                    // Only hold the display awake while something is actually
                    // moving. The unconditional keepScreenOn flag kept the panel
                    // lit after a pause or when the episode had ended.
                    playerView.keepScreenOn = isPlaying || buffering
                },
            )
        }

        if (!PlayerPip.inPip) {
            // Transparent gesture area. Buttons are drawn above this layer, so
            // drags start on the video while taps on controls still hit them.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(locked, panelTab, exoPlayer, state.uri) {
                        if (locked || panelTab != null || state.uri == null) return@pointerInput
                        var axis = DragAxis.NONE
                        var accumulatedX = 0f
                        var accumulatedY = 0f
                        var startPosition = 0L
                        var startBrightness = 0f
                        var startVolume = 0f
                        var startX = 0f
                        var targetPosition = 0L
                        detectDragGestures(
                            onDragStart = { offset ->
                                axis = DragAxis.NONE
                                accumulatedX = 0f
                                accumulatedY = 0f
                                startX = offset.x
                                startPosition = exoPlayer.currentPosition
                                startBrightness = brightness
                                startVolume = volumeFraction()
                                targetPosition = startPosition
                            },
                            onDragEnd = {
                                if (axis == DragAxis.SEEK) seekTo(targetPosition)
                                axis = DragAxis.NONE
                                levelOverlay = null
                                seekPreview = null
                            },
                            onDragCancel = {
                                axis = DragAxis.NONE
                                levelOverlay = null
                                seekPreview = null
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                accumulatedX += dragAmount.x
                                accumulatedY += dragAmount.y
                                if (axis == DragAxis.NONE) {
                                    val threshold = 14.dp.toPx()
                                    if (abs(accumulatedX) > threshold || abs(accumulatedY) > threshold) {
                                        axis = if (abs(accumulatedX) > abs(accumulatedY)) {
                                            DragAxis.SEEK
                                        } else if (startX < size.width / 2f) {
                                            DragAxis.BRIGHTNESS
                                        } else {
                                            DragAxis.VOLUME
                                        }
                                    }
                                }
                                when (axis) {
                                    DragAxis.SEEK -> {
                                        val delta = (accumulatedX / size.width * SEEK_SWIPE_MS).toLong()
                                        val duration = exoPlayer.duration.coerceAtLeast(0L)
                                        targetPosition = (startPosition + delta)
                                            .coerceIn(0L, if (duration > 0L) duration else Long.MAX_VALUE)
                                        seekPreview = SeekPreview(targetPosition, targetPosition - startPosition)
                                        controlsVisible = true
                                    }
                                    DragAxis.BRIGHTNESS -> {
                                        setBrightness(startBrightness - accumulatedY / size.height)
                                        levelOverlay = LevelOverlay(LevelKind.BRIGHTNESS, brightness)
                                    }
                                    DragAxis.VOLUME -> {
                                        val value = (startVolume - accumulatedY / size.height).coerceIn(0f, 1f)
                                        setVolume(value)
                                        levelOverlay = LevelOverlay(LevelKind.VOLUME, value)
                                    }
                                    DragAxis.NONE -> Unit
                                }
                            },
                        )
                    }
                    .pointerInput(locked, panelTab) {
                        if (locked || panelTab != null) return@pointerInput
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                menuOpen = false
                            },
                            onDoubleTap = { offset ->
                                val forward = offset.x > size.width / 2f
                                seekTo(exoPlayer.currentPosition + if (forward) SEEK_STEP_MS else -SEEK_STEP_MS)
                                showBanner(
                                    if (forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                                    if (forward) "Maju 10 detik" else "Mundur 10 detik",
                                    formatTime(positionMs),
                                )
                            },
                        )
                    },
            )

            if (state.loading || (buffering && playerError == null && state.uri != null && !ended)) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )
            }

            val subtitleLine = when (subtitleMode) {
                SubtitleMode.OFF -> null
                SubtitleMode.EXTERNAL -> currentCue?.text
                else -> embeddedCueText.takeIf { it.isNotBlank() }
            }
            subtitleLine?.let { line ->
                // The stroke is drawn as a second copy under the filled text:
                // Compose has no single-pass stroke-and-fill paint, and a shadow
                // alone got lost on bright scenes.
                val textStyle = TextStyle(
                    fontSize = (16 * subtitleSize).sp,
                    fontFamily = subtitleFont.family,
                    fontWeight = FontWeight.Medium,
                    shadow = Shadow(Color.Black, blurRadius = 8f),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            bottom = (if (controlsVisible) {
                                if (isLandscape) 136.dp else 186.dp
                            } else {
                                44.dp
                            }) + subtitleLift,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (subtitleOutline) {
                        Text(
                            text = line,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            style = textStyle.copy(
                                drawStyle = Stroke(
                                    width = SUBTITLE_OUTLINE_WIDTH * subtitleSize,
                                    join = StrokeJoin.Round,
                                ),
                            ),
                        )
                    }
                    Text(
                        text = line,
                        color = Color(subtitleColor),
                        textAlign = TextAlign.Center,
                        style = textStyle,
                        modifier = if (subtitleBackground) {
                            Modifier
                                .background(
                                    Color.Black.copy(alpha = 0.55f),
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        } else {
                            Modifier
                        },
                    )
                }
            }

            if (subtitleLoading) {
                Text(
                    text = "Memuat subtitle…",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = (if (controlsVisible) {
                                if (isLandscape) 150.dp else 200.dp
                            } else {
                                72.dp
                            }) + subtitleLift,
                        )
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Zone 1: top bar. Title and episode line sit over a soft scrim,
            // with the playback speed, subtitles, settings and the overflow
            // menu on the right. The remaining quick actions move to the left
            // rail in landscape and into that menu in portrait, so the bar
            // never crowds a narrow phone.
            AnimatedVisibility(
                visible = controlsVisible && state.uri != null && !locked,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerCircleButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali dari pemutar",
                        onClick = ::leave,
                        size = 36.dp,
                        iconSize = 19.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            qualityLabel?.let { badge ->
                                Spacer(Modifier.width(6.dp))
                                QualityBadge(badge)
                            }
                        }
                        Text(
                            text = buildString {
                                if (state.folderLabel.isNotBlank()) append(state.folderLabel)
                                val shownIndex = if (state.isStream) state.streamIndex else state.index
                                if (state.episodeCount > 1 && shownIndex >= 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("Ep ${shownIndex + 1}/${state.episodeCount}")
                                }
                            },
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    if (isLandscape) {
                        PlayerPillButton(
                            icon = Icons.Rounded.Speed,
                            text = speedLabel(speed),
                            contentDescription = "Kecepatan ${speedLabel(speed)}, ketuk untuk mengganti",
                            onClick = ::cycleSpeed,
                            onLongClick = { panelTab = PanelTab.SETTINGS },
                            height = 30.dp,
                        )
                        Spacer(Modifier.width(4.dp))
                        // Timer and background play used to be reachable only
                        // from the settings panel. On a narrow landscape phone
                        // the title needs the width, so the bar keeps them for
                        // the same screens where the audio pill is shown.
                        if (!compactBar) {
                            PlayerPillButton(
                                icon = Icons.Rounded.Bedtime,
                                text = "Timer",
                                value = if (sleepMinutes <= 0) {
                                    null
                                } else {
                                    formatTime(sleepRemainingMs)
                                },
                                contentDescription = if (sleepMinutes <= 0) {
                                    "Sleep timer mati, ketuk untuk menyalakan"
                                } else {
                                    "Sleep timer ${sleepLabel(sleepMinutes)}, sisa " +
                                        formatTime(sleepRemainingMs)
                                },
                                onClick = { setSleepTimer(nextSleepMinutes(sleepMinutes)) },
                                onLongClick = { panelTab = PanelTab.SETTINGS },
                                active = sleepMinutes > 0,
                                height = 30.dp,
                            )
                            Spacer(Modifier.width(4.dp))
                            PlayerCircleButton(
                                icon = Icons.Rounded.Headphones,
                                contentDescription = if (backgroundPlay) {
                                    "Background play aktif, ketuk untuk mematikan"
                                } else {
                                    "Background play mati, ketuk untuk menyalakan"
                                },
                                onClick = {
                                    backgroundPlay = !backgroundPlay
                                    showBanner(
                                        Icons.Rounded.Headphones,
                                        if (backgroundPlay) {
                                            "Background play aktif"
                                        } else {
                                            "Background play mati"
                                        },
                                        if (backgroundPlay) {
                                            "Audio tetap berbunyi saat aplikasi ke latar belakang"
                                        } else {
                                            "Video dijeda saat aplikasi ditinggalkan"
                                        },
                                    )
                                },
                                active = backgroundPlay,
                                size = 36.dp,
                                iconSize = 19.dp,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                    PlayerCircleButton(
                        icon = Icons.Rounded.ClosedCaption,
                        contentDescription = if (subtitleMode == SubtitleMode.OFF) {
                            "Subtitle mati, ketuk untuk menyalakan"
                        } else {
                            "Subtitle aktif, ketuk untuk mematikan"
                        },
                        onClick = ::toggleSubtitles,
                        onLongClick = { panelTab = PanelTab.SUBTITLE },
                        active = subtitleMode != SubtitleMode.OFF,
                        size = 36.dp,
                        iconSize = 19.dp,
                    )
                    Spacer(Modifier.width(4.dp))
                    if (state.isStream) {
                        PlayerCircleButton(
                            icon = Icons.Rounded.Dns,
                            contentDescription = "Pilih server dan resolusi",
                            onClick = { panelTab = PanelTab.SERVER },
                            active = panelTab == PanelTab.SERVER,
                            size = 36.dp,
                            iconSize = 19.dp,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    PlayerCircleButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Buka setelan pemutar",
                        onClick = { panelTab = PanelTab.SETTINGS },
                        size = 36.dp,
                        iconSize = 19.dp,
                    )
                    Spacer(Modifier.width(4.dp))
                    PlayerCircleButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Menu pemutar lainnya",
                        onClick = { menuOpen = !menuOpen },
                        active = menuOpen,
                        size = 36.dp,
                        iconSize = 19.dp,
                    )
                }
            }

            // Left rail (landscape only): labelled actions that used to be
            // four anonymous icons in the top bar. Portrait keeps them in the
            // overflow menu instead, because the video needs that width.
            if (isLandscape && controlsVisible && state.uri != null && !locked) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RailAction(
                        icon = Icons.Rounded.Lock,
                        label = "Kunci",
                        onClick = ::toggleLock,
                    )
                    if (pipSupported) {
                        RailAction(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            label = "PiP",
                            onClick = {
                                if (!PlayerPip.enter(activity)) {
                                    showBanner(
                                        Icons.Rounded.PictureInPictureAlt,
                                        "PiP tidak bisa dibuka",
                                        "Perangkat atau pengaturan sistem menolak mode kecil",
                                    )
                                }
                            },
                        )
                    }
                    RailAction(
                        icon = Icons.Rounded.PhotoCamera,
                        label = "Screenshot",
                        onClick = ::takeScreenshot,
                    )
                    RailAction(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        label = "DND",
                        onClick = ::toggleDnd,
                        active = dndActive,
                    )
                }
            }

            // Overflow menu: the same settings the reference design keeps in
            // its gear panel, plus the rail actions on portrait screens.
            if (menuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { menuOpen = false } },
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 58.dp, end = 10.dp)
                        .width(248.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xF210151C),
                    contentColor = TextPrimary,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                    shadowElevation = 18.dp,
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        MenuRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Kualitas video",
                            value = if (qualityHeight > 0) "${qualityHeight}p" else "Auto",
                            onClick = {
                                menuOpen = false
                                panelTab = PanelTab.SETTINGS
                            },
                        )
                        MenuRow(
                            icon = Icons.Rounded.Speed,
                            title = "Kecepatan putaran",
                            value = speedLabel(speed),
                            onClick = {
                                menuOpen = false
                                panelTab = PanelTab.SETTINGS
                            },
                        )
                        MenuRow(
                            icon = Icons.Rounded.AspectRatio,
                            title = "Mode tampilan",
                            value = resizeLabel(resizeMode),
                            onClick = {
                                menuOpen = false
                                cycleResize()
                            },
                        )
                        MenuRow(
                            icon = Icons.Rounded.Memory,
                            title = "Dekoder",
                            value = decoderMode.label,
                            active = decoderMode != DecoderMode.AUTO,
                            onClick = {
                                menuOpen = false
                                cycleDecoder()
                            },
                        )
                        MenuRow(
                            icon = Icons.Rounded.Bedtime,
                            title = "Sleep timer",
                            value = if (sleepMinutes <= 0) {
                                "Mati"
                            } else {
                                "${sleepMinutes} mnt • ${formatTime(sleepRemainingMs)}"
                            },
                            active = sleepMinutes > 0,
                            onClick = {
                                menuOpen = false
                                setSleepTimer(nextSleepMinutes(sleepMinutes))
                            },
                        )
                        MenuRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Background play",
                            value = if (backgroundPlay) "Aktif" else "Mati",
                            active = backgroundPlay,
                            onClick = {
                                menuOpen = false
                                backgroundPlay = !backgroundPlay
                                showBanner(
                                    Icons.Rounded.Headphones,
                                    if (backgroundPlay) {
                                        "Background play aktif"
                                    } else {
                                        "Background play mati"
                                    },
                                    if (backgroundPlay) {
                                        "Audio tetap berbunyi saat aplikasi ke latar belakang"
                                    } else {
                                        "Video dijeda saat aplikasi ditinggalkan"
                                    },
                                )
                            },
                        )
                        if (!isLandscape) {
                            MenuRow(
                                icon = Icons.Rounded.Lock,
                                title = "Kunci layar",
                                onClick = {
                                    menuOpen = false
                                    toggleLock()
                                },
                            )
                            MenuRow(
                                icon = Icons.Rounded.PhotoCamera,
                                title = "Screenshot",
                                onClick = {
                                    menuOpen = false
                                    takeScreenshot()
                                },
                            )
                            if (pipSupported) {
                                MenuRow(
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    title = "Picture-in-Picture",
                                    onClick = {
                                        menuOpen = false
                                        if (!PlayerPip.enter(activity)) {
                                            showBanner(
                                                Icons.Rounded.PictureInPictureAlt,
                                                "PiP tidak bisa dibuka",
                                                "Perangkat atau pengaturan sistem menolak mode kecil",
                                            )
                                        }
                                    },
                                )
                            }
                            MenuRow(
                                icon = Icons.Rounded.DoNotDisturbOn,
                                title = "Jangan ganggu",
                                value = if (dndActive) "Aktif" else "Mati",
                                active = dndActive,
                                onClick = {
                                    menuOpen = false
                                    toggleDnd()
                                },
                            )
                        }
                    }
                }
            }

            seekPreview?.let { preview ->
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatTime(preview.targetMs),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = formatDelta(preview.deltaMs),
                        color = accent,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            levelOverlay?.let { overlay ->
                val icon = if (overlay.kind == LevelKind.BRIGHTNESS) {
                    Icons.Rounded.Brightness6
                } else {
                    Icons.AutoMirrored.Rounded.VolumeUp
                }
                Row(
                    modifier = Modifier
                        .align(
                            if (overlay.kind == LevelKind.VOLUME) Alignment.CenterStart else Alignment.CenterEnd,
                        )
                        .padding(horizontal = 18.dp)
                        .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(overlay.value * 100).roundToInt()}%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            // Zone 3: control deck. The timeline row reads position / duration,
            // the seek track, then the decoder badge and fit-mode button where
            // the reference design keeps HW+ and fullscreen. The row below
            // holds the quick actions, the transport and the volume slider.
            AnimatedVisibility(
                visible = controlsVisible && state.uri != null && !ended && !locked,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 2.dp),
                ) {
                    val currentMs = if (scrubbing) scrubPosition else positionMs
                    val remainingMs = (durationMs - currentMs).coerceAtLeast(0L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // One clock string; tapping the total swaps it for the
                        // time left, so the timeline never eats two rows.
                        Text(
                            text = if (showRemaining) {
                                "${formatTime(currentMs)} / -${formatTime(remainingMs)}"
                            } else {
                                "${formatTime(currentMs)} / ${formatTime(durationMs)}"
                            },
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showRemaining = !showRemaining }
                                .padding(horizontal = 2.dp, vertical = 6.dp),
                        )
                        PlayerScrubber(
                            value = currentMs.toFloat()
                                .coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                            duration = durationMs.coerceAtLeast(1L).toFloat(),
                            buffered = bufferedMs.toFloat(),
                            onScrub = {
                                scrubbing = true
                                scrubPosition = it.toLong()
                            },
                            onScrubFinished = {
                                seekTo(scrubPosition)
                                scrubbing = false
                            },
                            enabled = durationMs > 0L,
                            activeColor = accent,
                            thumbColor = accent,
                            trackColor = Color.White.copy(alpha = 0.20f),
                            bufferedColor = accent.copy(alpha = 0.32f),
                            trackHeight = 4.dp,
                            thumbRadius = 6.dp,
                            touchHeight = 34.dp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            contentDescription = "Posisi pemutaran video",
                            stateDescription = "${formatTime(currentMs)} dari ${formatTime(durationMs)}",
                        )
                        PlayerPillButton(
                            icon = Icons.Rounded.Memory,
                            text = decoderMode.badge,
                            contentDescription = "Dekoder ${decoderMode.label}, ketuk untuk mengganti",
                            active = decoderMode != DecoderMode.AUTO,
                            onClick = ::cycleDecoder,
                            height = 26.dp,
                        )
                        Spacer(Modifier.width(2.dp))
                        PlayerCircleButton(
                            icon = Icons.Rounded.AspectRatio,
                            contentDescription = "Mode ${resizeLabel(resizeMode)}, ketuk untuk mengganti",
                            onClick = ::cycleResize,
                            size = 32.dp,
                            iconSize = 17.dp,
                            touchSize = 40.dp,
                        )
                    }

                    if (isLandscape) {
                        // Equal side slots instead of layering the transport in
                        // the middle of the row: on a phone held sideways the
                        // centred transport used to sit on top of the left
                        // pills. Lock lives in the left rail here, so the deck
                        // only carries the episode list and the audio preset.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerPillButton(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    text = "Episode",
                                    value = state.episodeCount.toString(),
                                    contentDescription = "Buka daftar ${state.episodeCount} episode",
                                    active = panelTab == PanelTab.EPISODES,
                                    onClick = { panelTab = PanelTab.EPISODES },
                                )
                                if (!compactBar) {
                                    PlayerPillButton(
                                        icon = Icons.Rounded.GraphicEq,
                                        text = "Audio",
                                        value = eqPreset.badge,
                                        contentDescription = "Audio ${eqPreset.label}, tahan untuk panel",
                                        active = eqPreset != EqPreset.NORMAL || boostPercent > 100,
                                        onClick = ::cycleEq,
                                        onLongClick = { panelTab = PanelTab.AUDIO },
                                    )
                                }
                            }
                            if (playerError == null) {
                                PlayerTransport(
                                    isPlaying = isPlaying,
                                    hasPrevious = state.hasPrevious,
                                    hasNext = state.hasNext,
                                    onPrevious = { stepEntry(-1) },
                                    onNext = { stepEntry(1) },
                                    onRewind = { seekTo(exoPlayer.currentPosition - SEEK_STEP_MS) },
                                    onForward = { seekTo(exoPlayer.currentPosition + SEEK_STEP_MS) },
                                    onPlayPause = {
                                        if (isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            if (ended) replay() else exoPlayer.play()
                                        }
                                    },
                                )
                            }
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                if (!compactBar) {
                                    VolumeControl(
                                        modifier = Modifier.width(148.dp),
                                        level = volumeLevel,
                                        muted = volumeLevel <= 0f,
                                        onMute = ::toggleMute,
                                        onVolume = { setVolume(it / 100f) },
                                    )
                                }
                            }
                        }
                    } else {
                        if (playerError == null) {
                            PlayerTransport(
                                modifier = Modifier.fillMaxWidth(),
                                arrangement = Arrangement.Center,
                                isPlaying = isPlaying,
                                hasPrevious = state.hasPrevious,
                                hasNext = state.hasNext,
                                onPrevious = { stepEntry(-1) },
                                onNext = { stepEntry(1) },
                                onRewind = { seekTo(exoPlayer.currentPosition - SEEK_STEP_MS) },
                                onForward = { seekTo(exoPlayer.currentPosition + SEEK_STEP_MS) },
                                onPlayPause = {
                                    if (isPlaying) {
                                        exoPlayer.pause()
                                    } else {
                                        if (ended) replay() else exoPlayer.play()
                                    }
                                },
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlayerPillButton(
                                icon = Icons.Rounded.Lock,
                                text = "Kunci",
                                contentDescription = "Kunci layar",
                                onClick = ::toggleLock,
                            )
                            PlayerPillButton(
                                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                text = "Episode",
                                value = state.episodeCount.toString(),
                                contentDescription = "Buka daftar ${state.episodeCount} episode",
                                active = panelTab == PanelTab.EPISODES,
                                onClick = { panelTab = PanelTab.EPISODES },
                            )
                            PlayerPillButton(
                                icon = Icons.Rounded.GraphicEq,
                                text = "Audio",
                                value = eqPreset.badge,
                                contentDescription = "Audio ${eqPreset.label}, tahan untuk panel",
                                active = eqPreset != EqPreset.NORMAL || boostPercent > 100,
                                onClick = ::cycleEq,
                                onLongClick = { panelTab = PanelTab.AUDIO },
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Compact one-line notification, 1.5s; never covers the centre of the picture.
            banner?.let { current ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 66.dp, start = 16.dp, end = 16.dp)
                        .widthIn(max = 330.dp)
                        .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        current.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = current.title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = current.message,
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }

            // End of episode / auto-next countdown.
            if (ended && playerError == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (state.hasNext) "Episode selesai" else "Semua episode selesai",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (state.hasNext && autoNextCountdown > 0) {
                        Text(
                            text = "Episode berikutnya dalam ${autoNextCountdown} detik",
                            color = accent,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassButton(
                                text = "Putar ulang",
                                icon = Icons.Rounded.Replay,
                                onClick = ::replay,
                                height = 48.dp,
                            )
                            if (state.hasNext) {
                                GlassButton(
                                    text = "Putar sekarang",
                                    icon = Icons.Rounded.SkipNext,
                                    onClick = { stepEntry(1) },
                                    tint = accent,
                                    height = 48.dp,
                                )
                            }
                        }
                        if (state.hasNext) {
                            // Kept on its own line so the three actions never
                            // run past the card on a 320dp-wide phone.
                            GlassButton(
                                text = "Batal",
                                onClick = {
                                    autoNextCancelled = true
                                    autoNextCountdown = -1
                                },
                                height = 48.dp,
                            )
                        }
                    }
                }
            }

            val errorMessage = state.error ?: playerError
            errorMessage?.let { message ->
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = message,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (playerError != null) {
                            GlassButton(
                                text = "Coba lagi",
                                onClick = {
                                    playerError = null
                                    exoPlayer.prepare()
                                    exoPlayer.playWhenReady = true
                                },
                            )
                        }
                        if (state.isStream) {
                            if (state.streamServers.isEmpty()) {
                                // The download table can be empty while the site still
                                // embeds its own player; offer it right here instead of
                                // leaving only a retry that cannot succeed.
                                if (state.streamEmbedded) {
                                    GlassButton(
                                        text = "Putar player situs",
                                        icon = Icons.Rounded.Language,
                                        onClick = {
                                            state.streamEpisodeUrl
                                                .takeIf { it.isNotBlank() }
                                                ?.let(onOpenSitePlayer)
                                        },
                                    )
                                } else {
                                    GlassButton(
                                        text = "Coba lagi",
                                        onClick = viewModel::retryStream,
                                    )
                                }
                            } else {
                                GlassButton(
                                    text = "Pilih server",
                                    onClick = { panelTab = PanelTab.SERVER },
                                )
                            }
                        }
                        GlassButton(text = "Kembali", onClick = ::leave)
                    }
                }
            }

            // Smart screen lock: only the unlock capsule reacts while locked.
            if (locked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                unlockVisible = true
                                unlockToken++
                            }
                        },
                )
                if (unlockVisible) {
                    GlassButton(
                        text = "Buka kunci",
                        icon = Icons.Rounded.LockOpen,
                        onClick = {
                            locked = false
                            unlockVisible = false
                            controlsVisible = true
                        },
                        tint = accent,
                        height = 48.dp,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }

            // Zone 4: 285dp panel with four tabs, sliding in from the right
            // in landscape and from the bottom in portrait.
            val openTab = panelTab
            AnimatedVisibility(
                visible = openTab != null,
                enter = if (isLandscape) {
                    slideInHorizontally { it } + fadeIn()
                } else {
                    slideInVertically { it / 2 } + fadeIn()
                },
                exit = if (isLandscape) {
                    slideOutHorizontally { it } + fadeOut()
                } else {
                    slideOutVertically { it / 2 } + fadeOut()
                },
            ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .clickable { panelTab = null },
                )
                PlayerSidePanel(
                    tab = activePanelTab,
                    tabs = panelTabs,
                    onTab = { panelTab = it },
                    onClose = { panelTab = null },
                    isLandscape = isLandscape,
                ) {
                        when (activePanelTab) {
                            PanelTab.EPISODES -> EpisodesTab(
                                state = state,
                                onOpen = ::openEntry,
                            )
                            PanelTab.SERVER -> ServerTab(
                                servers = state.streamServers,
                                activeHost = state.streamHostLabel,
                                activeResolution = state.streamResolution,
                                busy = state.streamBusy,
                                embedded = state.streamEmbedded,
                                pageUrl = state.streamPageUrl,
                                onSelect = { link ->
                                    viewModel.playServer(link, exoPlayer.currentPosition)
                                },
                                onResolution = { resolution ->
                                    viewModel.playResolution(resolution, exoPlayer.currentPosition)
                                },
                                onSitePlayer = {
                                    state.streamEpisodeUrl.takeIf { it.isNotBlank() }?.let(onOpenSitePlayer)
                                },
                                onBrowser = {
                                    state.streamPageUrl?.let { openBrowser(context, it) }
                                },
                            )
                            PanelTab.SUBTITLE -> SubtitleTab(
                                embedded = embeddedSubtitles,
                                selectedEmbedded = selectedEmbeddedSubtitle,
                                mode = subtitleMode,
                                externalLabel = subtitleLabel,
                                cuesCount = subtitleCues.size,
                                subtitleSize = subtitleSize,
                                subtitleBottom = subtitleBottom,
                                syncMs = subtitleSyncMs,
                                font = subtitleFont,
                                textColor = subtitleColor,
                                outline = subtitleOutline,
                                background = subtitleBackground,
                                onSelectEmbedded = ::selectEmbeddedSubtitle,
                                onDisable = ::disableSubtitles,
                                onUseExternal = ::useExternalSubtitle,
                                onPickFile = {
                                    runCatching { subtitlePicker.launch(arrayOf("*/*")) }
                                        .onFailure {
                                            showBanner(
                                                Icons.Rounded.ClosedCaption,
                                                "Pemilih file gagal",
                                                "Coba lagi dari pengaturan subtitle",
                                            )
                                        }
                                },
                                onRemove = ::removeExternalSubtitle,
                                onSize = {
                                    subtitleSize = it
                                    showBanner(
                                        Icons.Rounded.ClosedCaption,
                                        "Ukuran subtitle",
                                        when (it) {
                                            0.85f -> "Kecil (S)"
                                            1.3f -> "Besar (L)"
                                            else -> "Normal (M)"
                                        },
                                    )
                                },
                                onBottom = { subtitleBottom = it },
                                onSync = { delta ->
                                    subtitleSyncMs = (subtitleSyncMs + delta)
                                        .coerceIn(-MAX_SUBTITLE_SYNC_MS, MAX_SUBTITLE_SYNC_MS)
                                },
                                onSyncReset = { subtitleSyncMs = 0L },
                                onFont = {
                                    subtitleFont = it
                                    showBanner(
                                        Icons.Rounded.ClosedCaption,
                                        "Huruf subtitle",
                                        it.label,
                                    )
                                },
                                onColor = { subtitleColor = it },
                                onOutline = { subtitleOutline = it },
                                onBackground = { subtitleBackground = it },
                            )
                            PanelTab.AUDIO -> AudioTab(
                                options = audioOptions,
                                selected = selectedAudio,
                                onSelect = ::selectAudio,
                                preset = eqPreset,
                                onPreset = ::setEq,
                                bands = eqBands,
                                onBand = { index, level ->
                                    eqBands = eqBands.toMutableList().also { it[index] = level }
                                },
                                boost = boostPercent,
                                onBoost = { boostPercent = it },
                            )
                            PanelTab.SETTINGS -> SettingsTab(
                                speed = speed,
                                onSpeed = {
                                    speed = it
                                    showBanner(
                                        Icons.Rounded.Speed,
                                        "Kecepatan ${speedLabel(it)}",
                                        "Aturan ini dipakai lagi di episode berikutnya",
                                    )
                                },
                                heights = videoHeights,
                                qualityHeight = qualityHeight,
                                onQuality = ::setQuality,
                                subtitleSummary = subtitleSummary,
                                audioSummary = audioSummary,
                                onTab = { panelTab = it },
                                theme = playerTheme,
                                onTheme = { chosen ->
                                    playerTheme = chosen
                                    showBanner(
                                        Icons.Rounded.Palette,
                                        "Tema ${chosen.label}",
                                        "Warna aksen pemutar berubah, layar lain tetap",
                                    )
                                },
                                backgroundPlay = backgroundPlay,
                                onMessage = { message ->
                                    showBanner(Icons.Rounded.BatterySaver, "Optimasi sistem", message)
                                },
                                onBackgroundPlay = {
                                    backgroundPlay = !backgroundPlay
                                    showBanner(
                                        Icons.Rounded.Headphones,
                                        if (backgroundPlay) "Background play aktif" else "Background play mati",
                                        if (backgroundPlay) {
                                            "Audio tetap berbunyi saat aplikasi ke latar belakang"
                                        } else {
                                            "Video dijeda saat aplikasi ditinggalkan"
                                        },
                                    )
                                },
                                sleepMinutes = sleepMinutes,
                                sleepRemainingMs = sleepRemainingMs,
                                onSleep = ::setSleepTimer,
                                dndActive = dndActive,
                                onDnd = ::toggleDnd,
                                resizeMode = resizeMode,
                                onResize = { mode ->
                                    resizeMode = mode
                                    showBanner(
                                        Icons.Rounded.AspectRatio,
                                        "Rasio ${resizeLabel(mode)}",
                                        "Ukuran gambar disesuaikan tanpa mengubah video",
                                    )
                                },
                            )
                        }
                }
            }
            }
        }
    }
    }
}

/** Side panel in landscape, bottom sheet in portrait; both expose the same tabs. */
@Composable
private fun BoxScope.PlayerSidePanel(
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
private fun ColumnScope.EpisodesTab(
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
                        text = episode.number.toString(),
                        color = if (current) playerAccent else TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(28.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Episode ${episode.number}",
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
private fun ColumnScope.ServerTab(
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
private fun ServerChoiceRow(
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
private fun openBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun ColumnScope.SubtitleTab(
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
private fun SubtitleChoiceRow(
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
private fun ColumnScope.AudioTab(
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
private fun AudioRow(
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
private fun ColumnScope.SettingsTab(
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
private enum class SettingsSection { QUALITY, SPEED, RATIO, SLEEP }

/**
 * One settings entry: icon, label, current value and a chevron that turns down
 * when the chips underneath are open. Rows without [expanded] navigate instead.
 */
@Composable
private fun SettingRow(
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
private fun ThemeSettingRow(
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
private fun UtilityCard(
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
private fun SubtitleColorSwatch(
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

@Composable
private fun GridChip(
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
private fun PlayerCircleButton(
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
private fun PlayerPillButton(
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
private fun PlayButton(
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
private fun PlayerTransport(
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
private fun VolumeControl(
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
private fun RailAction(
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
private fun MenuRow(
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
private fun QualityBadge(label: String) {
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


/** Video codec failures that a software retry can plausibly fix. */
private fun PlaybackException.isDecoderError(): Boolean = when (errorCode) {
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> true

    else -> false
}

/** Short Indonesian explanation plus the Media3 code for logs and support. */
private fun playbackErrorMessage(error: PlaybackException): String {
    val base = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "File video tidak ditemukan. Mungkin sudah dipindahkan atau dihapus."
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
            "File video tidak bisa dibuka. Periksa izin penyimpanan aplikasi."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "Sumber video menolak permintaan. Coba buka ulang dari Koleksi."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Koneksi terputus saat memuat video. Periksa jaringan lalu coba lagi."
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ->
            "Dekoder tidak mendukung format audio/video ini, termasuk mode software."
        else -> "Video gagal diputar."
    }
    return "$base (${error.errorCodeName})"
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun formatDelta(ms: Long): String {
    val sign = if (ms >= 0) "+" else "−"
    val seconds = abs(ms) / 1000
    return "%s%02d:%02d".format(sign, seconds / 60, seconds % 60)
}

private fun subtitleLanguageName(tag: String?): String? {
    if (tag.isNullOrBlank() || tag.equals("und", ignoreCase = true)) return null
    val locale = runCatching { Locale.forLanguageTag(tag) }.getOrNull() ?: return null
    val name = locale.getDisplayLanguage(Locale("id")).takeIf { it.isNotBlank() } ?: return null
    return if (name.equals("Indonesia", ignoreCase = true)) "Bahasa Indonesia" else name
}

/** Turns an embedded text track's mime type into the short format name shown in the tab. */
private fun subtitleCodecName(mime: String?): String? = when {
    mime.isNullOrBlank() -> null
    mime.contains("subrip", ignoreCase = true) -> "SRT"
    mime.contains("vtt", ignoreCase = true) -> "VTT"
    mime.contains("ssa", ignoreCase = true) || mime.contains("ass", ignoreCase = true) -> "ASS"
    mime.contains("ttml", ignoreCase = true) -> "TTML"
    mime.contains("cea", ignoreCase = true) -> "CEA"
    else -> null
}

private fun sameSubtitleTrack(
    selected: SubtitleTrackOption?,
    option: SubtitleTrackOption,
): Boolean {
    if (selected == null) return false
    return selected.trackIndex == option.trackIndex &&
        selected.id == option.id &&
        selected.label == option.label
}

private fun formatSync(ms: Long): String {
    val sign = if (ms > 0) "+" else if (ms < 0) "−" else ""
    val absMs = abs(ms)
    return "%s%.1fs".format(sign, absMs / 1000f)
}

private fun speedLabel(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"

private fun resizeLabel(mode: Int): String =
    ResizeModes.firstOrNull { it.first == mode }?.second ?: "FIT"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    else -> (this as? ContextWrapper)?.baseContext?.findActivity()
}
