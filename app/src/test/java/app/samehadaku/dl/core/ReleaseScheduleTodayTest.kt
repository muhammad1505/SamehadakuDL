package app.samehadaku.dl.core

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseScheduleTodayTest {

    private fun localMondayNoon(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 21, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `day name follows the device calendar`() {
        val monday = localMondayNoon()
        assertEquals("Senin", ReleaseSchedulePolicy.dayName(monday))
        assertEquals(
            "Selasa",
            ReleaseSchedulePolicy.dayName(monday + 24L * 60L * 60L * 1000L),
        )
    }

    @Test
    fun `isToday matches the day label ignoring case`() {
        val monday = localMondayNoon()
        assertTrue(ReleaseSchedulePolicy.isToday("Senin", monday))
        assertTrue(ReleaseSchedulePolicy.isToday("senin", monday))
        assertFalse(ReleaseSchedulePolicy.isToday("Selasa", monday))
    }
}
