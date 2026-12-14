@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package app.samehadaku.dl.presentation.player

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.samehadaku.dl.R
import app.samehadaku.dl.presentation.theme.PlusJakartaSans

/**
 * Subtitle looks the user can pick in the player. Only the ids are stored, so a
 * font can be renamed or reordered without breaking saved preferences.
 */
internal enum class SubtitleFont(val id: String, val label: String, val hint: String) {
    JAKARTA("jakarta", "Jakarta", "Bawaan aplikasi"),
    ATKINSON("atkinson", "Atkinson", "Paling mudah dibaca"),
    FREDOKA("fredoka", "Fredoka", "Bulat dan ramah");

    val family: FontFamily
        get() = when (this) {
            JAKARTA -> PlusJakartaSans
            ATKINSON -> AtkinsonFamily
            FREDOKA -> FredokaFamily
        }

    companion object {
        fun fromId(id: String?): SubtitleFont = entries.firstOrNull { it.id == id } ?: JAKARTA
    }
}

internal val SubtitleColorChoices = listOf(
    "Putih" to 0xFFFFFFFF.toInt(),
    // Soft tones: less glare than pure white on a dark scene.
    "Kuning" to 0xFFFFE9A8.toInt(),
    "Hijau" to 0xFFB9F6CA.toInt(),
    "Biru" to 0xFFB3E5FC.toInt(),
    "Pink" to 0xFFF8BBD0.toInt(),
)

/** Outline width in pixels, drawn under the filled text. */
internal const val SUBTITLE_OUTLINE_WIDTH = 5f

private val AtkinsonFamily = FontFamily(
    Font(resId = R.font.atkinson_hyperlegible, weight = FontWeight.Normal),
    Font(resId = R.font.atkinson_hyperlegible_bold, weight = FontWeight.Bold),
)

private val FredokaFamily = FontFamily(
    Font(
        resId = R.font.brand_display,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.brand_display,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)
