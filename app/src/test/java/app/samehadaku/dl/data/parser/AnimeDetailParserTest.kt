package app.samehadaku.dl.data.parser

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeDetailParserTest {

    @Test
    fun `parses description rating and genres from detail metadata`() {
        val document = Jsoup.parse(
            """
            <html>
              <head><meta property="og:description" content="Kisah petualangan panjang seorang pemuda dan teman-temannya di lautan."></head>
              <body><h1>One Piece Season 2</h1><div class="rating">Rating: 8.7</div><div class="genres"><a>Aksi</a><a>Petualangan</a></div></body>
            </html>
            """.trimIndent(),
        )

        val detail = AnimeDetailParser.parse(document)

        assertEquals("One Piece Season 2", detail?.title)
        assertEquals("8.7", detail?.rating)
        assertTrue(detail?.description?.contains("Kisah petualangan") == true)
        assertEquals(listOf("Aksi", "Petualangan"), detail?.genres)
    }

    @Test
    fun `prefers the long visible synopsis over short seo description`() {
        val document = Jsoup.parse(
            """
            <head><meta property="og:description" content="Nonton One Piece terbaru di Samehadaku."></head>
            <body>
              <div class="desc">Gol D. Roger dikenal sebagai Raja Bajak Laut, Orang terkuat dan paling terkenal yang pernah mengarungi Grand Line. Penangkapan dan Eksekusi Roger oleh Pemerintahan Dunia telah membawa perubahan di seluruh dunia. Inilah awal dari era bajak laut dan mimpi Monkey D Luffy.</div>
            </body>
            """.trimIndent(),
        )

        val detail = AnimeDetailParser.parse(document)

        assertTrue(detail?.description?.contains("Gol D. Roger") == true)
        assertTrue(detail?.description?.contains("Monkey D Luffy") == true)
    }

    @Test
    fun `parses current samehadaku detail card and cleans title noise`() {
        val document = Jsoup.parse(
            """
            <html><body>
              <h1>Kyouran Reijou Nia Liston Sub Indo</h1>
              <div class="card">
                <h3>Detail Anime Kyouran Reijou Nia Liston</h3>
                <div class="grid">
                  <div class="flex"><span class="w-28">Status</span><span>Ongoing</span></div>
                  <div class="flex"><span class="w-28">Type</span><span>TV</span></div>
                  <div class="flex"><span class="w-28">Duration</span><span>24 min.</span></div>
                  <div class="flex"><span class="w-28">Total Episode</span><span>25</span></div>
                  <div class="flex"><span class="w-28">Season</span><span>Fall 2026</span></div>
                  <div class="flex"><span class="w-28">Studio</span><span>Konami animation</span></div>
                  <div class="flex"><span class="w-28">Released</span><span>Oct 6, 2026 to ?</span></div>
                </div>
              </div>
              <div class="recom-section">
                <div class="flex"><span>Status</span><span>Completed</span></div>
              </div>
            </body></html>
            """.trimIndent(),
        )

        val detail = AnimeDetailParser.parse(document)

        assertEquals("Kyouran Reijou Nia Liston", detail?.title)
        assertEquals("Ongoing", detail?.status)
        assertEquals("TV", detail?.type)
        assertEquals("24 min.", detail?.duration)
        assertEquals("25", detail?.totalEpisodes)
        assertEquals("Fall 2026", detail?.season)
        assertEquals("Konami animation", detail?.studio)
        assertEquals("Oct 6, 2026 to ?", detail?.released)
    }
}
