package app.samehadaku.dl.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KuramanimeScheduleParserTest {

    private val pageUrl = "https://v20.kuramanime.ing/schedule?page=1"

    private val fixture = """
        <html><body>
          <div id="animeList">
            <div class="filter__gallery">
              <input type="hidden" class="actual-schedule-ep-3187-real" value="2">
              <a href="https://v20.kuramanime.ing/anime/3187/the-idolm-at-ster-shiny-colors-2nd-season">
                <div class="product__sidebar__view__item set-bg"
                     data-setbg="https://r2.nyomo.my.id/images/idolmaster.png">
                  <div class="ep">
                    <span class="schedule-ep-3187"></span>
                    <span class="actual-schedule-ep-3187" style="display: none;">
                      Selanjutnya: Ep
                      2
                    </span>
                  </div>
                  <div class="view">
                    <span class="actual-schedule-info-3187">
                      Senin
                      (04:39 WIB)
                    </span>
                  </div>
                  <h5 class="sidebar-title-h5 px-2 py-2">The iDOLM@STER Shiny Colors 2nd Season</h5>
                </div>
              </a>
              <input type="hidden" class="actual-schedule-ep-1480-real" value="76">
              <a href="/anime/1480/urusei-yatsura">
                <div class="product__sidebar__view__item set-bg" data-setbg="/images/urusei.jpg">
                  <div class="ep">
                    <span class="actual-schedule-ep-1480" style="display: none;">
                      Selanjutnya: Ep 76
                    </span>
                  </div>
                  <div class="view">
                    <span class="actual-schedule-info-1480">Tidak Tentu</span>
                  </div>
                  <h5 class="sidebar-title-h5 px-2 py-2">Urusei Yatsura</h5>
                </div>
              </a>
              <a href="/anime/1/no-title">
                <div class="product__sidebar__view__item set-bg"></div>
              </a>
            </div>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `reads day, time, episode and poster from schedule cards`() {
        val items = KuramanimeScheduleParser.parse(fixture, pageUrl)

        assertEquals(2, items.size)
        val first = items.first()
        assertEquals("Senin", first.day)
        assertEquals("The iDOLM@STER Shiny Colors 2nd Season", first.title)
        assertEquals("04:39", first.time)
        assertEquals("Ep 2", first.episode)
        assertEquals(
            "https://r2.nyomo.my.id/images/idolmaster.png",
            first.coverUrl,
        )
        assertEquals(
            "https://v20.kuramanime.ing/anime/3187/the-idolm-at-ster-shiny-colors-2nd-season",
            first.url,
        )
        assertNull(first.status)
    }

    @Test
    fun `keeps anime without a fixed day and resolves relative links`() {
        val second = KuramanimeScheduleParser.parse(fixture, pageUrl)[1]

        assertEquals("Tidak Tentu", second.day)
        assertEquals("Ep 76", second.episode)
        assertNull(second.time)
        assertEquals("https://v20.kuramanime.ing/anime/1480/urusei-yatsura", second.url)
        assertEquals("https://v20.kuramanime.ing/images/urusei.jpg", second.coverUrl)
    }

    @Test
    fun `ignores empty pages and cards without a title`() {
        assertEquals(
            emptyList<String>(),
            KuramanimeScheduleParser.parse("<html><body></body></html>", pageUrl).map { it.title },
        )
    }
}
