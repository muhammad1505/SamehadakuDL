package app.samehadaku.dl.data.update

import app.samehadaku.dl.data.network.HttpClientFactory
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Reads the newest published release of this repository from the GitHub API.
 *
 * The release page is the same place the CI workflow publishes the signed APK
 * and its `SHA256SUMS`, so the updater always installs the exact artifact the
 * build produced instead of a re-packaged copy.
 */
@Singleton
class UpdateRepository @Inject constructor(
    private val clients: HttpClientFactory,
) {

    suspend fun latestRelease(): AppRelease? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .build()
        val body = try {
            clients.plainClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Timber.w("Update check returned HTTP %d", response.code)
                    null
                } else {
                    response.body?.string()
                }
            }
        } catch (error: IOException) {
            Timber.w("Update check failed: %s", error.message ?: error.javaClass.simpleName)
            null
        } ?: return@withContext null
        parseRelease(body)
    }

    /** Kept internal so the JSON shape can be unit tested without the network. */
    internal fun parseRelease(json: String): AppRelease? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val version = AppVersion.normalize(root.optString("tag_name")) ?: return null

        val assets = root.optJSONArray("assets") ?: JSONArray()
        var apkUrl: String? = null
        var apkSize = 0L
        var checksumsUrl: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            when {
                name.endsWith(".apk", ignoreCase = true) && apkUrl == null -> {
                    apkUrl = asset.optString("browser_download_url")
                    apkSize = asset.optLong("size")
                }
                name.equals("SHA256SUMS", ignoreCase = true) -> {
                    checksumsUrl = asset.optString("browser_download_url")
                }
            }
        }
        val downloadUrl = apkUrl?.takeIf { it.isNotBlank() } ?: return null

        return AppRelease(
            version = version,
            title = root.optString("name").ifBlank { "Samehadaku DL v$version" },
            notes = parseNotes(root.optString("body")),
            apkUrl = downloadUrl,
            apkSize = apkSize,
            checksumsUrl = checksumsUrl?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * `gh release create --generate-notes` writes bullet points under a heading;
     * those lines are the only part worth showing in the dialog. A release without
     * a body still gets one honest sentence instead of an empty sheet.
     */
    private fun parseNotes(body: String): List<String> {
        val bullets = body.lineSequence()
            .map { line -> line.trim() }
            .filter { line -> line.startsWith("- ") || line.startsWith("* ") }
            .map { line -> line.drop(2).trim() }
            .filter { line -> line.isNotBlank() }
            .take(MAX_NOTES)
            .toList()
        return bullets.ifEmpty { listOf("Rilis terbaru sudah tersedia untuk dipasang.") }
    }

    private companion object {
        const val RELEASE_API =
            "https://api.github.com/repos/muhammad1505/SamehadakuDL/releases/latest"
        const val MAX_NOTES = 12
    }
}
