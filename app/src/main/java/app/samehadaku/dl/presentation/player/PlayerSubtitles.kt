package app.samehadaku.dl.presentation.player

import android.graphics.Color
import android.util.TypedValue
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView

/**
 * Embedded (soft) subtitle tracks are drawn by Media3's own [PlayerView], not by
 * the player's text layer. Left to its defaults, that renderer follows the cue
 * styling or the system caption style, which usually paints an opaque black box
 * behind every line and keeps heavy outlines. On a softsub track that reads as a
 * black bar over the picture.
 *
 * The player already draws side-loaded text as white with a soft shadow, so the
 * embedded renderer is configured the same way and forced to ignore the cue's
 * own background/font styling.
 */
@OptIn(UnstableApi::class)
internal fun PlayerView.configureEmbeddedSubtitles(
    sizeFactor: Float,
    bottomPaddingFraction: Float,
) {
    val view = subtitleView ?: return
    view.setApplyEmbeddedStyles(false)
    view.setApplyEmbeddedFontSizes(false)
    view.setStyle(
        CaptionStyleCompat(
            Color.WHITE,
            Color.TRANSPARENT,
            Color.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            Color.BLACK,
            null,
        ),
    )
    view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * sizeFactor)
    // Media3 hugs the bottom edge by default, which sits under the gesture bar
    // and too far from the picture the user is reading. The chosen fraction keeps
    // softsubs on the same line as the player's own text layer.
    view.setBottomPaddingFraction(bottomPaddingFraction.coerceIn(0f, 0.6f))
}

/**
 * Bottom offset for embedded subtitles, as a fraction of the view height.
 *
 * [extraFraction] is the user's position setting; [controlsVisible] lifts the
 * text above the control deck so the caption is not covered while scrubbing.
 */
internal fun embeddedSubtitleBottomFraction(
    controlsVisible: Boolean,
    isLandscape: Boolean,
    screenHeightDp: Int,
    extraFraction: Float,
): Float {
    if (screenHeightDp <= 0) return DEFAULT_BOTTOM_FRACTION + extraFraction
    val clearanceDp = when {
        controlsVisible -> if (isLandscape) LANDSCAPE_CONTROLS_DP else PORTRAIT_CONTROLS_DP
        else -> IDLE_DP
    }
    val base = (clearanceDp + SAFE_AREA_DP) / screenHeightDp.toFloat()
    return base + extraFraction.coerceIn(0f, MAX_EXTRA_FRACTION)
}

private const val IDLE_DP = 44f
private const val PORTRAIT_CONTROLS_DP = 186f
private const val LANDSCAPE_CONTROLS_DP = 136f
/** Keeps the text above the gesture bar when the system does not report it here. */
private const val SAFE_AREA_DP = 28f
private const val DEFAULT_BOTTOM_FRACTION = 0.09f
private const val MAX_EXTRA_FRACTION = 0.30f
