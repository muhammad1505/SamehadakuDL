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

    // The app always requests the mobile page, which uses this markup instead of
    // `.product__item`: the card sits inside the anchor and the poster on the card.
    private val mobileFixture = """
        <html><body>
          <div id="animeList">
            <div class="filter__gallery">
              <a href="https://v20.kuramanime.ing/anime/3/boruto-naruto-next-generations">
                <div class="product__sidebar__view__item set-bg"
                     data-setbg="https://r2.nyomo.my.id/images/boruto.jpg">
                  <div class="view">BD</div>
                  <div class="view-v2"><ul></ul></div>
                  <div class="d-none"><span>SELESAI</span></div>
                  <h5 class="sidebar-title-h5 px-2 py-2">Boruto: Naruto Next Generations</h5>
                </div>
              </a>
              <a href="/anime/4787/boruto-jump-festa-2016-special">
                <div class="product__sidebar__view__item set-bg" data-setbg="/images/festa.jpg">
                  <div class="d-none"><span>ONGOING</span></div>
                  <h5 class="sidebar-title-h5 px-2 py-2">Boruto: Jump Festa 2016 Special</h5>
                </div>
              </a>
              <a href="/episode/25161/boruto-episode-1000">
                <div class="product__sidebar__view__item set-bg">
                  <h5>Boruto Episode 1000</h5>
                </div>
              </a>
            </div>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads the mobile card layout served to the app`() {
        val results = KuramanimeSearchParser.parse(mobileFixture, pageUrl)

        assertEquals(
            listOf("boruto-naruto-next-generations", "boruto-jump-festa-2016-special"),
            results.map { it.slug },
        )
        val first = results.first()
        assertEquals("Boruto: Naruto Next Generations", first.title)
        assertEquals(
            "https://v20.kuramanime.ing/anime/3/boruto-naruto-next-generations/",
            first.url,
        )
        assertEquals("Selesai", first.episodeLabel)
        assertEquals("https://r2.nyomo.my.id/images/boruto.jpg", first.imageUrl)
        assertEquals("Kuramanime", first.source)

        val second = results[1]
        assertEquals("Ongoing", second.episodeLabel)
        assertEquals("https://v20.kuramanime.ing/images/festa.jpg", second.imageUrl)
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
