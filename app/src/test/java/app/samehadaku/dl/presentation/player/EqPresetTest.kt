package app.samehadaku.dl.presentation.player

import org.junit.Assert.assertEquals
import org.junit.Test

class EqPresetTest {

    @Test
    fun `empty preference becomes a flat curve`() {
        assertEquals(List(EqPreset.CUSTOM_BANDS.size) { 0 }, EqPreset.parseBands(null))
        assertEquals(List(EqPreset.CUSTOM_BANDS.size) { 0 }, EqPreset.parseBands(""))
    }

    @Test
    fun `stored levels are read back in order`() {
        assertEquals(listOf(3, -4, 0, 12, -12), EqPreset.parseBands("3,-4,0,12,-12"))
    }

    @Test
    fun `out of range and broken values are clamped or ignored`() {
        assertEquals(listOf(12, -12, 0, 0, 0), EqPreset.parseBands("99,-99,abc,,"))
    }

    @Test
    fun `missing bands fall back to zero`() {
        assertEquals(listOf(5, 0, 0, 0, 0), EqPreset.parseBands("5"))
    }
}
