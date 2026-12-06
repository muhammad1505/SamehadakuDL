package app.samehadaku.dl.data.parser

import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KuramanimeLinkParserTest {

    private val pageUrl = "https://v20.kuramanime.ing/episode/25161/blue-lock-episode-5"

    private val fixture = """
        <html><body>
          <div id="downloadLinkSection">
            <div class="row">
              <div class="col"><h6>MKV 720p (Softsub) — (193.67 MB)</h6></div>
            </div>
            <div class="row">
              <div class="col"><a class="btn" href="https://pixeldrain.com/u/extra1">Extra 1</a></div>
              <div class="col"><a class="btn" href="https://kuramadrive.com/kdrive/fileA">kDrive</a></div>
              <div class="col"><a class="btn" href="https://kuramadrive.com/kturbo/fileB">kTurbo</a></div>
              <div class="col"><a class="btn" href="https://mega.nz/file/megaC#keypart">MEGA</a></div>
              <div class="col"><a class="btn" href="https://drive.google.com/file/d/xyz/view">Google Drive</a></div>
            </div>
            <div class="row">
              <div class="col"><h6>MP4 480p (Hardsub) — (150 MB)</h6></div>
            </div>
            <div class="row">
              <div class="col"><a class="btn" href="https://pixeldrain.com/u/extra480">Extra 1</a></div>
            </div>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads every mirror of the 720p group`() {
        val links = KuramanimeLinkParser.parse(fixture, pageUrl)!!

        assertEquals(
            "https://pixeldrain.com/u/extra1",
            links.url(VideoFormat.MKV, "720p", Host.PIXELDRAIN),
        )
        assertEquals(
            "https://kuramadrive.com/kdrive/fileA",
            links.url(VideoFormat.MKV, "720p", Host.KDRIVE),
        )
        assertEquals(
            "https://kuramadrive.com/kturbo/fileB",
            links.url(VideoFormat.MKV, "720p", Host.KTURBO),
        )
        assertEquals(
            "https://mega.nz/file/megaC#keypart",
            links.url(VideoFormat.MKV, "720p", Host.MEGA),
        )
        // Mirrors the app cannot download are not offered.
        assertNull(links.url(VideoFormat.MKV, "720p", Host.GOFILE))
    }

    @Test
    fun `keeps the quality group of each button`() {
        val links = KuramanimeLinkParser.parse(fixture, pageUrl)!!

        assertEquals(
            "https://pixeldrain.com/u/extra480",
            links.url(VideoFormat.MP4, "480p", Host.PIXELDRAIN),
        )
        assertNull(links.url(VideoFormat.MKV, "480p", Host.PIXELDRAIN))
        assertEquals(listOf("MKV", "MP4"), links.formats().map { it.label })
    }

    @Test
    fun `returns null when the buttons are not in the page yet`() {
        val html = "<html><body><div id=\"downloadLinkSection\">" +
            "Terjadi kesalahan saat mengambil tautan unduh.</div></body></html>"
        assertNull(KuramanimeLinkParser.parse(html, pageUrl))
    }
}
