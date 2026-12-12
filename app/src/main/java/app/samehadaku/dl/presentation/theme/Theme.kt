package app.samehadaku.dl.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MidnightGlassColors = darkColorScheme(
    primary = BrandPrimary,
    onPrimary = Ink,
    primaryContainer = Color(0xFF3A1150),
    onPrimaryContainer = Color(0xFFF3DDFF),
    secondary = BrandAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF241B4D),
    onSecondaryContainer = Color(0xFFE0D9FF),
    tertiary = BrandPink,
    onTertiary = Ink,
    background = Midnight,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF241A33),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF4A3A5E),
    outlineVariant = Color(0xFF332545),
    error = Danger,
    onError = Ink,
    errorContainer = Color(0xFF3A1722),
    onErrorContainer = Color(0xFFFFC7D0),
    inverseSurface = Color(0xFFE7F1FF),
    inverseOnSurface = Ink,
    inversePrimary = BrandPrimaryDark,
    surfaceTint = BrandPrimary,
)

/**
 * The redesigned app intentionally uses a fixed midnight glass theme so the
 * brand palette, artwork and glass surfaces stay consistent on every device.
 */
@Composable
fun SamehadakuTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = true,
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MidnightGlassColors,
        typography = SamehadakuTypography,
    ) {
        AppDisplayScale(content)
    }
}
