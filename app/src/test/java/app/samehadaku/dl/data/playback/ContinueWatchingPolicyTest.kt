package app.samehadaku.dl.data.playback

import app.samehadaku.dl.domain.model.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingPolicyTest {

    private fun download(
        folder: String,
        file: String,
        positionMs: Long = 60_000L,
        updatedAt: Long,
    ) = PlaybackProgress(
        folderName = folder,
        fileName = file,
        positionMs = positionMs,
        durationMs = 1_440_000L,
        updatedAt = updatedAt,
    )

    private fun stream(
        url: String,
        title: String,
        positionMs: Long = 60_000L,
        updatedAt: Long,
    ) = PlaybackProgress(
        folderName = PlaybackPositionStore.STREAM_FOLDER,
        fileName = url,
        positionMs = positionMs,
        durationMs = 1_440_000L,
        updatedAt = updatedAt,
        title = title,
        episodeUrl = url,
    )

    @Test
    fun `keeps one row per anime with the newest episode`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(
                download("Solo Leveling", "Solo Leveling Episode 8.mkv", updatedAt = 200L),
                download("Solo Leveling", "Solo Leveling Episode 7.mkv", updatedAt = 100L),
            ),
        )
        assertEquals(1, rows.size)
        assertEquals("Solo Leveling", rows.first().title)
        assertEquals("Episode 8", rows.first().episodeLabel)
        assertEquals("Solo Leveling Episode 8.mkv", rows.first().progress.fileName)
    }

    @Test
    fun `orders anime by the last episode watched`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(
                download("One Piece", "One Piece Episode 1100.mkv", updatedAt = 100L),
                download("Blue Lock", "Blue Lock Episode 5.mkv", updatedAt = 300L),
                download("Ao Ashi", "Ao Ashi Episode 12.mkv", updatedAt = 200L),
            ),
        )
        assertEquals(listOf("Blue Lock", "Ao Ashi", "One Piece"), rows.map { it.title })
    }

    @Test
    fun `merges a streamed episode with the same downloaded anime`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(
                download("Blue Lock", "Blue Lock Episode 4.mkv", updatedAt = 100L),
                stream(
                    url = "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5",
                    title = "Blue Lock Episode 5",
                    updatedAt = 200L,
                ),
            ),
        )
        assertEquals(1, rows.size)
        assertEquals("Blue Lock", rows.first().title)
        assertEquals("Episode 5", rows.first().episodeLabel)
        assertTrue(rows.first().isStream)
    }

    @Test
    fun `reads kuramanime anime episode path`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(
                stream(
                    url = "https://v20.kuramanime.ing/anime/5276/daxia-shou-mu-ren/episode/24",
                    title = "Daxia Shou Mu Ren Episode 24",
                    updatedAt = 100L,
                ),
            ),
        )
        assertEquals("Daxia Shou Mu Ren", rows.first().title)
        assertEquals("Episode 24", rows.first().episodeLabel)
    }

    @Test
    fun `skips entries without a saved position`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(
                download("Solo Leveling", "Solo Leveling Episode 1.mkv", positionMs = 0L, updatedAt = 300L),
                download("Blue Lock", "Blue Lock Episode 2.mkv", updatedAt = 100L),
            ),
        )
        assertEquals(listOf("Blue Lock"), rows.map { it.title })
    }

    @Test
    fun `old download names keep the quality suffix when the episode is unknown`() {
        val rows = ContinueWatchingPolicy.items(
            listOf(download("Ao Ashi", "ao-ashi_MKV_1080p.mkv", updatedAt = 100L)),
        )
        assertEquals("MKV 1080p", rows.first().episodeLabel)
    }

    @Test
    fun `respects the row limit`() {
        val history = (1..12).map { index ->
            download("Anime $index", "Anime $index Episode 1.mkv", updatedAt = index.toLong())
        }
        val rows = ContinueWatchingPolicy.items(history, limit = 5)
        assertEquals(5, rows.size)
        assertEquals("Anime 12", rows.first().title)
    }

    @Test
    fun `next download file picks the nearest higher episode`() {
        val files = listOf(
            "Blue Lock Episode 4.mkv",
            "Blue Lock Episode 5.mkv",
            "Blue Lock Episode 7.mp4",
            "catatan.txt",
        )
        assertEquals(
            "Blue Lock Episode 5.mkv",
            ContinueWatchingPolicy.nextDownloadFile(files, "Blue Lock Episode 4.mkv"),
        )
        assertEquals(
            "Blue Lock Episode 7.mp4",
            ContinueWatchingPolicy.nextDownloadFile(files, "Blue Lock Episode 5.mkv"),
        )
        assertNull(ContinueWatchingPolicy.nextDownloadFile(files, "Blue Lock Episode 7.mp4"))
        assertNull(ContinueWatchingPolicy.nextDownloadFile(files, "tanpa-nomor.mkv"))
    }

    @Test
    fun `next download file moves forward when the current episode is already deleted`() {
        val remaining = listOf(
            "Blue Lock Episode 5.mkv",
            "Blue Lock Episode 7.mp4",
        )
        assertEquals(
            "Blue Lock Episode 5.mkv",
            ContinueWatchingPolicy.nextDownloadFile(remaining, "Blue Lock Episode 4.mkv"),
        )
        assertNull(ContinueWatchingPolicy.nextDownloadFile(remaining, "Blue Lock Episode 7.mp4"))
    }

    @Test
    fun `anime key matches the row key for stale history cleanup`() {
        val progress = download("Blue Lock", "Blue Lock Episode 5.mkv", updatedAt = 100L)
        val row = ContinueWatchingPolicy.items(listOf(progress)).single()
        assertEquals(row.key, ContinueWatchingPolicy.animeKey(progress))
        assertEquals(row.key, ContinueWatchingPolicy.animeKeyForFolder("blue-lock"))
    }

    @Test
    fun `next stream url follows the playlist order`() {
        val episodes = listOf(
            Episode(number = 4.0, url = "https://samehadaku.how/blue-lock-episode-4/", slug = ""),
            Episode(number = 5.0, url = "https://samehadaku.how/blue-lock-episode-5/", slug = ""),
        )
        assertEquals(
            "https://samehadaku.how/blue-lock-episode-5/",
            ContinueWatchingPolicy.nextStreamUrl(
                episodes,
                "https://samehadaku.how/blue-lock-episode-4",
            ),
        )
        assertNull(
            ContinueWatchingPolicy.nextStreamUrl(
                episodes,
                "https://samehadaku.how/blue-lock-episode-5/",
            ),
        )
    }

    @Test
    fun `next stream url falls back to the episode number`() {
        val episodes = listOf(
            Episode(number = 11.0, url = "https://samehadaku.how/slug-episode-11/", slug = ""),
        )
        assertEquals(
            "https://samehadaku.how/slug-episode-11/",
            ContinueWatchingPolicy.nextStreamUrl(
                episodes,
                "https://mirror.how/slug-episode-10/",
            ),
        )
    }
}
