package app.samehadaku.dl.data.network

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class SiteCookiesTest {

    private val url = "https://v2.samehadaku.how/anime/x".toHttpUrl()

    private fun SiteCookieJar.save(header: String) =
        saveFromResponse(url, listOf(Cookie.parse(url, header)!!))

    private fun SiteCookieJar.values() = loadForRequest(url).associate { it.name to it.value }

    @Test
    fun cookieBaruTidakMenghapusCookieLain() {
        val jar = SiteCookieJar()
        jar.save("sesi=abc; Path=/")
        jar.save("__cf_bm=1; Path=/")
        assertEquals(mapOf("sesi" to "abc", "__cf_bm" to "1"), jar.values())
    }

    @Test
    fun maxAgeNolMenghapusCookie() {
        val jar = SiteCookieJar()
        jar.save("sesi=abc; Path=/")
        jar.save("sesi=abc; Path=/; Max-Age=0")
        assertEquals(emptyMap<String, String>(), jar.values())
    }

    @Test
    fun clearanceDariSesiVerifikasiTetapTerkirim() {
        assertEquals(
            "sesi=baru; cf_clearance=ok; xsrf=1",
            mergeCookieHeaders("sesi=baru; cf_clearance=lama", "cf_clearance=ok; sesi=lama; xsrf=1"),
        )
    }
}
