package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionPolicyTest {

    @Test
    fun `unknown total never finishes`() {
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 0, lastEpisode = 12, remainingFiles = 0))
    }

    @Test
    fun `not every episode downloaded keeps the subscription`() {
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 11, remainingFiles = 0))
    }

    @Test
    fun `files still present keep the subscription`() {
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 12, remainingFiles = 3))
    }

    @Test
    fun `finished when all episodes arrived and were cleaned`() {
        assertTrue(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 12, remainingFiles = 0))
    }

    @Test
    fun `total is capped`() {
        assertEquals(0, SubscriptionPolicy.normalizeTotalEpisodes(-3))
        assertEquals(5000, SubscriptionPolicy.normalizeTotalEpisodes(99_999))
    }

    @Test
    fun `progress label shows the total only when known`() {
        assertEquals("Ep 7", SubscriptionPolicy.progressLabel(lastEpisode = 7, totalEpisodes = 0))
        assertEquals("Ep 7/12", SubscriptionPolicy.progressLabel(lastEpisode = 7, totalEpisodes = 12))
    }
}
