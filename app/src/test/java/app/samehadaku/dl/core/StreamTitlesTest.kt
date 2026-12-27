package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamTitlesTest {

    @Test
    fun `kuramanime anime episode path keeps the anime name`() {
        assertEquals(
            "Daxia Shou Mu Ren Episode 24",
            StreamTitles.of(
                "https://v20.kuramanime.ing/anime/5276/daxia-shou-mu-ren/episode/24",
            ),
        )
    }

    @Test
    fun `kuramanime slug episode path keeps its title`() {
        assertEquals(
            "Blue Lock Episode 5",
            StreamTitles.of(
                "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5",
            ),
        )
    }

    @Test
    fun `fractional specials keep their decimal in stream titles`() {
        assertEquals(
            "Blue Lock Episode 12.5",
            StreamTitles.of(
                "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-12.5",
            ),
        )
        assertEquals(
            "Blue Lock Episode 12.5",
            StreamTitles.of(
                "https://samehadaku.li/blue-lock-episode-12.5-subtitle-indonesia/",
            ),
        )
    }

    @Test
    fun `samehadaku episode drops the subtitle suffix`() {
        assertEquals(
            "Kikansha No Mahou Wa Tokubetsu Desu 2nd Season Episode 10",
            StreamTitles.of(
                "https://samehadaku.li/kikansha-no-mahou-wa-tokubetsu-desu-2nd-season" +
                    "-episode-10-subtitle-indonesia/",
            ),
        )
    }

    @Test
    fun `falls back when the url carries no usable title`() {
        assertEquals("Judul Lama", StreamTitles.of("https://example.com/", "Judul Lama"))
        assertEquals("Streaming", StreamTitles.of(""))
    }
}
