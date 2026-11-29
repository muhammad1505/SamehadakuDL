package app.samehadaku.dl.data.autocheck

import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCheckPolicyTest {

    private val intervalMinutes = 60
    private val intervalMillis = TimeUnit.MINUTES.toMillis(intervalMinutes.toLong())

    @Test
    fun `never checked is due`() {
        assertTrue(isAutoCheckDue(lastCheckAt = 0L, now = 1_000L, intervalMinutes = intervalMinutes))
    }

    @Test
    fun `just before the interval is not due`() {
        val now = 10 * intervalMillis
        assertFalse(
            isAutoCheckDue(
                lastCheckAt = now - intervalMillis + 1,
                now = now,
                intervalMinutes = intervalMinutes,
            ),
        )
    }

    @Test
    fun `exact interval is due`() {
        val now = 10 * intervalMillis
        assertTrue(
            isAutoCheckDue(
                lastCheckAt = now - intervalMillis,
                now = now,
                intervalMinutes = intervalMinutes,
            ),
        )
    }

    @Test
    fun `clock moving backwards does not retrigger`() {
        assertFalse(
            isAutoCheckDue(
                lastCheckAt = 5_000L,
                now = 1_000L,
                intervalMinutes = intervalMinutes,
            ),
        )
    }

    @Test
    fun `failure backoff starts at half an hour and is capped`() {
        assertEquals(0L, autoCheckBackoffMinutes(0))
        assertEquals(30L, autoCheckBackoffMinutes(1))
        assertEquals(60L, autoCheckBackoffMinutes(2))
        assertEquals(120L, autoCheckBackoffMinutes(3))
        assertEquals(240L, autoCheckBackoffMinutes(4))
        assertEquals(MAX_AUTO_CHECK_BACKOFF_MINUTES.toLong(), autoCheckBackoffMinutes(5))
        assertEquals(MAX_AUTO_CHECK_BACKOFF_MINUTES.toLong(), autoCheckBackoffMinutes(12))
    }

    @Test
    fun `deferral blocks checks only until its timestamp`() {
        assertTrue(isAutoCheckDeferred(now = 1_000L, deferUntil = 2_000L))
        assertFalse(isAutoCheckDeferred(now = 2_000L, deferUntil = 2_000L))
        assertFalse(isAutoCheckDeferred(now = 3_000L, deferUntil = 0L))
    }

    @Test
    fun `interval below WorkManager minimum is clamped`() {
        val now = 10 * TimeUnit.MINUTES.toMillis(MIN_AUTO_CHECK_MINUTES.toLong())
        val minimum = TimeUnit.MINUTES.toMillis(MIN_AUTO_CHECK_MINUTES.toLong())
        assertFalse(
            isAutoCheckDue(
                lastCheckAt = now - minimum + 1,
                now = now,
                intervalMinutes = 1,
            ),
        )
        assertTrue(
            isAutoCheckDue(
                lastCheckAt = now - minimum,
                now = now,
                intervalMinutes = 1,
            ),
        )
    }
}
