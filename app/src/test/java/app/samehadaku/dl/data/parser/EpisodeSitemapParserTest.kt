package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeSitemapParserTest {

    @Test
    fun `reads episode urls for the requested anime only`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
              <url><loc>https://v2.samehadaku.how/one-piece-episode-1180/</loc></url>
              <url><loc>https://v2.samehadaku.how/one-piece-episode-1/</loc></url>
              <url><loc>https://v2.samehadaku.how/one-piece-film-red/</loc></url>
              <url><loc>https://v2.samehadaku.how/naruto-episode-1/</loc></url>
            </urlset>
        """.trimIndent()

        val episodes = EpisodeSitemapParser.episodes(xml, "one-piece")

        assertEquals(listOf(1.0, 1180.0), episodes.map { it.number })
        assertEquals(
            "https://v2.samehadaku.how/one-piece-episode-1/",
            episodes.first().url,
        )
    }

    @Test
    fun `matches season spelling variants`() {
        val xml = """
            <urlset>
              <url><loc>https://samehadaku.li/ao-ashi-season-2-episode-5-subtitle-indonesia/</loc></url>
            </urlset>
        """.trimIndent()

        val episodes = EpisodeSitemapParser.episodes(xml, "ao-ashi-s2")

        assertEquals(listOf(5.0), episodes.map { it.number })
    }

    @Test
    fun `keeps fractional specials in sitemap episode lists`() {
        val xml = """
            <urlset>
              <url><loc>https://v2.samehadaku.how/blue-lock-episode-12.5/</loc></url>
              <url><loc>https://v2.samehadaku.how/blue-lock-episode-12/</loc></url>
            </urlset>
        """.trimIndent()

        val episodes = EpisodeSitemapParser.episodes(xml, "blue-lock")

        assertEquals(listOf(12.0, 12.5), episodes.map { it.number })
    }

    @Test
    fun `reads sitemap index locations`() {
        val xml = """
            <sitemapindex>
              <sitemap><loc>https://v2.samehadaku.how/wp-sitemap-posts-post-1.xml</loc></sitemap>
              <sitemap><loc>https://v2.samehadaku.how/wp-sitemap-posts-anime-1.xml</loc></sitemap>
            </sitemapindex>
        """.trimIndent()

        assertEquals(
            listOf(
                "https://v2.samehadaku.how/wp-sitemap-posts-post-1.xml",
                "https://v2.samehadaku.how/wp-sitemap-posts-anime-1.xml",
            ),
            EpisodeSitemapParser.urls(xml),
        )
    }
}
