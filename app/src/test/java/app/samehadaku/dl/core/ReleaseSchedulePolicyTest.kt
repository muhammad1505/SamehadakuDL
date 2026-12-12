package app.samehadaku.dl.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseSchedulePolicyTest {

    @Test
    fun `a recent schedule cache is usable`() {
        val now = 1_700_000_000_000L

        assertTrue(ReleaseSchedulePolicy.isCacheUsable(now - 1_000L, now))
        assertTrue(ReleaseSchedulePolicy.isCacheUsable(now, now))
        assertTrue(
            ReleaseSchedulePolicy.isCacheUsable(
                now - ReleaseSchedulePolicy.cacheMaxAgeMs,
                now,
            ),
        )
    }

    @Test
    fun `a schedule cache older than a week is ignored`() {
        val now = 1_700_000_000_000L

        assertFalse(
            ReleaseSchedulePolicy.isCacheUsable(
                now - ReleaseSchedulePolicy.cacheMaxAgeMs - 1L,
                now,
            ),
        )
    }

    @Test
    fun `missing or implausible timestamps are ignored`() {
        val now = 1_700_000_000_000L

        assertFalse(ReleaseSchedulePolicy.isCacheUsable(0L, now))
        assertFalse(ReleaseSchedulePolicy.isCacheUsable(-1L, now))
        assertFalse(
            ReleaseSchedulePolicy.isCacheUsable(
                now + ReleaseSchedulePolicy.clockToleranceMs + 1L,
                now,
            ),
        )
    }
}
