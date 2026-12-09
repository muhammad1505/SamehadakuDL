package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class KuramanimeCatalogParserTest {

    private val pageUrl = "https://v20.kuramanime.ing/quick/ongoing?order_by=updated"

    private val fixture = """
        <html><body>
          <div class="filter__gallery">
            <a href="https://v20.kuramanime.ing/anime/5264/dark-machine-the-animation/episode/9">
              <div class="product__sidebar__view__item set-bg"
                   data-setbg="https://r2.nyomo.my.id/images/dark.jpg">
                <div class="ep">Ep 9 / 11</div>
                <div class="view">HD</div>
                <h5 class="sidebar-title-h5 px-2 py-2">Dark Machine: The Animation</h5>
              </div>
            </a>
            <a href="/anime/50/one-piece-OreGjicNb0Fh">
              <div class="product__sidebar__view__item set-bg" data-setbg="/images/one-piece.jpg">
                <div class="ep"><i class="fa fa-star"></i><span>8.67</span></div>
                <div class="view">HD</div>
                <h5 class="sidebar-title-h5 px-2 py-2">One Piece</h5>
              </div>
            </a>
            <a href="/episode/1/no-anime-here">
              <div class="product__sidebar__view__item set-bg">
                <h5>Tidak punya halaman anime</h5>
              </div>
            </a>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads poster, episode, quality and anime URL`() {
        val items = KuramanimeCatalogParser.parse(fixture, pageUrl)

        assertEquals(listOf("dark-machine-the-animation", "one-piece-OreGjicNb0Fh"), items.map { it.slug })
        val first = items.first()
        assertEquals("Dark Machine: The Animation", first.title)
        assertEquals("https://v20.kuramanime.ing/anime/5264/dark-machine-the-animation/", first.url)
        assertEquals("Ep 9 / 11", first.episodeLabel)
        assertEquals("HD", first.type)
        assertEquals("https://r2.nyomo.my.id/images/dark.jpg", first.imageUrl)
        assertEquals("Kuramanime", first.source)
    }

    @Test
    fun `keeps the score label on popular cards`() {
        val second = KuramanimeCatalogParser.parse(fixture, pageUrl)[1]

        assertEquals("One Piece", second.title)
        assertEquals("https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh/", second.url)
        assertEquals("★ 8.67", second.episodeLabel)
        assertEquals("https://v20.kuramanime.ing/images/one-piece.jpg", second.imageUrl)
    }

    @Test
    fun `ignores cards without an anime link and empty pages`() {
        val items = KuramanimeCatalogParser.parse(
            """<html><body><a href="/episode/1/x"><div class="product__sidebar__view__item set-bg"><h5>X</h5></div></a></body></html>""",
            pageUrl,
        )

        assertEquals(emptyList<String>(), items.map { it.title })
        assertEquals(emptyList<String>(), KuramanimeCatalogParser.parse("<html></html>", pageUrl).map { it.title })
    }
}
