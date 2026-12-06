package app.samehadaku.dl.data.host

import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.domain.model.HostResolveResult
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.jsoup.Jsoup
import timber.log.Timber

object KuramadriveUrlParser {

    data class Ref(val turbo: Boolean, val id: String)

    private val PATH = Regex("""^/(kdrive|kturbo)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

    fun parse(url: String): Ref? {
        val path = try {
            URI(url).path.orEmpty()
        } catch (_: Exception) {
            return null
        }
        val match = PATH.find(path) ?: return null
        val id = match.groupValues[2]
        if (id.isBlank()) return null
        return Ref(turbo = match.groupValues[1].equals("kturbo", ignoreCase = true), id = id)
    }
}

/**
 * kDrive and kTurbo pages are thin wrappers around the Kuramadrive API: a token call
 * returns short lived credentials, then one "check" call per hosting server answers
 * with the real file URL (kTurbo additionally wants the token on the file request).
 *
 * Ported from the reference Python script; the bearer constant and the server list
 * are the two things the site can change, which is why a failed resolve stays
 * retryable instead of marking the link permanently dead.
 */
@Singleton
class KuramadriveResolver @Inject constructor(
    private val clients: HttpClientFactory,
) {

    suspend fun resolve(url: String, turbo: Boolean): HostResolveResult =
        withContext(Dispatchers.IO) {
            val ref = KuramadriveUrlParser.parse(url)
                ?: return@withContext HostResolveResult.Failure(
                    if (turbo) "Link kTurbo tidak valid" else "Link kDrive tidak valid",
                    permanent = true,
                )

            val servers = pageServers(url, ref)
            val tokens = requestToken(ref)
                ?: return@withContext HostResolveResult.Failure(
                    "Gagal mengambil token kuramadrive",
                    permanent = false,
                )
            val accessToken = tokens.optString("access_token").orEmpty()
            if (accessToken.isBlank()) {
                return@withContext HostResolveResult.Failure(
                    "Token kuramadrive tidak berisi akses",
                    permanent = false,
                )
            }

            val errors = mutableListOf<String>()
            for (server in servers) {
                val payload = JSONObject().put("gtokens", tokens)
                if (server.domain.isNotBlank()) payload.put("domain", server.domain)
                if (server.domainDrive.isNotBlank()) payload.put("domain_drive", server.domainDrive)

                val data = postCheck(ref, payload)
                if (data == null) {
                    errors += "${server.label}: tidak ada jawaban"
                    continue
                }
                val status = data.opt("status")
                val state = when (status) {
                    is JSONObject -> status.optString("status")
                    null -> ""
                    else -> status.toString()
                }
                val directUrl = data.optString("url")
                if (state.equals("ok", ignoreCase = true) &&
                    directUrl.isNotBlank() &&
                    !directUrl.contains("/view/")
                ) {
                    val headers = if (turbo) mapOf("Authorization" to "Bearer $accessToken") else emptyMap()
                    return@withContext HostResolveResult.Success(
                        directUrl = directUrl,
                        headers = headers,
                    )
                }
                errors += "${server.label}: ${state.ifBlank { "tidak tersedia" }}"
            }

            Timber.w("Kuramadrive %s gagal: %s", url, errors.joinToString("; "))
            HostResolveResult.Failure(
                "${if (turbo) "kTurbo" else "kDrive"} tidak memberikan file: " +
                    errors.joinToString("; ").ifBlank { "server tidak merespons" },
                permanent = false,
            )
        }

    private fun pageServers(url: String, ref: KuramadriveUrlParser.Ref): List<Server> {
        val html = try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                .header("User-Agent", MOBILE_UA)
                .build()
            clients.siteClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string().orEmpty() else ""
            }
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramadrive: halaman tidak terbaca")
            ""
        }

        if (html.isNotBlank()) {
            val document = Jsoup.parse(html, url)
            val servers = document.select(".check-status").mapNotNull { element ->
                Server(
                    domain = element.attr("data-domain").trim(),
                    domainDrive = element.attr("data-domain-drive").trim(),
                    label = element.attr("data-label").trim(),
                )
            }
            if (servers.isNotEmpty()) return servers
        }

        return if (ref.turbo) {
            listOf(Server("kuramadrive-turbo", "https://amiya.my.id", "kTurbo"))
        } else {
            listOf(Server("https://horikita.my.id", "", "kDrive"))
        }
    }

    private fun requestToken(ref: KuramadriveUrlParser.Ref): JSONObject? {
        val request = Request.Builder()
            .url("https://v1.kuramadrive.com/api/v1/drive/file/${ref.id}/token")
            .post("{}".toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $DRIVE_AUTH")
            .header("Origin", "https://v1.kuramadrive.com")
            .header("User-Agent", MOBILE_UA)
            .build()
        return try {
            clients.plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                JSONObject(response.body?.string().orEmpty()).optJSONObject("data")
            }
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramadrive: token gagal")
            null
        }
    }

    private fun postCheck(ref: KuramadriveUrlParser.Ref, payload: JSONObject): JSONObject? {
        val mode = if (ref.turbo) "turbo" else "drive"
        val request = Request.Builder()
            .url("https://v1.kuramadrive.com/api/v1/$mode/file/${ref.id}/check")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $DRIVE_AUTH")
            .header("Origin", "https://v1.kuramadrive.com")
            .header("User-Agent", MOBILE_UA)
            .build()
        return try {
            clients.plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                JSONObject(response.body?.string().orEmpty()).optJSONObject("data")
            }
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Kuramadrive: check gagal")
            null
        }
    }

    private data class Server(val domain: String, val domainDrive: String, val label: String)

    private companion object {
        const val DRIVE_AUTH = "Dll5gl7Vo8MyAKbGotIhr5OFi8JxMo4JD0oPS"
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
