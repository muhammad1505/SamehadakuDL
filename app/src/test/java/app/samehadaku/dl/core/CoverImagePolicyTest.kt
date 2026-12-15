package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverImagePolicyTest {

    @Test
    fun `small poster is not sampled`() {
        assertEquals(1, CoverImagePolicy.sampleSize(256, 360))
        assertEquals(1, CoverImagePolicy.sampleSize(512, 512))
    }

    @Test
    fun `large poster steps down by powers of two`() {
        assertEquals(2, CoverImagePolicy.sampleSize(600, 800))
        assertEquals(2, CoverImagePolicy.sampleSize(1024, 1024))
        assertEquals(4, CoverImagePolicy.sampleSize(1025, 1025))
        assertEquals(4, CoverImagePolicy.sampleSize(2048, 1024))
    }

    @Test
    fun `sampled poster stays within the configured edge`() {
        val width = 4000
        val height = 6000
        val sample = CoverImagePolicy.sampleSize(width, height)
        assertTrue(width / sample <= CoverImagePolicy.MAX_DIMENSION)
        assertTrue(height / sample <= CoverImagePolicy.MAX_DIMENSION)
    }

    @Test
    fun `invalid dimensions fall back to full size`() {
        assertEquals(1, CoverImagePolicy.sampleSize(0, 100))
        assertEquals(1, CoverImagePolicy.sampleSize(100, -1))
        assertEquals(1, CoverImagePolicy.sampleSize(100, 100, maxDimension = 0))
    }
}
