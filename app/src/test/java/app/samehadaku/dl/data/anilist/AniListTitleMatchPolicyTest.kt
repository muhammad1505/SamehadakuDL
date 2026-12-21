package app.samehadaku.dl.data.anilist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListTitleMatchPolicyTest {

    @Test
    fun `accepts exact season title variants`() {
        assertTrue(
            AniListTitleMatchPolicy.isExactSeasonMatch(
                sourceTitles = listOf("Oshi no Ko S2"),
                aniListTitles = listOf("Oshi no Ko 2nd Season"),
            ),
        )
    }

    @Test
    fun `rejects a different season and partial title matches`() {
        assertFalse(
            AniListTitleMatchPolicy.isExactSeasonMatch(
                sourceTitles = listOf("Oshi no Ko S2"),
                aniListTitles = listOf("Oshi no Ko Season 1"),
            ),
        )
        assertFalse(
            AniListTitleMatchPolicy.isExactSeasonMatch(
                sourceTitles = listOf("One Piece"),
                aniListTitles = listOf("One Piece Film: Red"),
            ),
        )
    }
}
