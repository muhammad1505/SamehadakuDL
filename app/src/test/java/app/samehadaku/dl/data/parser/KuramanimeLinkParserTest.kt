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
              <div class="col"><a class="btn" href="https://pixeldrain.com/d/extra1">Extra 1</a></div>
              <div class="col"><a class="btn" href="https://mypikpak.com/s/pikpak2">Extra 2</a></div>
              <div class="col">
                <a class="btn" href="https://www.dropbox.com/scl/fi/key/ep720.mkv?rlkey=x&amp;dl=0">Extra 3</a>
              </div>
              <div class="col"><a class="btn" href="https://kuramadrive.com/kdrive/fileA">kDrive</a></div>
              <div class="col"><a class="btn" href="https://kuramadrive.com/kturbo/fileB">kTurbo</a></div>
              <div class="col"><a class="btn" href="https://mega.nz/file/megaC#keypart">MEGA</a></div>
              <div class="col"><a class="btn" href="https://drive.google.com/file/d/xyz/view">Google Drive</a></div>
              <div class="col"><a class="btn" href="https://krakenfiles.com/view/krak1/file.html">Krakenfiles</a></div>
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
            "https://pixeldrain.com/d/extra1",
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
        // Extra 2/3 are not fixed hosts: here PikPak and Dropbox, taken from the link.
        assertEquals(
            "https://mypikpak.com/s/pikpak2",
            links.url(VideoFormat.MKV, "720p", Host.PIKPAK),
        )
        assertEquals(
            "https://www.dropbox.com/scl/fi/key/ep720.mkv?rlkey=x&dl=0",
            links.url(VideoFormat.MKV, "720p", Host.DROPBOX),
        )
        assertEquals(
            "https://drive.google.com/file/d/xyz/view",
            links.url(VideoFormat.MKV, "720p", Host.GDRIVE),
        )
        assertEquals(
            "https://krakenfiles.com/view/krak1/file.html",
            links.url(VideoFormat.MKV, "720p", Host.KRAKENFILES),
        )
        // Hosts the site does not list stay empty.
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
