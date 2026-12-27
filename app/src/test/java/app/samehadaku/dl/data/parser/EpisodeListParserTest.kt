package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeListParserTest {

    @Test
    fun `movie list accepts clean permalink and assigns episode one`() {
        val html = """
            <html><body>
              <section>
                <h3>List Episode The First Slam Dunk Subtitle Indonesia</h3>
                <div>
                  <h4><a href="/the-first-slam-dunk-movie/">The First Slam Dunk Movie</a></h4>
                </div>
              </section>
            </body></html>
        """.trimIndent()

        val episodes = EpisodeListParser.parse(
            html,
            "https://v2.samehadaku.how/anime/the-first-slam-dunk/",
        )

        assertEquals(listOf(1.0), episodes.map { it.number })
        assertEquals(
            "https://v2.samehadaku.how/the-first-slam-dunk-movie/",
            episodes.single().url,
        )
    }

    @Test
    fun `redesigned list episode block reads numbers from episode titles`() {
        val html = """
            <html><body>
              <section class="episodes">
                <h3>List Episode Ao Ashi S2 Subtitle Indonesia</h3>
                <div>
                  <h4><a href="/ao-ashi-s2-episode-2/">Ao Ashi S2 Episode 2</a></h4>
                  <span>12 October 2026</span>
                  <h4><a href="/ao-ashi-s2-episode-1/">Ao Ashi S2 Episode 1</a></h4>
                  <span>4 October 2026</span>
                </div>
              </section>
              <a href="/anime/other-title/">Rekomendasi anime</a>
            </body></html>
        """.trimIndent()

        val episodes = EpisodeListParser.parse(
            html,
            "https://v2.samehadaku.how/anime/ao-ashi-s2/",
        )

        assertEquals(listOf(1.0, 2.0), episodes.map { it.number })
        assertEquals(
            listOf(
                "https://v2.samehadaku.how/ao-ashi-s2-episode-1/",
                "https://v2.samehadaku.how/ao-ashi-s2-episode-2/",
            ),
            episodes.map { it.url },
        )
    }

    @Test
    fun `inconsistent diamond no ace slugs yield exactly four sorted episodes`() {
        val html = """
            <html><body>
              <div class="lstepsiode">
                <ul>
                  <li><a href="/diamond-no-ace-act-ii-season-2-cour-2-episode-4/">Episode 4</a></li>
                  <li><a href="/diamond-no-ace-act-ii-season-2-cour-2/">Episode 1</a></li>
                  <li><a href="/diamond-no-ace-act-ii-season-2-cour-2-2/">Episode 2</a></li>
                  <li><a href="/diamond-no-ace-act-ii-season-2-cour-2-episode-3/">Episode 3</a></li>
                </ul>
              </div>
              <div class="sidebar">
                <a href="/one-piece-episode-1100/">One Piece 1100</a>
                <a href="/diamond-no-ace-act-ii-season-2-cour-1-episode-12/">Other cour</a>
              </div>
            </body></html>
        """.trimIndent()

        val pageUrl = "https://v2.samehadaku.how/anime/diamond-no-ace-act-ii-season-2-cour-2/"
        val episodes = EpisodeListParser.parse(html, pageUrl)

        assertEquals(4, episodes.size)
        assertEquals(listOf(1.0, 2.0, 3.0, 4.0), episodes.map { it.number })
        assertEquals(
            listOf(
                "https://v2.samehadaku.how/diamond-no-ace-act-ii-season-2-cour-2/",
                "https://v2.samehadaku.how/diamond-no-ace-act-ii-season-2-cour-2-2/",
                "https://v2.samehadaku.how/diamond-no-ace-act-ii-season-2-cour-2-episode-3/",
                "https://v2.samehadaku.how/diamond-no-ace-act-ii-season-2-cour-2-episode-4/",
            ),
            episodes.map { it.url },
        )
        assertTrue(episodes.none { "one-piece" in it.url })
        assertTrue(episodes.none { "cour-1" in it.url })
    }

    @Test
    fun `normal list supports relative hrefs fragments and query strings`() {
        val html = """
            <html><body>
              <div class="lstepsiode">
                <a href="../../ao-ashi-s2-episode-1/#comments">Episode 1</a>
                <a href="/ao-ashi-s2-episode-2/?utm=1">Episode 2</a>
                <a href="/ao-ashi-s2-episode-2/#fragment">Episode 2 duplicate</a>
              </div>
            </body></html>
        """.trimIndent()

        val pageUrl = "https://samehadaku.how/anime/ao-ashi-s2/"
        val episodes = EpisodeListParser.parse(html, pageUrl)

        assertEquals(2, episodes.size)
        assertEquals(listOf(1.0, 2.0), episodes.map { it.number })
        assertEquals(
            "https://samehadaku.how/ao-ashi-s2-episode-1/",
            episodes[0].url,
        )
        assertEquals(
            "https://samehadaku.how/ao-ashi-s2-episode-2/",
            episodes[1].url,
        )
    }

    @Test
    fun `keeps episode 12 and 12_5 as separate entries`() {
        val html = """
            <html><body>
              <section>
                <h3>List Episode Blue Lock Subtitle Indonesia</h3>
                <div>
                  <h4><a href="/blue-lock-episode-12.5/">Blue Lock Episode 12.5</a></h4>
                  <h4><a href="/blue-lock-episode-12/">Blue Lock Episode 12</a></h4>
                </div>
              </section>
            </body></html>
        """.trimIndent()

        val episodes = EpisodeListParser.parse(
            html,
            "https://v2.samehadaku.how/anime/blue-lock/",
        )

        assertEquals(listOf(12.0, 12.5), episodes.map { it.number })
        assertEquals(
            listOf(
                "https://v2.samehadaku.how/blue-lock-episode-12/",
                "https://v2.samehadaku.how/blue-lock-episode-12.5/",
            ),
            episodes.map { it.url },
        )
    }

    @Test
    fun `fallback groups anchors by most similar prefix`() {
        val html = """
            <html><body>
              <div class="unrelated">
                <a href="/kingdom-5-episode-1/">Kingdom</a>
                <a href="/kingdom-5-episode-2/">Kingdom 2</a>
              </div>
              <div class="another">
                <a href="/blue-lock-season-2-episode-1/">Blue Lock</a>
                <a href="/blue-lock-season-2-episode-2/">Blue Lock 2</a>
                <a href="/blue-lock-season-2-episode-3/">Blue Lock 3</a>
              </div>
            </body></html>
        """.trimIndent()

        val episodes = EpisodeListParser.parse(
            html,
            "https://samehadaku.how/anime/blue-lock-season-2/",
        )

        assertEquals(3, episodes.size)
        assertTrue(episodes.all { "blue-lock-season-2" in it.url })
    }
}
