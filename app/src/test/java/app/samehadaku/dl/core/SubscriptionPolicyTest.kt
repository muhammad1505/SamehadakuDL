package app.samehadaku.dl.core

import app.samehadaku.dl.domain.model.Subscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `legacy progress migrates to every episode through the saved last number`() {
        assertEquals(
            (1..7).toSet(),
            SubscriptionPolicy.normalizeDownloadedEpisodes(episodes = null, lastEpisode = 7),
        )
    }

    @Test
    fun `episode gaps prevent automatic completion`() {
        assertFalse(SubscriptionPolicy.hasAllEpisodes(3, setOf(1, 3)))
        assertTrue(SubscriptionPolicy.hasAllEpisodes(3, setOf(1, 2, 3)))
        assertFalse(SubscriptionPolicy.hasAllEpisodes(0, setOf(1, 2, 3)))
    }

    @Test
    fun `only a completed site status enables automatic completion`() {
        assertTrue(SubscriptionPolicy.isCompletedStatus("Completed Airing"))
        assertTrue(SubscriptionPolicy.isCompletedStatus("Tamat"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Sedang Tayang"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Belum Selesai"))
    }

    @Test
    fun `official totals take priority and available episodes are separate`() {
        assertEquals(0, SubscriptionPolicy.detectedTotalEpisodes(null, null, false, listOf(1, 8, 12)))
        assertEquals(12, SubscriptionPolicy.detectedTotalEpisodes(null, 12, false, listOf(1, 8)))
        assertEquals(24, SubscriptionPolicy.detectedTotalEpisodes("24 episode", 12, false, listOf(1, 8)))
        assertEquals(12, SubscriptionPolicy.detectedTotalEpisodes(null, null, true, listOf(1, 8, 12)))
        assertEquals(3, SubscriptionPolicy.availableEpisodeCount(listOf(1, 8, 12, 12, 0)))
        assertEquals(0, SubscriptionPolicy.detectedTotalEpisodes("?", null, false, emptyList()))
    }

    @Test
    fun `progress label shows the total only when known`() {
        assertEquals("Ep 7", SubscriptionPolicy.progressLabel(lastEpisode = 7, totalEpisodes = 0))
        assertEquals("Ep 7/12", SubscriptionPolicy.progressLabel(lastEpisode = 7, totalEpisodes = 12))
    }

    @Test
    fun `legacy subscription keeps working with new metadata defaults`() {
        val legacy = Subscription(
            name = "One Piece",
            animeUrl = "https://example.test/anime/one-piece/",
            slug = "one-piece",
            lastEpisode = 4,
            totalEpisodes = 12,
        )

        assertEquals(12, legacy.totalEpisodes)
        assertEquals(0, legacy.availableEpisodeCount)
        assertNull(legacy.aniListId)
        assertEquals(0L, legacy.aniListCheckedAt)
    }
}
