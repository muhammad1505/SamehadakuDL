package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KuramanimeSearchParserTest {

    private val pageUrl = "https://v20.kuramanime.ing/anime?search=one+piece"

    private val fixture = """
        <html><body>
          <div id="animeList" class="row">
            <div class="col-lg-4 col-md-6 col-sm-6">
              <div class="product__item">
                <a href="https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh" target="_blank">
                  <div class="product__item__pic set-bg"
                       data-setbg="https://r2.nyomo.my.id/images/20240430-1714412986.jpeg">
                    <div class="d-none"><span>ONGOING</span></div>
                  </div>
                </a>
                <div class="product__item__text">
                  <ul>
                    <a href="https://v20.kuramanime.ing/properties/type/TV"><li>TV</li></a>
                    <a href="https://v20.kuramanime.ing/properties/quality/HD"><li>HD</li></a>
                  </ul>
                  <h5><a href="https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh">
                    One Piece
                  </a></h5>
                </div>
              </div>
            </div>
            <div class="col-lg-4 col-md-6 col-sm-6">
              <div class="product__item">
                <a href="/anime/1573/one-piece-film-red">
                  <div class="product__item__pic set-bg" data-setbg="/images/film-red.jpg">
                    <div class="d-none"><span>SELESAI</span></div>
                  </div>
                </a>
                <div class="product__item__text">
                  <ul>
                    <a href="/properties/type/Movie"><li>Movie</li></a>
                  </ul>
                  <h5><a href="/anime/1573/one-piece-film-red">One Piece Film: Red &amp; More</a></h5>
                </div>
              </div>
            </div>
            <div class="col-lg-4 col-md-6 col-sm-6">
              <div class="product__item">
                <a href="/episode/25161/one-piece-episode-1000">Episode 1000</a>
              </div>
            </div>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads title, slug, type, status and poster from cards`() {
        val results = KuramanimeSearchParser.parse(fixture, pageUrl)

        assertEquals(listOf("one-piece-OreGjicNb0Fh", "one-piece-film-red"), results.map { it.slug })
        val first = results.first()
        assertEquals("One Piece", first.title)
        assertEquals("https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh/", first.url)
        assertEquals("TV", first.type)
        assertEquals("Ongoing", first.episodeLabel)
        assertEquals("https://r2.nyomo.my.id/images/20240430-1714412986.jpeg", first.imageUrl)
        assertEquals("Kuramanime", first.source)
    }

    @Test
    fun `resolves relative links and keeps status text readable`() {
        val second = KuramanimeSearchParser.parse(fixture, pageUrl)[1]

        assertEquals("One Piece Film: Red & More", second.title)
        assertEquals("Movie", second.type)
        assertEquals("Selesai", second.episodeLabel)
        assertEquals("https://v20.kuramanime.ing/images/film-red.jpg", second.imageUrl)
    }

    @Test
    fun `ignores cards without an anime link and empty pages`() {
        val results = KuramanimeSearchParser.parse(
            """<html><body><div id="animeList"><a href="/episode/1/x-episode-1">Ep 1</a></div></body></html>""",
            pageUrl,
        )

        assertEquals(emptyList<String>(), results.map { it.url })
        assertNull(KuramanimeSearchParser.parse("<html></html>", pageUrl).firstOrNull())
    }
}
