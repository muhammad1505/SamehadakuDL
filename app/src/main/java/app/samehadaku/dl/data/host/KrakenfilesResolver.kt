package app.samehadaku.dl.data.host

import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Krakenfiles page -> its `/download/...` link. */
@Singleton
class KrakenfilesResolver @Inject constructor(
    private val clients: HttpClientFactory,
) : HostResolver {

    override val host: Host = Host.KRAKENFILES

    override suspend fun resolve(url: String): HostResolveResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        val html = try {
            clients.plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext HostResolveResult.Failure(
                        "Krakenfiles mengembalikan HTTP ${response.code}",
                        permanent = response.code == 404 || response.code == 410,
                    )
                }
                response.body?.string().orEmpty()
            }
        } catch (error: Exception) {
            return@withContext HostResolveResult.Failure(
                "Gagal menghubungi Krakenfiles: ${error.message ?: "kesalahan jaringan"}",
            )
        }

        val candidate = DOWNLOAD_LINK.find(html)?.groupValues?.get(1)?.replace("&amp;", "&")
            ?: return@withContext HostResolveResult.Failure(
                "Tombol unduh Krakenfiles tidak ditemukan (file mungkin sudah dihapus)",
            )
        val direct = try {
            URI(BASE).resolve(candidate).toString()
        } catch (_: Exception) {
            candidate
        }
        HostResolveResult.Success(direct, headers = mapOf("Referer" to url))
    }

    private companion object {
        const val BASE = "https://krakenfiles.com/"
        const val BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        val DOWNLOAD_LINK = Regex("""href="(/download/[^"]+)"""")
    }
}
