package app.samehadaku.dl.core

import java.time.ZoneId
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportReminderPolicyTest {

    private val hour = TimeUnit.HOURS.toMillis(1)
    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 20_000L * day

    @Test
    fun `first launch shows the reminder`() {
        assertTrue(
            SupportReminderPolicy.shouldShow(
                nowMillis = now,
                lastShownAt = 0L,
                lastShownDay = 0L,
                shownCount = 0,
                today = 20_000L,
            ),
        )
    }

    @Test
    fun `same day keeps quiet until the gap has passed`() {
        assertFalse(
            SupportReminderPolicy.shouldShow(
                nowMillis = now,
                lastShownAt = now - 3 * hour,
                lastShownDay = 20_000L,
                shownCount = 1,
                today = 20_000L,
            ),
        )
        assertTrue(
            SupportReminderPolicy.shouldShow(
                nowMillis = now,
                lastShownAt = now - 4 * hour,
                lastShownDay = 20_000L,
                shownCount = 1,
                today = 20_000L,
            ),
        )
    }

    @Test
    fun `fourth prompt in one day is blocked`() {
        assertFalse(
            SupportReminderPolicy.shouldShow(
                nowMillis = now,
                lastShownAt = now - 5 * hour,
                lastShownDay = 20_000L,
                shownCount = SupportReminderPolicy.MAX_PER_DAY,
                today = 20_000L,
            ),
        )
    }

    @Test
    fun `new day resets the daily count`() {
        assertTrue(
            SupportReminderPolicy.shouldShow(
                nowMillis = now + day,
                lastShownAt = now - hour,
                lastShownDay = 20_000L,
                shownCount = SupportReminderPolicy.MAX_PER_DAY,
                today = 20_001L,
            ),
        )
    }

    @Test
    fun `clock moving backwards stays quiet`() {
        assertFalse(
            SupportReminderPolicy.shouldShow(
                nowMillis = now,
                lastShownAt = now + hour,
                lastShownDay = 20_000L,
                shownCount = 1,
                today = 20_000L,
            ),
        )
    }

    @Test
    fun `invalid timestamp never shows`() {
        assertFalse(
            SupportReminderPolicy.shouldShow(
                nowMillis = 0L,
                lastShownAt = 0L,
                lastShownDay = 0L,
                shownCount = 0,
                today = 0L,
            ),
        )
    }

    @Test
    fun `local day follows the requested time zone`() {
        // 2026-01-01 17:30 UTC is already 2026-01-02 in Jakarta.
        val instant = 1_767_288_600_000L
        assertEquals(20454L, SupportReminderPolicy.localDay(instant, ZoneId.of("UTC")))
        assertEquals(20455L, SupportReminderPolicy.localDay(instant, ZoneId.of("Asia/Jakarta")))
    }
}
