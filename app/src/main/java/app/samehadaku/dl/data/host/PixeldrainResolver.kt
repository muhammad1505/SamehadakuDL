package app.samehadaku.dl.data.host

import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import java.net.URLDecoder

interface HostResolver {
    val host: Host
    suspend fun resolve(url: String): HostResolveResult
}

/**
 * Pure parsing helper for pixeldrain page URLs; no network access is required.
 */
object PixeldrainUrlParser {

    /** `pixeldrain.com/u/<id>` is a file, `/d/<id>` is the site's own folder link. */
    private val PATH = Regex("^/(u|d)/([A-Za-z0-9_-]+)")

    fun toDirectUrl(url: String): String? {
        val path = try {
            java.net.URI(url).path.orEmpty()
        } catch (_: Exception) {
            return null
        }
        val match = PATH.find(path) ?: return null
        val api = if (match.groupValues[1].equals("u", ignoreCase = true)) "file" else "filesystem"
        return "https://pixeldrain.com/api/$api/${match.groupValues[2]}?download"
    }
}

class PixeldrainResolver @javax.inject.Inject constructor() : HostResolver {
    override val host: Host = Host.PIXELDRAIN

    override suspend fun resolve(url: String): HostResolveResult {
        val direct = PixeldrainUrlParser.toDirectUrl(url)
        return if (direct != null) {
            HostResolveResult.Success(direct)
        } else {
            HostResolveResult.Failure("Link Pixeldrain tidak valid", permanent = true)
        }
    }
}

object MediafireUrlParser {

    fun buildCandidates(url: String): List<String> {
        val candidates = mutableListOf(url)
        if ("%25" in url) {
            val decoded = try {
                URLDecoder.decode(url.replace("+", "%2B"), "UTF-8")
            } catch (_: Exception) {
                null
            }
            if (decoded != null && decoded != url) candidates.add(decoded)
        }
        return candidates
    }
}
