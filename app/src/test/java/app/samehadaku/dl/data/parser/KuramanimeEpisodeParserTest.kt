package app.samehadaku.dl.data.parser

import app.samehadaku.dl.core.KuramanimeUrls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KuramanimeEpisodeParserTest {

    private val animeUrl = "https://v20.kuramanime.ing/anime/1351/blue-lock"

    private val fixture = """
        <html><body>
          <h1>Blue Lock</h1>
          <div id="episodeLists" data-content="&lt;a class=&quot;page__link__episode&quot; href=&quot;/anime/1351/blue-lock?page=2&quot;&gt;2&lt;/a&gt;">
            <div data-content="&lt;a href=&quot;/episode/25161/blue-lock-episode-5&quot;&gt;Episode 5&lt;/a&gt;">
              <div data-content="&lt;a href=&quot;/episode/25160/blue-lock-episode-4&quot;&gt;Episode 4&lt;/a&gt;"></div>
            </div>
          </div>
          <a href="/episode/25159/blue-lock-episode-3">Episode 3</a>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads episodes from popovers, anchors and pagination`() {
        val episodes = KuramanimeEpisodeParser.parse(fixture, animeUrl)

        assertEquals(listOf(3.0, 4.0, 5.0), episodes.map { it.number })
        assertEquals(
            "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5",
            episodes.last().url,
        )
        assertEquals("blue-lock-episode-5", episodes.last().slug)
    }

    @Test
    fun `finds the next episode list page`() {
        val links = KuramanimeEpisodeParser.pageLinks(fixture, animeUrl)

        assertEquals(
            listOf("https://v20.kuramanime.ing/anime/1351/blue-lock?page=2"),
            links,
        )
    }

    // Episode pages store the button endpoint `/episode/<id>/check-episode`. Reading it
    // as an episode produced a second row for the same number with a `check-episode`
    // slug, and the popover's episode anchors were fetched as if they were list pages.
    private val episodePageFixture = """
        <html><body>
          <input type="hidden" id="checkEp"
                 value="https://v20.kuramanime.ing/anime/50/episode/989/check-episode">
          <input type="hidden" id="checkBatch"
                 value="https://v20.kuramanime.ing/anime/50/batch/989/check-batch">
          <a id="episodeLists" data-content="
              &lt;a href=&quot;/anime/50/one-piece-OreGjicNb0Fh/episode/989&quot;&gt;Ep 989 (Terlama)&lt;/a&gt;
              &lt;a href=&quot;/anime/50/one-piece-OreGjicNb0Fh/episode/990&quot;&gt;Ep 990&lt;/a&gt;
              &lt;a class=&quot;btn page__link__episode&quot; href=&quot;/anime/50/one-piece-OreGjicNb0Fh?page=2&quot;&gt;
                &lt;i class=&quot;fa fa-forward&quot;&gt;&lt;/i&gt;
              &lt;/a&gt;">
          </a>
        </body></html>
    """.trimIndent()

    @Test
    fun `skips the check-episode endpoint and keeps one row per episode`() {
        val episodes = KuramanimeEpisodeParser.parse(episodePageFixture, animeUrl)

        assertEquals(listOf(989.0, 990.0), episodes.map { it.number })
        assertEquals(
            listOf(
                "https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh/episode/989",
                "https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh/episode/990",
            ),
            episodes.map { it.url },
        )
    }

    @Test
    fun `treats only the page link as the next episode list page`() {
        val links = KuramanimeEpisodeParser.pageLinks(episodePageFixture, animeUrl)

        assertEquals(
            listOf("https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh?page=2"),
            links,
        )
    }

    @Test
    fun `reads the anime title and slug`() {
        assertEquals("Blue Lock", KuramanimeEpisodeParser.animeTitle(fixture))
        assertEquals("blue-lock", KuramanimeEpisodeParser.animeSlug(fixture, animeUrl))
    }

    @Test
    fun `parses fractional episode numbers from both url forms`() {
        assertEquals(
            12.5,
            KuramanimeUrls.episodeNumber("$animeUrl-episode-12.5"),
        )
        assertEquals(
            12.5,
            KuramanimeUrls.episodeNumber(
                "https://v20.kuramanime.ing/anime/1351/blue-lock/episode/12.5",
            ),
        )
        assertEquals(
            12.0,
            KuramanimeUrls.episodeNumber("$animeUrl-episode-12"),
        )
    }

    @Test
    fun `parses episode numbers and anime references from urls`() {
        assertEquals(5.0, KuramanimeUrls.episodeNumber("$animeUrl-episode-5"))
        assertEquals(
            "25161",
            KuramanimeUrls.episodeId("https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5"),
        )
        val ref = KuramanimeUrls.animeRef(animeUrl)!!
        assertEquals("1351", ref.id)
        assertEquals("blue-lock", ref.slug)
        assertNull(KuramanimeUrls.animeRef("https://v20.kuramanime.ing/episode/25161/x-episode-5"))
    }

    @Test
    fun `rewrites an old domain onto the active base`() {
        assertEquals(
            "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5",
            KuramanimeUrls.withBase(
                "https://v19.kuramanime.ing/episode/25161/blue-lock-episode-5",
                KuramanimeUrls.DEFAULT_BASE,
            ),
        )
    }
}
