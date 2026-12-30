package app.samehadaku.dl.data.skip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AniSkipParserTest {

    @Test
    fun judulDanNomorEpisode() {
        assertEquals("Ao Ashi Season 2" to 5, AniSkipParser.episodeOf("Ao Ashi Season 2 Episode 05", ""))
        assertEquals("Folder" to 3, AniSkipParser.episodeOf("Episode 3", "Folder"))
        assertNull(AniSkipParser.episodeOf("Film Tanpa Nomor", ""))
        assertNull(AniSkipParser.episodeOf("Anime Episode 7.5", ""))
    }

    @Test
    fun intervalDariJawabanAniSkip() {
        val json = """{"results":[{"interval":{"startTime":58.6,"endTime":148.6},"skipType":"op"}]}"""
        assertEquals(
            listOf(SkipInterval("Lewati Opening", 58_600L, 148_600L)),
            AniSkipParser.intervals(json),
        )
    }
}
