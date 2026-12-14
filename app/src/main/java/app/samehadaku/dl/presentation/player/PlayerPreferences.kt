package app.samehadaku.dl.presentation.player

import android.content.Context
import androidx.media3.ui.AspectRatioFrameLayout

/** Highest subtitle lift, as a fraction of the player height. */
internal const val MAX_SUBTITLE_BOTTOM = 0.30f

/**
 * Player rules the user sets stay in place for the next video. Opening another
 * episode used to snap the scale back to "Pas" and the speed back to 1x, which
 * forced the same adjustment on every playback.
 */
internal class PlayerPreferences(context: Context) {

    private val preferences =
        context.getSharedPreferences("player_preferences", Context.MODE_PRIVATE)

    var resizeMode: Int
        get() = preferences.getInt(KEY_RESIZE_MODE, AspectRatioFrameLayout.RESIZE_MODE_FIT)
        set(value) = preferences.edit().putInt(KEY_RESIZE_MODE, value).apply()

    var speed: Float
        get() = preferences.getFloat(KEY_SPEED, 1f).coerceIn(MIN_SPEED, MAX_SPEED)
        set(value) = preferences.edit().putFloat(KEY_SPEED, value).apply()

    var subtitleSize: Float
        get() = preferences.getFloat(KEY_SUBTITLE_SIZE, 1f).coerceIn(MIN_SUBTITLE_SIZE, MAX_SUBTITLE_SIZE)
        set(value) = preferences.edit().putFloat(KEY_SUBTITLE_SIZE, value).apply()

    var subtitleBottom: Float
        get() = preferences.getFloat(KEY_SUBTITLE_BOTTOM, 0f).coerceIn(0f, MAX_SUBTITLE_BOTTOM)
        set(value) = preferences.edit().putFloat(KEY_SUBTITLE_BOTTOM, value).apply()

    /** [SubtitleFont] id; unknown values fall back to the app font. */
    var subtitleFont: String
        get() = preferences.getString(KEY_SUBTITLE_FONT, SubtitleFont.JAKARTA.id).orEmpty()
        set(value) = preferences.edit().putString(KEY_SUBTITLE_FONT, value).apply()

    /** Filled text colour as ARGB. */
    var subtitleColor: Int
        get() = preferences.getInt(KEY_SUBTITLE_COLOR, DEFAULT_SUBTITLE_COLOR)
        set(value) = preferences.edit().putInt(KEY_SUBTITLE_COLOR, value).apply()

    var subtitleOutline: Boolean
        get() = preferences.getBoolean(KEY_SUBTITLE_OUTLINE, true)
        set(value) = preferences.edit().putBoolean(KEY_SUBTITLE_OUTLINE, value).apply()

    var subtitleBackground: Boolean
        get() = preferences.getBoolean(KEY_SUBTITLE_BACKGROUND, false)
        set(value) = preferences.edit().putBoolean(KEY_SUBTITLE_BACKGROUND, value).apply()

    var subtitleSyncMs: Long
        get() = preferences.getLong(KEY_SUBTITLE_SYNC, 0L).coerceIn(-MAX_SUBTITLE_SYNC, MAX_SUBTITLE_SYNC)
        set(value) = preferences.edit().putLong(KEY_SUBTITLE_SYNC, value).apply()

    var decoderMode: String
        get() = preferences.getString(KEY_DECODER, "AUTO").orEmpty()
        set(value) = preferences.edit().putString(KEY_DECODER, value).apply()

    var eqPreset: String
        get() = preferences.getString(KEY_EQ_PRESET, "NORMAL").orEmpty()
        set(value) = preferences.edit().putString(KEY_EQ_PRESET, value).apply()

    /** Five manual EQ band levels in dB, stored as "0,0,0,0,0". */
    var eqCustomBands: String
        get() = preferences.getString(KEY_EQ_CUSTOM, "0,0,0,0,0").orEmpty()
        set(value) = preferences.edit().putString(KEY_EQ_CUSTOM, value).apply()

    var loudnessBoost: Int
        get() = preferences.getInt(KEY_LOUDNESS, 100).coerceIn(100, 150)
        set(value) = preferences.edit().putInt(KEY_LOUDNESS, value).apply()

    var backgroundPlay: Boolean
        get() = preferences.getBoolean(KEY_BACKGROUND_PLAY, false)
        set(value) = preferences.edit().putBoolean(KEY_BACKGROUND_PLAY, value).apply()

    var longPressHintSeen: Boolean
        get() = preferences.getBoolean(KEY_LONG_PRESS_HINT, false)
        set(value) = preferences.edit().putBoolean(KEY_LONG_PRESS_HINT, value).apply()

    var playerTheme: String
        get() = preferences.getString(KEY_PLAYER_THEME, PlayerTheme.NEON.name).orEmpty()
        set(value) = preferences.edit().putString(KEY_PLAYER_THEME, value).apply()

    private companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2f
        const val MAX_SUBTITLE_SYNC = 5_000L
        const val MIN_SUBTITLE_SIZE = 0.6f
        const val MAX_SUBTITLE_SIZE = 2.5f
        const val KEY_RESIZE_MODE = "resize_mode"
        const val KEY_SPEED = "speed"
        const val KEY_SUBTITLE_SIZE = "subtitle_size"
        const val KEY_SUBTITLE_BOTTOM = "subtitle_bottom"
        const val KEY_SUBTITLE_SYNC = "subtitle_sync"
        const val KEY_SUBTITLE_FONT = "subtitle_font"
        const val KEY_SUBTITLE_COLOR = "subtitle_color"
        const val KEY_SUBTITLE_OUTLINE = "subtitle_outline"
        const val KEY_SUBTITLE_BACKGROUND = "subtitle_background"
        const val DEFAULT_SUBTITLE_COLOR = -0x1
        const val KEY_DECODER = "decoder_mode"
        const val KEY_EQ_PRESET = "eq_preset"
        const val KEY_EQ_CUSTOM = "eq_custom_bands"
        const val KEY_LOUDNESS = "loudness_boost"
        const val KEY_BACKGROUND_PLAY = "background_play"
        const val KEY_LONG_PRESS_HINT = "long_press_hint_seen"
        const val KEY_PLAYER_THEME = "player_theme"
    }
}
