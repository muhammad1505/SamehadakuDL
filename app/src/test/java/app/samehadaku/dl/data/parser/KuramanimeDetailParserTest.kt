package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KuramanimeDetailParserTest {

    private val pageUrl = "https://v20.kuramanime.ing/anime/50/one-piece-OreGjicNb0Fh/"

    private val fixture = """
        <html><body>
          <div class="anime__details__pic__mobile set-bg" data-setbg="/images/op.jpg">
            <div class="ep"><i class="fa fa-star"></i> 8.67</div>
          </div>
          <div class="anime__details__text">
            <div class="anime__details__title"><h3>One Piece</h3></div>
            <p id="synopsisField">
              Gol D. Roger dikenal sebagai Raja Bajak Laut, makhluk terkuat yang
              pernah mengarungi Grand Line.
            </p>
          </div>
          <div class="anime__details__widget">
            <ul>
              <li><div class="row"><div class="col-3"><span>Tipe:</span></div>
                <div class="col-9"><a href="/properties/type/TV">TV</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Episode:</span></div>
                <div class="col-9"><a href="">?</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Status:</span></div>
                <div class="col-9"><a href="/quick/ongoing">Sedang Tayang</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Tayang:</span></div>
                <div class="col-9"><a href="">20 Okt 1999 s/d</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Musim:</span></div>
                <div class="col-9"><a href="/properties/season/fall-1999">Fall 1999</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Durasi:</span></div>
                <div class="col-9"><a href="/properties/duration/24">24 menit</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Adaptasi:</span></div>
                <div class="col-9"><a href="/properties/source/Manga">Manga</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Studio:</span></div>
                <div class="col-9"><a href="/properties/studio/toei">Toei Animation</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Produser:</span></div>
                <div class="col-9"><a href="">Fuji TV</a></div></div></li>
              <li><div class="row"><div class="col-3"><span>Genre:</span></div>
                <div class="col-9">
                  <a href="/properties/genre/action">Action,</a>
                  <a href="/properties/genre/adventure">Adventure,</a>
                  <a href="/properties/genre/fantasy">Fantasy</a>
                </div></div></li>
            </ul>
          </div>
          <div class="anime__post">
            <a href="/properties/genre/pirates">Pirates</a>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads synopsis, score and info table`() {
        val detail = KuramanimeDetailParser.parse(fixture, pageUrl)!!

        assertEquals("One Piece", detail.title)
        assertTrue(detail.description!!.startsWith("Gol D. Roger"))
        assertEquals("8.67", detail.rating)
        assertEquals("TV", detail.type)
        assertEquals("Sedang Tayang", detail.status)
        assertEquals("Fall 1999", detail.season)
        assertEquals("24 menit", detail.duration)
        assertEquals("Manga", detail.source)
        assertEquals("Toei Animation", detail.studio)
        assertEquals("Fuji TV", detail.producers)
        assertEquals("20 Okt 1999 s/d", detail.released)
        assertNull(detail.totalEpisodes)
    }

    @Test
    fun `keeps only the genre row`() {
        val genres = KuramanimeDetailParser.parse(fixture, pageUrl)!!.genres

        assertEquals(listOf("Action", "Adventure", "Fantasy"), genres)
    }

    @Test
    fun `returns null when the page carries no summary`() {
        assertNull(KuramanimeDetailParser.parse("<html><body></body></html>", pageUrl))
    }
}
