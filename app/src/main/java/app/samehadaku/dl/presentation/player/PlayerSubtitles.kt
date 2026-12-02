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
internal fun PlayerView.configureEmbeddedSubtitles(sizeFactor: Float) {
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
}
