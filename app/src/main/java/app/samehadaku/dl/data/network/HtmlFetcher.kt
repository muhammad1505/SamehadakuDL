package app.samehadaku.dl.data.network

import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.parser.DownloadLinkParser
import java.io.IOException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import timber.log.Timber

data class FetchedPage(
    val html: String,
    val finalUrl: String,
    val fromWebView: Boolean = false,
)

@Singleton
class HtmlFetcher @Inject constructor(
    private val clients: HttpClientFactory,
    private val webViewFetcher: WebViewHtmlFetcher,
    private val cloudflareSession: CloudflareSession,
) {

    suspend fun fetch(url: String, referer: String? = null): FetchedPage =
        withContext(Dispatchers.IO) {
            var lastError: Exception? = null

            for (attempt in 1..MAX_ATTEMPTS) {
                try {
                    val request = Request.Builder()
                        .url(url)
                        .apply {
                            if (!referer.isNullOrBlank()) header("Referer", referer)
                        }
                        .build()

                    clients.siteClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val finalUrl = response.request.url.toString()
                        val challenged = HttpClientFactory.isChallengeResponse(body)

                        if (response.code in 200..299 && !challenged) {
                            return@withContext FetchedPage(body, finalUrl)
                        }

                        if (challenged || response.code == 403 || response.code == 503) {
                            // Do not retry a Cloudflare challenge with OkHttp.
                            val viaWebView = fetchViaWebViewWhenPossible(url)
                            if (viaWebView != null) {
                                return@withContext FetchedPage(
                                    html = viaWebView,
                                    finalUrl = finalUrl,
                                    fromWebView = true,
                                )
                            }
                            throw NeedsVerificationException(url)
                        }

                        lastError = FetchFailureException("Server mengembalikan HTTP ${response.code}")
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: UnknownHostException) {
                    // Retrying a DNS failure usually just burns the WorkManager
                    // execution window (each lookup can take tens of seconds).
                    // Keep this to one line: Log aplikasi must not fill up with
                    // identical stack traces from every mirror attempt.
                    Timber.w(
                        "DNS lookup failed for %s: %s",
                        url,
                        error.message ?: "host tidak ditemukan",
                    )
                    val host = UrlUtils.hostOf(url) ?: url
                    throw NetworkUnavailableException(
                        message = "Tidak dapat terhubung ke $host. Periksa koneksi internet.",
                        cause = error,
                    )
                } catch (error: NeedsVerificationException) {
                    throw error
                } catch (error: Exception) {
                    lastError = error
                    // A timeout or reset is retried right away; printing the full
                    // stack for every subscription made the log unreadable and the
                    // retry usually succeeds anyway. Keep the detail as one line.
                    if (error is IOException) {
                        Timber.w(
                            "Fetch attempt %d failed for %s: %s",
                            attempt,
                            url,
                            error.message ?: error.javaClass.simpleName,
                        )
                    } else {
                        Timber.w(error, "Fetch attempt %d failed for %s", attempt, url)
                    }
                }

                // A connection that drops mid-request will not fix itself by
                // repeating the whole timeout three times. One quick retry is
                // enough before the caller aborts the whole check.
                if (lastError is IOException && attempt >= CONNECTIVITY_ATTEMPTS) break
                if (attempt < MAX_ATTEMPTS) {
                    delay(2_000L * attempt)
                }
            }

            // Timeouts, resets and SSL failures mean the site cannot be reached,
            // not that one page is missing. Reporting that as network-unavailable
            // lets the subscription check stop after the first anime instead of
            // repeating the same wait for every followed title.
            val failure = lastError
            if (failure is IOException) {
                val host = UrlUtils.hostOf(url) ?: url
                throw NetworkUnavailableException(
                    message = "Tidak dapat terhubung ke $host. Periksa koneksi internet.",
                    cause = failure,
                )
            }

            throw FetchFailureException(
                message = "Gagal mengambil halaman: ${failure?.message ?: "jaringan tidak tersedia"}",
                cause = failure,
            )
        }

    suspend fun fetchDownloadLinksPage(episodeUrl: String): FetchedPage {
        val page = fetch(episodeUrl, referer = app.samehadaku.dl.core.UrlUtils.siteRoot(episodeUrl))
        val refreshTarget = DownloadLinkParser.findMetaRefreshUrl(page.html, page.finalUrl)
            ?: return page
        return fetch(refreshTarget, referer = app.samehadaku.dl.core.UrlUtils.siteRoot(refreshTarget))
    }

    private suspend fun fetchViaWebViewWhenPossible(url: String): String? {
        if (!cloudflareSession.hasSession()) return null
        val html = try {
            webViewFetcher.fetch(url)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        } ?: return null
        if (html.isBlank() || HttpClientFactory.isChallengeResponse(html)) return null
        return html
    }

    private companion object {
        const val MAX_ATTEMPTS = 3

        /** Attempts allowed for connectivity errors before the run gives up. */
        const val CONNECTIVITY_ATTEMPTS = 2
    }
}
