package app.samehadaku.dl.core

import app.samehadaku.dl.domain.model.ReleaseScheduleItem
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

    @Test
    fun `today combines both sites and drops duplicate titles`() {
        val monday = localMondayNoon()
        val items = listOf(
            ReleaseScheduleItem(day = "Senin", title = "One Piece", time = "19:00"),
            ReleaseScheduleItem(day = "Selasa", title = "Blue Lock", time = "20:00"),
            ReleaseScheduleItem(day = "Senin", title = "one-piece", time = "19:30"),
            ReleaseScheduleItem(day = "Senin", title = "Solo Leveling", time = "21:00"),
        )
        val today = ReleaseSchedulePolicy.today(items, monday)
        assertEquals(listOf("One Piece", "Solo Leveling"), today.map { it.title })
        assertEquals("19:00", today.first().time)
    }
}
