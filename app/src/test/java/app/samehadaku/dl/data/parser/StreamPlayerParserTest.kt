package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamPlayerParserTest {

    private val pageUrl = "https://samehadaku.li/blue-lock-season-2-episode-1-subtitle-indonesia/"

    @Test
    fun `picks the embed iframe and skips ad frames`() {
        val html = """
            <html><head><title>Episode</title></head><body>
              <div class="player-embed">
                <iframe src="https://upbolt.to/e/wz747as3cp4m" allowfullscreen></iframe>
              </div>
              <script src="https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"></script>
            </body></html>
        """.trimIndent()

        assertEquals("https://upbolt.to/e/wz747as3cp4m", StreamPlayerParser.parse(html, pageUrl))
    }

    @Test
    fun `takes an m3u8 written into a Kuramanime style script`() {
        val html = """
            <html><head><title>Episode</title></head><body>
              <script>
                var source = "https://cdn.example.com/hls/ace/playlist.m3u8?token=abc";
              </script>
            </body></html>
        """.trimIndent()

        assertEquals(
            "https://cdn.example.com/hls/ace/playlist.m3u8?token=abc",
            StreamPlayerParser.parse(html, pageUrl),
        )
    }

    @Test
    fun `ignores ad iframes when no player is embedded`() {
        val html = """
            <html><body>
              <iframe src="https://www.googletagmanager.com/ns.html?id=GTM-123"></iframe>
              <iframe src="about:blank"></iframe>
            </body></html>
        """.trimIndent()

        assertNull(StreamPlayerParser.parse(html, pageUrl))
    }

    @Test
    fun `reads the player stored as a base64 option`() {
        val embed = """<IFRAME SRC="https://www.blogger.com/video.g?token=AD6v5abc" WIDTH=640 HEIGHT=360 allowfullscreen></IFRAME>"""
        val encoded = java.util.Base64.getEncoder().encodeToString(embed.toByteArray())
        val html = """
            <html><body>
              <select class="mirror" name="mirror">
                <option value="">Select Video Server</option>
                <option value="$encoded" data-index="1">Video</option>
              </select>
            </body></html>
        """.trimIndent()

        assertEquals(
            "https://www.blogger.com/video.g?token=AD6v5abc",
            StreamPlayerParser.parse(html, pageUrl),
        )
    }

    @Test
    fun `reads the player stored as a data uri option`() {
        val embed = """<iframe src="https://upbolt.to/e/wz747as3cp4m"></iframe>"""
        val encoded = java.util.Base64.getEncoder().encodeToString(embed.toByteArray())
        val html = """
            <html><body>
              <select class="mirror">
                <option value="data:text/html;base64,$encoded">HD-1</option>
              </select>
            </body></html>
        """.trimIndent()

        assertEquals("https://upbolt.to/e/wz747as3cp4m", StreamPlayerParser.parse(html, pageUrl))
    }

    @Test
    fun `resolves a protocol relative player source`() {
        val html = """
            <html><body>
              <video controls><source src="//cdn.example.com/ace/ep1.mp4" type="video/mp4"></video>
            </body></html>
        """.trimIndent()

        assertEquals("https://cdn.example.com/ace/ep1.mp4", StreamPlayerParser.parse(html, pageUrl))
    }
}
