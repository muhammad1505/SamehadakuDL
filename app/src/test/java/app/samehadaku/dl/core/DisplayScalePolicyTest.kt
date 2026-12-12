package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayScalePolicyTest {

    @Test
    fun `windows at the design width keep the system density`() {
        assertEquals(1f, DisplayScalePolicy.densityScale(360), 0.001f)
        assertEquals(1f, DisplayScalePolicy.densityScale(412), 0.001f)
        assertEquals(1f, DisplayScalePolicy.densityScale(800), 0.001f)
    }

    @Test
    fun `narrow windows are scaled down to the design width`() {
        assertEquals(0.8889f, DisplayScalePolicy.densityScale(320), 0.001f)
        assertEquals(0.6667f, DisplayScalePolicy.densityScale(240), 0.001f)
        assertEquals(0.75f, DisplayScalePolicy.densityScale(270), 0.001f)
    }

    @Test
    fun `density scale never drops below the readability floor`() {
        assertEquals(
            DisplayScalePolicy.minDensityScale,
            DisplayScalePolicy.densityScale(120),
            0.001f,
        )
        assertEquals(1f, DisplayScalePolicy.densityScale(0), 0.001f)
        assertEquals(1f, DisplayScalePolicy.densityScale(-1), 0.001f)
    }

    @Test
    fun `phone font scale is capped so fixed chrome stays intact`() {
        assertEquals(1.15f, DisplayScalePolicy.fontScale(1.5f, 360), 0.001f)
        assertEquals(1.15f, DisplayScalePolicy.fontScale(2f, 412), 0.001f)
        assertEquals(1f, DisplayScalePolicy.fontScale(1f, 320), 0.001f)
        assertEquals(0.85f, DisplayScalePolicy.fontScale(0.85f, 360), 0.001f)
    }

    @Test
    fun `tablets allow slightly larger text`() {
        assertEquals(1.25f, DisplayScalePolicy.fontScale(1.5f, 600), 0.001f)
        assertEquals(1.25f, DisplayScalePolicy.fontScale(2f, 900), 0.001f)
    }

    @Test
    fun `invalid font scale falls back to one`() {
        assertEquals(1f, DisplayScalePolicy.fontScale(0f, 360), 0.001f)
        assertEquals(1f, DisplayScalePolicy.fontScale(-2f, 360), 0.001f)
    }
}
