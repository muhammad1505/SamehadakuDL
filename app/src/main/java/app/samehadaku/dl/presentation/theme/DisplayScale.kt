package app.samehadaku.dl.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.samehadaku.dl.core.DisplayScalePolicy

/**
 * Applies [DisplayScalePolicy] around the whole Compose tree once, so every
 * screen, dialog and bottom bar uses the same compact scale. Keeping this in
 * one place avoids per-screen breakpoints that would drift apart over time.
 */
@Composable
fun AppDisplayScale(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val windowWidthDp = LocalConfiguration.current.screenWidthDp
    val densityScale = DisplayScalePolicy.densityScale(windowWidthDp)
    val fontScale = DisplayScalePolicy.fontScale(density.fontScale, windowWidthDp)

    if (densityScale == 1f && fontScale == density.fontScale) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(
                density = density.density * densityScale,
                fontScale = fontScale,
            ),
        ) {
            content()
        }
    }
}
