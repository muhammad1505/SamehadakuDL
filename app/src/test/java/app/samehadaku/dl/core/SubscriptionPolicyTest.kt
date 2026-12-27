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
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 0, lastEpisode = 12.0, remainingFiles = 0))
    }

    @Test
    fun `not every episode downloaded keeps the subscription`() {
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 11.0, remainingFiles = 0))
    }

    @Test
    fun `files still present keep the subscription`() {
        assertFalse(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 12.0, remainingFiles = 3))
    }

    @Test
    fun `finished when all episodes arrived and were cleaned`() {
        assertTrue(SubscriptionPolicy.isFinished(totalEpisodes = 12, lastEpisode = 12.0, remainingFiles = 0))
    }

    @Test
    fun `total is capped`() {
        assertEquals(0, SubscriptionPolicy.normalizeTotalEpisodes(-3))
        assertEquals(5000, SubscriptionPolicy.normalizeTotalEpisodes(99_999))
    }

    @Test
    fun `legacy progress migrates to every episode through the saved last number`() {
        assertEquals(
            (1..7).map { it.toDouble() }.toSet(),
            SubscriptionPolicy.normalizeDownloadedEpisodes(episodes = null, lastEpisode = 7.0),
        )
    }

    @Test
    fun `episode gaps prevent automatic completion`() {
        assertFalse(SubscriptionPolicy.hasAllEpisodes(3, setOf(1.0, 3.0)))
        assertTrue(SubscriptionPolicy.hasAllEpisodes(3, setOf(1.0, 2.0, 3.0)))
        assertFalse(SubscriptionPolicy.hasAllEpisodes(0, setOf(1.0, 2.0, 3.0)))
    }

    @Test
    fun `only a completed site status enables automatic completion`() {
        assertTrue(SubscriptionPolicy.isCompletedStatus("Completed Airing"))
        assertTrue(SubscriptionPolicy.isCompletedStatus("Tamat"))
        assertTrue(SubscriptionPolicy.isCompletedStatus("Finished Airing"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Sedang Tayang"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Belum Selesai"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Not Finished"))
        assertFalse(SubscriptionPolicy.isCompletedStatus("Incomplete"))
    }

    @Test
    fun `missing fresh total keeps the saved total and manual completion wins`() {
        assertEquals(12, SubscriptionPolicy.mergeTotalEpisodes(12, 0, existingFinished = false))
        assertEquals(24, SubscriptionPolicy.mergeTotalEpisodes(12, 24, existingFinished = false))
        assertEquals(12, SubscriptionPolicy.mergeTotalEpisodes(12, 24, existingFinished = true))
        assertEquals(24, SubscriptionPolicy.mergeTotalEpisodes(0, 24, existingFinished = true))
        assertEquals(0, SubscriptionPolicy.mergeTotalEpisodes(0, 0, existingFinished = false))
    }

    @Test
    fun `official totals take priority and available episodes are separate`() {
        assertEquals(0, SubscriptionPolicy.detectedTotalEpisodes(null, null, false, listOf(1.0, 8.0, 12.0)))
        assertEquals(12, SubscriptionPolicy.detectedTotalEpisodes(null, 12, false, listOf(1.0, 8.0)))
        assertEquals(24, SubscriptionPolicy.detectedTotalEpisodes("24 episode", 12, false, listOf(1.0, 8.0)))
        assertEquals(12, SubscriptionPolicy.detectedTotalEpisodes(null, null, true, listOf(1.0, 8.0, 12.0)))
        assertEquals(3, SubscriptionPolicy.availableEpisodeCount(listOf(1.0, 8.0, 12.0, 12.0, 0.0)))
        assertEquals(0, SubscriptionPolicy.detectedTotalEpisodes("?", null, false, emptyList()))
    }

    @Test
    fun `progress label shows the total only when known`() {
        assertEquals("Ep 7", SubscriptionPolicy.progressLabel(lastEpisode = 7.0, totalEpisodes = 0))
        assertEquals("Ep 7/12", SubscriptionPolicy.progressLabel(lastEpisode = 7.0, totalEpisodes = 12))
        assertEquals("Ep 12.5/12", SubscriptionPolicy.progressLabel(lastEpisode = 12.5, totalEpisodes = 12))
    }

    @Test
    fun `fractional special is tracked separately from its whole episode`() {
        val episodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
            episodes = listOf(11.0, 12.5),
            lastEpisode = 12.5,
        )

        assertEquals(setOf(11.0, 12.5), episodes)
        assertFalse(SubscriptionPolicy.hasAllEpisodes(12, episodes))
        assertFalse(SubscriptionPolicy.hasAllEpisodes(12, episodes + 12.0))
        val allWholeEpisodes = (1..12).map { it.toDouble() }.toSet()
        assertTrue(SubscriptionPolicy.hasAllEpisodes(12, allWholeEpisodes + 12.5))
        assertTrue(SubscriptionPolicy.isFinished(12, 12.5, 0))
        assertFalse(SubscriptionPolicy.isFinished(12, 12.5, 1))
    }

    @Test
    fun `legacy subscription keeps working with new metadata defaults`() {
        val legacy = Subscription(
            name = "One Piece",
            animeUrl = "https://example.test/anime/one-piece/",
            slug = "one-piece",
            lastEpisode = 4.0,
            totalEpisodes = 12,
        )

        assertEquals(12, legacy.totalEpisodes)
        assertEquals(0, legacy.availableEpisodeCount)
        assertNull(legacy.aniListId)
        assertEquals(0L, legacy.aniListCheckedAt)
        assertEquals(0, legacy.aniListMatchVersion)
    }
}
