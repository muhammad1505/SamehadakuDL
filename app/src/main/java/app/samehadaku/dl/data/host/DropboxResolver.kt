package app.samehadaku.dl.data.host

import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import javax.inject.Inject
import javax.inject.Singleton

/** Dropbox share link -> the same link with the download flag turned on. */
@Singleton
class DropboxResolver @Inject constructor() : HostResolver {

    override val host: Host = Host.DROPBOX

    override suspend fun resolve(url: String): HostResolveResult {
        val direct = DropboxUrlParser.toDirectUrl(url)
            ?: return HostResolveResult.Failure("Link Dropbox tidak valid", permanent = true)
        return HostResolveResult.Success(direct)
    }
}

object DropboxUrlParser {

    fun toDirectUrl(url: String): String? {
        if (!url.contains("dropbox.com", ignoreCase = true)) return null
        // A preview link carries dl=0; switch it in place instead of adding a second flag.
        val switched = url.replace("?dl=0", "?dl=1").replace("&dl=0", "&dl=1")
        if (switched.contains("dl=1")) return switched
        val separator = if ('?' in switched) '&' else '?'
        return "$switched${separator}dl=1"
    }
}
