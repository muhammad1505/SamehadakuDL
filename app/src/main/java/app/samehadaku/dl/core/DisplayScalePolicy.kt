package app.samehadaku.dl.core

/**
 * Keeps the Compose UI compact across devices.
 *
 * Some phones report a very narrow logical width when the system display size is
 * set large. Every `dp` then looks huge because the same 360dp design is squeezed
 * into e.g. 300dp. Scaling the density down only when the window is narrower than
 * the design width restores the intended proportions without asking the user to
 * change system settings.
 *
 * Font scale is capped separately: accessibility text may still grow, but not so
 * much that fixed-height navigation bars, chips and cards clip their contents.
 */
object DisplayScalePolicy {

    /** Logical width the screens were designed for. */
    const val designWidthDp = 360

    /** Never shrink beyond this, so text does not become unreadably small. */
    const val minDensityScale = 0.62f

    /** Largest font scale allowed on phones. */
    const val maxPhoneFontScale = 1.15f

    /** Tablets have room for slightly larger text. */
    const val maxLargeFontScale = 1.25f

    /** Window width from which the layout is treated as a large screen. */
    const val largeWindowDp = 600

    /**
     * Factor applied to the display density. A 300dp window is widened to the
     * 360dp design width by using 0.83x density; wider windows stay unchanged.
     */
    fun densityScale(windowWidthDp: Int): Float {
        if (windowWidthDp <= 0) return 1f
        return (windowWidthDp.toFloat() / designWidthDp).coerceIn(minDensityScale, 1f)
    }

    /** System font scale with an upper bound that keeps fixed layouts intact. */
    fun fontScale(systemFontScale: Float, windowWidthDp: Int): Float {
        if (systemFontScale <= 0f) return 1f
        val cap = if (windowWidthDp >= largeWindowDp) {
            maxLargeFontScale
        } else {
            maxPhoneFontScale
        }
        return systemFontScale.coerceAtMost(cap)
    }
}
