package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class SamehadakuCatalogParserTest {

    private val pageUrl = "https://samehadaku.li/anime/?status=&type=&order=update"

    private val fixture = """
        <html><body>
          <div class="listupd normal">
            <article class="bs">
              <div class="bsx">
                <a href="https://samehadaku.li/sora-wa-akai-kawa-no-hotori-episode-22-subtitle-indonesia/"
                   title="Sora wa Akai Kawa no Hotori Episode 22 Subtitle Indonesia">
                  <div class="limit">
                    <div class="typez TV">TV</div>
                    <div class="bt"><span class="epx">Ep 22</span></div>
                    <img src="https://i2.wp.com/samehadaku.li/wp-content/uploads/sora.jpg?resize=247,350" />
                  </div>
                  <div class="tt">Sora wa Akai Kawa no Hotori
                    <h2>Sora wa Akai Kawa no Hotori Episode 22 Subtitle Indonesia</h2>
                  </div>
                </a>
              </div>
            </article>
            <article class="bs">
              <div class="bsx">
                <a href="/anime/one-piece/" title="One Piece">
                  <div class="limit">
                    <div class="typez TV">TV</div>
                    <div class="bt"><span class="epx">Ongoing</span></div>
                    <img src="/wp-content/uploads/one-piece.jpg" />
                  </div>
                  <div class="tt">One Piece<h2>One Piece</h2></div>
                </a>
              </div>
            </article>
            <article class="bs">
              <div class="bsx">
                <a href="/batch/naruto-batch/" title="Naruto Batch">
                  <div class="tt">Naruto Batch<h2>Naruto Batch</h2></div>
                </a>
              </div>
            </article>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `episode card is mapped back to its anime page`() {
        val items = SamehadakuCatalogParser.parse(fixture, pageUrl)

        val first = items.first()
        assertEquals("Sora wa Akai Kawa no Hotori", first.title)
        assertEquals("sora-wa-akai-kawa-no-hotori", first.slug)
        assertEquals(
            "https://samehadaku.li/anime/sora-wa-akai-kawa-no-hotori/",
            first.url,
        )
        assertEquals("Ep 22", first.episodeLabel)
        assertEquals("TV", first.type)
        assertEquals("Samehadaku", first.source)
        assertEquals(
            "https://i2.wp.com/samehadaku.li/wp-content/uploads/sora.jpg?resize=247,350",
            first.imageUrl,
        )
    }

    @Test
    fun `popular anime links keep their own page and title`() {
        val second = SamehadakuCatalogParser.parse(fixture, pageUrl)[1]

        assertEquals("One Piece", second.title)
        assertEquals("https://samehadaku.li/anime/one-piece/", second.url)
        assertEquals("Ongoing", second.episodeLabel)
        assertEquals("https://samehadaku.li/wp-content/uploads/one-piece.jpg", second.imageUrl)
    }

    @Test
    fun `ignores cards without an anime or episode link`() {
        val items = SamehadakuCatalogParser.parse(fixture, pageUrl)

        assertEquals(listOf("sora-wa-akai-kawa-no-hotori", "one-piece"), items.map { it.slug })
        assertEquals(emptyList<String>(), SamehadakuCatalogParser.parse("<html></html>", pageUrl).map { it.title })
    }

    @Test
    fun `reads the v2 tailwind catalog cards`() {
        val html = """
            <html><body>
              <main>
                <article class="animepost post-54522 anime type-anime">
                  <div class="animposx">
                    <a href="https://v2.samehadaku.how/anime/hyouken-no-majutsushi-ga-sekai-wo-suberu-s2/"
                       title="Hyouken no Majutsushi ga Sekai wo Suberu S2">
                      <div class="content-thumb">
                        <img src="https://v2.samehadaku.how/wp-content/uploads/2026/10/poster.jpg" />
                        <div class="type TV">TV</div>
                      </div>
                      <div class="data">
                        <div class="title">
                          <h2>Hyouken no Majutsushi ga Sekai wo Suberu S2</h2>
                        </div>
                        <div class="type">Ongoing</div>
                      </div>
                    </a>
                  </div>
                  <div class="stooltip">
                    <div class="title"><h4>Hyouken no Majutsushi ga Sekai wo Suberu S2</h4></div>
                  </div>
                </article>
              </main>
            </body></html>
        """.trimIndent()

        val item = SamehadakuCatalogParser.parse(
            html,
            "https://v2.samehadaku.how/anime/",
        ).single()

        assertEquals("Hyouken no Majutsushi ga Sekai wo Suberu S2", item.title)
        assertEquals("hyouken-no-majutsushi-ga-sekai-wo-suberu-s2", item.slug)
        assertEquals(
            "https://v2.samehadaku.how/anime/hyouken-no-majutsushi-ga-sekai-wo-suberu-s2/",
            item.url,
        )
        assertEquals("TV", item.type)
        assertEquals("Ongoing", item.episodeLabel)
        assertEquals(
            "https://v2.samehadaku.how/wp-content/uploads/2026/10/poster.jpg",
            item.imageUrl,
        )
        assertEquals("Samehadaku", item.source)
    }
}
