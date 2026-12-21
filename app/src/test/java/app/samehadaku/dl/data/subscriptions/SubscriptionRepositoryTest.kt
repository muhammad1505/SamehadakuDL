package app.samehadaku.dl.data.subscriptions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionRepositoryTest {

    @Test
    fun `legacy subscription JSON reads and roundtrips AniList metadata`() {
        val legacy = SubscriptionRepository.parseSubscriptions(
            """[{"name":"One Piece","url":"https://example.test/anime/one-piece/","slug":"one-piece","last":4,"total":12,"finished":false}]""",
        ).single()
        assertEquals(12, legacy.totalEpisodes)
        assertEquals(0, legacy.availableEpisodeCount)
        assertNull(legacy.aniListId)
        assertEquals(0L, legacy.aniListCheckedAt)

        val updated = SubscriptionRepository.parseSubscriptions(
            SubscriptionRepository.serialize(
                listOf(
                    legacy.copy(
                        totalEpisodes = 24,
                        availableEpisodeCount = 12,
                        aniListId = 21,
                        aniListCheckedAt = 1_700_000_000_000L,
                    ),
                ),
            ),
        ).single()
        assertEquals(24, updated.totalEpisodes)
        assertEquals(12, updated.availableEpisodeCount)
        assertEquals(21, updated.aniListId ?: 0)
        assertEquals(1_700_000_000_000L, updated.aniListCheckedAt)
    }
}
