package app.samehadaku.dl.data.anilist

import org.junit.Assert.assertEquals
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

    @Test
    fun `search query normalizes season shorthand and removes page noise`() {
        assertEquals(
            "Oshi no Ko Season 2",
            AniListTitleMatchPolicy.searchQuery("Oshi no Ko S2 Subtitle Indonesia"),
        )
        assertEquals(
            "Blue Lock Season 2",
            AniListTitleMatchPolicy.searchQuery("Nonton Anime Blue Lock 2nd Season Sub Indo"),
        )
        assertEquals(
            "One Piece",
            AniListTitleMatchPolicy.searchQuery("One Piece"),
        )
    }

    @Test
    fun `search queries try a joined title when spaces hide the season`() {
        assertEquals(
            listOf("Ao Ashi Season 2", "AoAshi Season 2"),
            AniListTitleMatchPolicy.searchQueries("Ao Ashi S2 Sub Indo"),
        )
        assertTrue(
            AniListTitleMatchPolicy.isExactSeasonMatch(
                sourceTitles = listOf("Ao Ashi S2"),
                aniListTitles = listOf("Aoashi 2nd Season"),
            ),
        )
    }

    @Test
    fun `only finished AniList status counts as finished airing`() {
        assertTrue(
            AniListAnimeMetadata(1, "Oshi no Ko", 11, status = "FINISHED").isFinishedAiring,
        )
        assertFalse(
            AniListAnimeMetadata(2, "Oshi no Ko S2", 13, status = "RELEASING").isFinishedAiring,
        )
        assertFalse(
            AniListAnimeMetadata(3, "Oshi no Ko Final", 0, status = "NOT_YET_RELEASED")
                .isFinishedAiring,
        )
        assertFalse(AniListAnimeMetadata(4, "Oshi no Ko", 11).isFinishedAiring)
    }
}
