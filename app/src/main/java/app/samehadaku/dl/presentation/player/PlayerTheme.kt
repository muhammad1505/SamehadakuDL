package app.samehadaku.dl.presentation.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The player's own accent palette. The rest of the app keeps the brand cyan;
 * only the cinema surface follows this choice so the video chrome can be tuned
 * without changing every other screen.
 */
internal enum class PlayerTheme(
    val label: String,
    val accent: Color,
    val secondary: Color,
) {
    NEON("Neon", Color(0xFF48D7FF), Color(0xFF8B5CFF)),
    PURPLE("Ungu", Color(0xFFB470FF), Color(0xFFFF55C8)),
    PINK("Pink", Color(0xFFFF54D0), Color(0xFF7A7CFF)),
}

internal val LocalPlayerAccent = staticCompositionLocalOf { PlayerTheme.NEON.accent }
internal val LocalPlayerAccentSecondary = staticCompositionLocalOf { PlayerTheme.NEON.secondary }

internal val playerAccent: Color
    @Composable get() = LocalPlayerAccent.current

internal val playerAccentSecondary: Color
    @Composable get() = LocalPlayerAccentSecondary.current
