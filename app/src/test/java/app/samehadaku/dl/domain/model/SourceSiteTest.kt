package app.samehadaku.dl.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceSiteTest {

    @Test
    fun `current kuramanime domain is recognised`() {
        assertEquals(
            SourceSite.KURAMANIME,
            SourceSite.fromUrl("https://v20.kuramanime.ing/episode/1180/hotel-inhumans-episode-10"),
        )
    }

    @Test
    fun `old kuramanime domains stay recognised`() {
        assertEquals(
            SourceSite.KURAMANIME,
            SourceSite.fromUrl("https://kuramanime.com/anime/1351/hotel-inhumans"),
        )
    }

    @Test
    fun `samehadaku links are labelled as samehadaku`() {
        assertEquals(
            SourceSite.SAMEHADAKU,
            SourceSite.fromUrl("https://v2.samehadaku.how/blue-lock-season-2-episode-1/"),
        )
    }

    @Test
    fun `missing url falls back to samehadaku`() {
        assertEquals(SourceSite.SAMEHADAKU, SourceSite.fromUrl(null))
        assertEquals(SourceSite.SAMEHADAKU, SourceSite.fromUrl(""))
        assertEquals(SourceSite.SAMEHADAKU, SourceSite.fromUrl("bukan url"))
    }

    @Test
    fun `labels are readable`() {
        assertEquals("Samehadaku", SourceSite.SAMEHADAKU.label)
        assertEquals("Kuramanime", SourceSite.KURAMANIME.label)
    }
}
