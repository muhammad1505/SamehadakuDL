package app.samehadaku.dl.data.anilist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AniListProgressPolicyTest {
    @Test fun delayedCompletionPreservesHigherProgressAndCompletedEntries() {
        assertNull(nextListStatus(4, 12, 8, "CURRENT"))
        assertNull(nextListStatus(4, 12, 0, "COMPLETED"))
        assertNull(nextListStatus(13, 12, 0, null))
    }

    @Test fun finalEpisodeCompletesSeasonAndUnknownLengthStaysCurrent() {
        assertEquals("COMPLETED", nextListStatus(12, 12, 10, "CURRENT"))
        assertEquals("CURRENT", nextListStatus(2, 0, 0, null))
        assertEquals("REPEATING", nextListStatus(2, 12, 1, "REPEATING"))
    }
}
