package app.samehadaku.dl.data.network

import java.util.concurrent.ConcurrentHashMap
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Session cookies per host. A new Set-Cookie only replaces the cookie with the
 * same name, domain and path; the others (such as the site session) stay.
 */
internal class SiteCookieJar(
    private val now: () -> Long = System::currentTimeMillis,
) : CookieJar {
    private val store = ConcurrentHashMap<String, List<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        store.compute(url.host) { _, old ->
            (old.orEmpty() + cookies)
                .associateBy { Triple(it.name, it.domain, it.path) }
                .values
                .filter { it.expiresAt > now() }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        store[url.host].orEmpty().filter { it.expiresAt > now() && it.matches(url) }
}

/**
 * Joins two Cookie headers by name. Cookies already on the request are newer and
 * win, except cf_clearance, which must come from the verified WebView session.
 */
internal fun mergeCookieHeaders(current: String?, session: String): String {
    val merged = LinkedHashMap<String, String>()
    fun read(header: String?, overwrites: (String) -> Boolean) {
        header.orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { pair ->
            val name = pair.substringBefore('=')
            if (name !in merged || overwrites(name)) merged[name] = pair
        }
    }
    read(current) { true }
    read(session) { it == "cf_clearance" }
    return merged.values.joinToString("; ")
}
