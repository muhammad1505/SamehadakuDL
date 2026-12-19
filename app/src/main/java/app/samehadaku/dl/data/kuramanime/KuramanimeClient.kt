package app.samehadaku.dl.data.kuramanime

import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.network.FetchFailureException
import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.data.network.NeedsVerificationException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.jsoup.Jsoup
import timber.log.Timber

data class KuramanimePage(val html: String, val finalUrl: String)

/**
 * Kuramanime renders its download buttons with JavaScript: the page only carries a
 * script key (`data-kk`), that script file exposes a handful of `process.env` values,
 * one of them names the token endpoint and another names the query key the page accepts.
 * The buttons finally arrive as the response of a POST to the episode page itself.
 *
 * This client follows that flow exactly, mirroring the reference Python script, and
 * keeps the discovered domain so old `v20.`/`v21.` links keep working after the site
 * moves. Values below are the script's fallbacks for when the env file cannot be read.
 */
@Singleton
class KuramanimeClient @Inject constructor(
    private val clients: HttpClientFactory,
) {

    data class Env(
        val authPrefix: String,
        val authRoute: String,
        val authKey: String,
        val authToken: String,
        val pageTokenKey: String,
        val streamServerKey: String,
    )

    @Volatile
    private var baseUrl: String = KuramanimeUrls.DEFAULT_BASE

    private val pageCache = ConcurrentHashMap<String, CachedPage>()

    suspend fun fetch(
        url: String,
        referer: String? = null,
        refresh: Boolean = false,
    ): KuramanimePage =
        withContext(Dispatchers.IO) {
            // Keep the query: search pages differ only by `?search=`, so the normalised
            // key (which drops it) would hand back the cards of an earlier query.
            val key = url.trim().substringBefore('#')
            if (refresh) {
                pageCache.remove(key)
            } else {
                pageCache[key]?.let { cached ->
                    if (System.currentTimeMillis() - cached.savedAt < PAGE_TTL_MS) {
                        return@withContext KuramanimePage(cached.html, cached.finalUrl)
                    }
                    pageCache.remove(key)
                }
            }

            val page = get(url, referer)
            pageCache[key] = CachedPage(page.html, page.finalUrl, System.currentTimeMillis())
            if (pageCache.size > MAX_CACHED_PAGES) {
                val oldest = pageCache.minByOrNull { it.value.savedAt }?.key
                if (oldest != null) pageCache.remove(oldest)
            }
            page
        }

    /**
     * Re-requests the episode page with the site token so the mirror buttons are part of
     * the response. Returns null when the token flow could not be completed, which lets
     * the caller report that the links are not available yet.
     */
    suspend fun downloadSection(episodeUrl: String): KuramanimePage? =
        withContext(Dispatchers.IO) {
            val page = fetch(episodeUrl, referer = baseUrl)
            val document = Jsoup.parse(page.html, page.finalUrl)

            val appUrl = document.selectFirst("input#appUrl")?.attr("value")
                ?.trim()
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?.trimEnd('/')
                ?: UrlUtils.siteRoot(page.finalUrl).trimEnd('/')

            val scriptKey = document.selectFirst("[data-kk]")?.attr("data-kk")?.trim().orEmpty()
            val env = readEnv(appUrl, scriptKey, page.finalUrl)
            val token = fetchToken(appUrl, env, page.finalUrl) ?: run {
                Timber.w("Kuramanime: token halaman tidak didapat untuk %s", episodeUrl)
                return@withContext null
            }
            val pageNumber = checkPageNumber(document, page.finalUrl)

            val postUrl = page.finalUrl.toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter(env.pageTokenKey, token)
                ?.addQueryParameter(env.streamServerKey, STREAM_SERVER)
                ?.addQueryParameter("page", pageNumber.toString())
                ?.build()
                ?: return@withContext null

            val body = FormBody.Builder()
                .add("authorization", LOAD_AUTH)
                .add("data", "")
                .build()
            val request = Request.Builder()
                .url(postUrl)
                .post(body)
                .header("Referer", page.finalUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Accept", "text/html, */*; q=0.01")
                .build()

            execute(request, page.finalUrl)?.let { html ->
                KuramanimePage(html, page.finalUrl)
            }
        }

    private fun get(url: String, referer: String?): KuramanimePage {
        return try {
            executeRequest(getRequest(url, referer))
        } catch (error: IOException) {
            // Old numeric domains stop resolving; retry once on the base that worked.
            val adapted = KuramanimeUrls.withBase(url, baseUrl)
            if (adapted == url) {
                throw FetchFailureException(
                    "Tidak dapat terhubung ke Kuramanime. Periksa koneksi internet.",
                    error,
                )
            }
            Timber.i("Kuramanime: domain berganti, mencoba %s", adapted)
            executeRequest(getRequest(adapted, referer))
        }
    }

    private fun getRequest(url: String, referer: String?): Request =
        Request.Builder()
            .url(url)
            .apply {
                referer?.let { header("Referer", it) }
                header("Accept", HTML_ACCEPT)
                header("Accept-Language", "en-US,en;q=0.9,id;q=0.8")
                header("User-Agent", MOBILE_UA)
            }
            .build()

    private fun executeRequest(request: Request): KuramanimePage {
        val response = clients.siteClient.newCall(request).execute()
        return response.use { readResponse(it) }
    }

    private fun readResponse(response: okhttp3.Response): KuramanimePage {
        val finalUrl = response.request.url.toString()
        if (response.code !in 200..299) {
            throw FetchFailureException("Kuramanime mengembalikan HTTP ${response.code}")
        }
        val body = try {
            response.body?.string().orEmpty()
        } catch (error: IOException) {
            throw FetchFailureException("Gagal membaca halaman Kuramanime", error)
        }
        if (HttpClientFactory.isChallengeResponse(body)) {
            throw NeedsVerificationException(finalUrl)
        }
        if (body.isBlank()) {
            throw FetchFailureException("Halaman Kuramanime kosong")
        }
        baseUrl = UrlUtils.siteRoot(finalUrl).trimEnd('/')
        return KuramanimePage(body, finalUrl)
    }

    private fun execute(request: Request, referer: String): String? {
        val call = request.newBuilder().header("Referer", referer).build()
        return try {
            clients.siteClient.newCall(call).execute().use { response ->
                if (response.code !in 200..299) {
                    Timber.w("Kuramanime POST HTTP %d", response.code)
                    return null
                }
                val body = response.body?.string().orEmpty()
                body.ifBlank { null }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.w(error, "Kuramanime POST gagal")
            null
        }
    }

    private fun readEnv(appUrl: String, scriptKey: String, episodeUrl: String): Env {
        val env = DEFAULT_ENV
        if (scriptKey.isBlank()) return env

        val request = Request.Builder()
            .url("$appUrl/assets/js/$scriptKey.js")
            .header("Referer", episodeUrl)
            .header("Accept", "*/*")
            .header("User-Agent", MOBILE_UA)
            .build()
        val source = try {
            clients.siteClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string().orEmpty() else ""
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: env script tidak terbaca")
            ""
        }
        if (source.isBlank()) return env

        fun value(key: String, fallback: String): String =
            envValue(source, key) ?: fallback

        return Env(
            authPrefix = value("MIX_PREFIX_AUTH_ROUTE_PARAM", env.authPrefix),
            authRoute = value("MIX_AUTH_ROUTE_PARAM", env.authRoute),
            authKey = value("MIX_AUTH_KEY", env.authKey),
            authToken = value("MIX_AUTH_TOKEN", env.authToken),
            pageTokenKey = value("MIX_PAGE_TOKEN_KEY", env.pageTokenKey),
            streamServerKey = value("MIX_STREAM_SERVER_KEY", env.streamServerKey),
        )
    }

    private fun fetchToken(appUrl: String, env: Env, episodeUrl: String): String? {
        val route = env.authRoute.trim().trimStart('/')
        if (route.isEmpty()) return null
        val prefix = env.authPrefix.trim().trim('/')
        val path = listOf(prefix, route).filter { it.isNotEmpty() }.joinToString("/")

        val request = Request.Builder()
            .url("$appUrl/$path")
            .header("Referer", episodeUrl)
            .header("X-Fuck-ID", "${env.authKey}:${env.authToken}")
            .header("X-Request-ID", randomId())
            .header("X-Request-Index", "0")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Accept", "text/plain, */*; q=0.01")
            .header("User-Agent", MOBILE_UA)
            .build()
        return try {
            clients.siteClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isBlank()) return null
                // The endpoint now answers {"token":"..."} instead of a bare string.
                TOKEN_VALUE.find(body)?.groupValues?.get(1)
                    ?: body.trim('"').ifBlank { null }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramanime: token gagal diambil")
            null
        }
    }

    /** `checkEp`/`checkBatch` tells the page which result page the buttons should come from. */
    private fun checkPageNumber(document: org.jsoup.nodes.Document, pageUrl: String): Int {
        val checkUrl = document.selectFirst("input#checkEp")?.attr("value")
            ?.trim()
            ?.ifBlank { null }
            ?: document.selectFirst("input#checkBatch")?.attr("value")?.trim()?.ifBlank { null }
            ?: return 1

        val csrf = document.selectFirst("meta[name=csrf-token]")?.attr("content").orEmpty()
        val absolute = UrlUtils.resolve(pageUrl, checkUrl) ?: return 1
        if (!UrlUtils.isHttpUrl(absolute)) return 1
        val request = Request.Builder()
            .url(absolute)
            .apply {
                header("Referer", pageUrl)
                header("X-Requested-With", "XMLHttpRequest")
                header("Accept", "application/json, text/javascript, */*; q=0.01")
                if (csrf.isNotBlank()) header("X-CSRF-TOKEN", csrf)
                header("User-Agent", MOBILE_UA)
            }
            .build()
        return try {
            clients.siteClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return 1
                val body = response.body?.string().orEmpty().trim().trim('"')
                body.toIntOrNull() ?: 1
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            1
        }
    }

    private fun randomId(): String =
        (1..6).map { ALPHABET.random() }.joinToString("")

    private data class CachedPage(val html: String, val finalUrl: String, val savedAt: Long)

    private companion object {
        const val PAGE_TTL_MS = 5 * 60 * 1000L
        const val MAX_CACHED_PAGES = 24
        const val LOAD_AUTH = "kJuHHkaqcBFXiGMHQf6bJw8YAyDcwGD8Ur"
        const val STREAM_SERVER = "kuramadrive"
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        const val HTML_ACCEPT =
            "text/html,application/xhtml+xml,application/xml;q=0.9," +
                "image/avif,image/webp,*/*;q=0.8"
        const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

        val DEFAULT_ENV = Env(
            authPrefix = "assets/",
            authRoute = "Ks6sqSgloPTlHMl.txt",
            authKey = "rFj8fp1nxMuNfKq",
            authToken = "ijjAwj6Jze0kscx",
            pageTokenKey = "Ub3BzhijicHXZdv",
            streamServerKey = "C2XAPerzX1BM7V9",
        )

        val TOKEN_VALUE = Regex(""""token"\s*:\s*"([^"]+)"""")

        fun envValue(source: String, key: String): String? =
            Regex("""\b${Regex.escape(key)}\s*:\s*['"]([^'"]+)['"]""")
                .find(source)
                ?.groupValues
                ?.get(1)
    }
}
