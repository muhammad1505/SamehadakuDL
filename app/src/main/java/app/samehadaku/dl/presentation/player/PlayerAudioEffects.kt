package app.samehadaku.dl.presentation.player

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import timber.log.Timber
import kotlin.math.roundToInt

/**
 * Equalizer presets and a loudness boost for the internal player.
 *
 * Both effects follow ExoPlayer's audio session id, which is only known after
 * playback starts, so [attach] is called from the player listener rather than at
 * construction time.
 */
internal enum class EqPreset(
    val label: String,
    val badge: String,
    val description: String,
) {
    NORMAL("Normal", "NORM", "Suara asli tanpa warna tambahan"),
    BASS("Cinema Bass", "BASS", "Bass dalam, cocok untuk aksi dan film"),
    VOCAL("Vocal Boost", "VOCL", "Dialog dan vokal lebih maju"),
    TREBLE("Treble Boost", "TREB", "High lebih jernih untuk detail dan efek"),
    ROCK("Rock", "ROCK", "Low dan high tegas, mid sedikit mundur"),
    NIGHT("Night Mode", "NITE", "Suara rata dan lebih tenang untuk malam"),
    CUSTOM("Kustom", "CUST", "Atur lima band sesuai selera"),
    ;

    companion object {
        /** Manual bands, from low to high, shown as approximate frequencies. */
        val CUSTOM_BANDS = listOf("60", "230", "910", "3.6k", "14k")
        const val CUSTOM_MAX_DB = 12

        /** Keeps stored or restored levels at the five supported bands. */
        fun normalizeBands(values: List<Int>): List<Int> = List(CUSTOM_BANDS.size) { index ->
            (values.getOrNull(index) ?: 0).coerceIn(-CUSTOM_MAX_DB, CUSTOM_MAX_DB)
        }

        /** Reads the comma-separated levels persisted in player preferences. */
        fun parseBands(raw: String?): List<Int> =
            normalizeBands(raw?.split(',')?.map { it.trim().toIntOrNull() ?: 0 }.orEmpty())
    }
}

internal class PlayerAudioEffects {

    private var equalizer: Equalizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var sessionId = C.AUDIO_SESSION_ID_UNSET
    private var currentPreset = EqPreset.NORMAL
    private var currentBoost = 100
    private var customBands: List<Int> = EqPreset.normalizeBands(emptyList())

    /** True once the platform provided an equalizer for the current session. */
    val hasEqualizer: Boolean get() = equalizer != null

    /** Attaches the effects to ExoPlayer's audio session, ignoring repeats. */
    fun attach(id: Int) {
        if (id == C.AUDIO_SESSION_ID_UNSET || id == 0 || id == sessionId) return
        release()
        sessionId = id
        equalizer = runCatching {
            Equalizer(0, id).apply { enabled = true }
        }.onFailure { Timber.w(it, "Equalizer tidak tersedia") }.getOrNull()
        loudness = runCatching {
            LoudnessEnhancer(id).apply { enabled = true }
        }.onFailure { Timber.w(it, "Loudness enhancer tidak tersedia") }.getOrNull()
        // The session usually appears after the user already picked a preset,
        // so reapply the current selection to the fresh effect instances.
        applyPreset(currentPreset)
        applyBoost(currentBoost)
    }

    fun apply(preset: EqPreset, boostPercent: Int, bands: List<Int> = customBands) {
        currentPreset = preset
        currentBoost = boostPercent
        customBands = EqPreset.normalizeBands(bands)
        applyPreset(preset)
        applyBoost(boostPercent)
    }

    private fun applyPreset(preset: EqPreset) {
        val eq = equalizer ?: return
        runCatching {
            val bands = eq.numberOfBands.toInt()
            if (bands <= 0) return
            val range = eq.bandLevelRange
            val max = range[1].toFloat()
            val min = range[0].toFloat()
            for (band in 0 until bands) {
                val position = if (bands == 1) 0.5f else band.toFloat() / (bands - 1)
                val factor = factorOf(preset, position).coerceIn(-1f, 1f)
                val level = (max * factor).coerceIn(min, max).toInt().toShort()
                eq.setBandLevel(band.toShort(), level)
            }
        }.onFailure { Timber.w(it, "Preset equalizer gagal diterapkan") }
    }

    /**
     * Response curve of a preset, where [position] runs from 0 (lowest band) to
     * 1 (highest band) and the result is a fraction of the device's level range.
     */
    private fun factorOf(preset: EqPreset, position: Float): Float = when (preset) {
        // Flat response.
        EqPreset.NORMAL -> 0f
        // Lift the low end, keep a little sparkle on top.
        EqPreset.BASS -> when {
            position < 0.34f -> 0.75f
            position > 0.72f -> 0.25f
            else -> -0.15f
        }
        // Pull the mids forward and trim the extremes.
        EqPreset.VOCAL -> when {
            position in 0.3f..0.7f -> 0.6f
            else -> -0.2f
        }
        // Bright top end without thinning the body of the sound.
        EqPreset.TREBLE -> when {
            position > 0.66f -> 0.75f
            position < 0.33f -> 0.12f
            else -> -0.1f
        }
        // Classic smile curve: strong lows, strong highs, relaxed mids.
        EqPreset.ROCK -> when {
            position < 0.22f -> 0.7f
            position > 0.78f -> 0.55f
            else -> -0.3f
        }
        // Soften the highs and lift the lows slightly so late-night listening
        // stays intelligible at low volume.
        EqPreset.NIGHT -> when {
            position > 0.7f -> -0.45f
            position < 0.3f -> 0.2f
            else -> 0.05f
        }
        // Spread the five manual bands across however many the device exposes.
        EqPreset.CUSTOM -> {
            val index = (position * (customBands.size - 1))
                .roundToInt()
                .coerceIn(0, customBands.lastIndex)
            customBands[index].toFloat() / EqPreset.CUSTOM_MAX_DB
        }
    }

    private fun applyBoost(boostPercent: Int) {
        val enhancer = loudness ?: return
        runCatching {
            val percent = boostPercent.coerceIn(100, 150)
            // 100% is untouched audio; 150% adds about 10 dB, which is loud
            // enough to help quiet dialogue without clipping immediately.
            val gainMb = (percent - 100) * 20
            enhancer.setTargetGain(gainMb)
            enhancer.enabled = percent > 100
        }.onFailure { Timber.w(it, "Loudness boost gagal diterapkan") }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        loudness = null
        sessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
