package app.samehadaku.dl.data.update

import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckPolicyTest {

    private val hour = TimeUnit.HOURS.toMillis(1)
    private val minute = TimeUnit.MINUTES.toMillis(1)
    private val now = 10_000L * hour

    @Test
    fun `first ever lookup runs immediately`() {
        assertTrue(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = 0L,
                lastFailureAt = 0L,
            ),
        )
    }

    @Test
    fun `successful lookup waits three hours`() {
        assertFalse(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now - 2 * hour,
                lastFailureAt = 0L,
            ),
        )
        assertTrue(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now - 3 * hour,
                lastFailureAt = 0L,
            ),
        )
    }

    @Test
    fun `failed lookup retries after fifteen minutes`() {
        assertFalse(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now - 10 * hour,
                lastFailureAt = now - 14 * minute,
            ),
        )
        assertTrue(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now - 10 * hour,
                lastFailureAt = now - 15 * minute,
            ),
        )
    }

    @Test
    fun `a newer success uses the normal interval over an old failure`() {
        assertFalse(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now - hour,
                lastFailureAt = now - 6 * hour,
            ),
        )
    }

    @Test
    fun `clock moving backwards does not retrigger`() {
        assertFalse(
            UpdateCheckPolicy.shouldLookup(
                now = now,
                lastSuccessAt = now + hour,
                lastFailureAt = 0L,
            ),
        )
    }
}
