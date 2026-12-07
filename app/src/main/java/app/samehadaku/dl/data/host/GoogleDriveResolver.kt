package app.samehadaku.dl.data.host

import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Google Drive share link -> the usercontent endpoint that returns the file itself.
 * Large files skip the virus-scan page there, so no page scraping is needed.
 */
@Singleton
class GoogleDriveResolver @Inject constructor() : HostResolver {

    override val host: Host = Host.GDRIVE

    override suspend fun resolve(url: String): HostResolveResult {
        val id = GoogleDriveUrlParser.fileId(url)
            ?: return HostResolveResult.Failure(
                "ID berkas Google Drive tidak ditemukan di link ini",
                permanent = true,
            )
        return HostResolveResult.Success(
            directUrl = "https://drive.usercontent.google.com/download" +
                "?id=$id&export=download&confirm=t",
            headers = mapOf("Referer" to "https://drive.google.com/"),
        )
    }
}

object GoogleDriveUrlParser {

    fun fileId(url: String): String? {
        if (!url.contains("google", ignoreCase = true)) return null
        val path = try {
            URI(url).path.orEmpty()
        } catch (_: Exception) {
            return null
        }
        PATH_ID.find(path)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }?.let { return it }
        val query = try {
            URI(url).query.orEmpty()
        } catch (_: Exception) {
            return null
        }
        return query.split('&')
            .firstOrNull { it.startsWith("id=") }
            ?.substringAfter("id=")
            ?.takeIf { it.isNotBlank() }
    }

    private val PATH_ID = Regex("""/d/([A-Za-z0-9_-]+)""")
}
