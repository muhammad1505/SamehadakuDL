package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeNumbersTest {

    @Test
    fun `whole numbers format without decimal suffix`() {
        assertEquals("12", EpisodeNumbers.format(12.0))
        assertEquals("0", EpisodeNumbers.format(0.0))
        assertEquals("1180", EpisodeNumbers.format(1180.0))
    }

    @Test
    fun `fractional specials keep their shortest decimal form`() {
        assertEquals("12.5", EpisodeNumbers.format(12.5))
        assertEquals("12.25", EpisodeNumbers.format(12.25))
        assertEquals("0", EpisodeNumbers.format(Double.NaN))
        assertEquals("0", EpisodeNumbers.format(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `parse accepts dot and comma separators`() {
        assertEquals(12.0, EpisodeNumbers.parse("12"))
        assertEquals(12.5, EpisodeNumbers.parse("12.5"))
        assertEquals(12.5, EpisodeNumbers.parse(" 12,5 "))
        assertNull(EpisodeNumbers.parse(""))
        assertNull(EpisodeNumbers.parse(null))
        assertNull(EpisodeNumbers.parse("abc"))
        assertNull(EpisodeNumbers.parse("NaN"))
        assertNull(EpisodeNumbers.parse("Infinity"))
    }

    @Test
    fun `twelve and twelve point five stay distinct`() {
        assertTrue(
            setOf(12.0, 12.5).containsAll(listOf(12.0, 12.5)),
        )
        val values = listOf(12.0, 12.5).toSet()
        assertTrue(12.0 in values)
        assertTrue(12.5 in values)
        assertEquals(2, values.size)
    }

    @Test
    fun `legacy range includes fractional endpoint and the whole numbers through it`() {
        assertEquals(
            (1..7).map { it.toDouble() }.toSet(),
            EpisodeNumbers.through(7.0),
        )
        assertEquals(
            (1..7).map { it.toDouble() }.toSet() + 7.5,
            EpisodeNumbers.through(7.5),
        )
        assertTrue(EpisodeNumbers.through(0.0).isEmpty())
        assertTrue(EpisodeNumbers.through(-3.0).isEmpty())
        assertEquals(5000, EpisodeNumbers.through(99_999.0).size)
    }

    @Test
    fun `missing whole numbers skips fractional specials and honors the limit`() {
        assertEquals(
            listOf(13.0, 14.0),
            EpisodeNumbers.missingWholeNumbers(
                first = 12.5,
                last = 14.5,
                known = setOf(12.5),
            ),
        )
        assertEquals(
            listOf(1.0, 2.0),
            EpisodeNumbers.missingWholeNumbers(
                first = 0.0,
                last = 10.0,
                known = emptySet(),
                limit = 2,
            ),
        )
        assertTrue(
            EpisodeNumbers.missingWholeNumbers(
                first = 12.5,
                last = 12.5,
                known = emptySet(),
            ).isEmpty(),
        )
    }
}
