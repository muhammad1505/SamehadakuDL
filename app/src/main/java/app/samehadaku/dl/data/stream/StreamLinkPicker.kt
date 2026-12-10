package app.samehadaku.dl.data.stream

import app.samehadaku.dl.data.host.HostResolverRegistry
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import app.samehadaku.dl.domain.model.QualityPreference
import app.samehadaku.dl.domain.model.StreamHostLink
import app.samehadaku.dl.domain.model.VideoFormat
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Turns the download-host links of an episode into playable video URLs.
 *
 * The player reuses the download servers through [HostResolverRegistry], so the
 * servers shown to the user are exactly the ones the downloader knows how to open
 * (Pixeldrain, Google Drive, kDrive/kTurbo, Dropbox, MediaFire, Gofile, Acefile, ...).
 *
 * [candidates] is cheap: it only orders the site's links. [resolve] is the network
 * part and runs for the server the user actually picked, cached per URL for a while.
 */
@Singleton
class StreamLinkPicker @Inject constructor(
    private val hosts: HostResolverRegistry,
    private val settings: SettingsRepository,
) {

    data class Playback(
        val url: String,
        val headers: Map<String, String>,
        val host: Host,
        val resolution: String,
    )

    private data class Cached(val playback: Playback, val savedAt: Long)

    private val cache = mutableMapOf<String, Cached>()

    /** Streamable links ordered by the saved quality preference, best first. */
    suspend fun candidates(links: DownloadLinks?): List<StreamHostLink> {
        if (links == null || links.isEmpty) return emptyList()
        val preference = runCatching { settings.currentQualityPreference() }.getOrNull()
        val all = mutableListOf<Pair<StreamHostLink, VideoFormat>>()
        for ((format, resolutions) in links.data) {
            for ((resolution, hosts) in resolutions) {
                for ((host, url) in hosts) {
                    if (host !in STREAMABLE_HOSTS) continue
                    all += StreamHostLink(host, format, resolution, url) to format
                }
            }
        }
        return all.sortedWith(
            compareBy<Pair<StreamHostLink, VideoFormat>> { rank(it.first, preference) }
                .thenBy { resolutionRank(it.first.resolution) }
                .thenBy { formatRank(it.second) },
        ).map { it.first }
    }

    /**
     * Resolves one candidate. Only successful links are cached: a tap on a server is
     * an explicit retry, so a failed host must be allowed to answer again.
     */
    suspend fun resolve(link: StreamHostLink): Playback? {
        cache[link.url]?.let { cached ->
            if (System.currentTimeMillis() - cached.savedAt < CACHE_TTL_MS) return cached.playback
            cache.remove(link.url)
        }
        val result = try {
            hosts.resolve(link.host, link.url)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Stream: %s gagal di-resolve", link.host.label)
            null
        }
        val playback = (result as? HostResolveResult.Success)?.let { success ->
            Playback(
                url = success.directUrl,
                headers = success.headers,
                host = link.host,
                resolution = link.resolution,
            )
        }
        // Only a working link is remembered. A failure used to be cached for five
        // minutes as well, so a server that failed once (for example while the
        // automatic start-up scan tried it) failed again instantly on every tap and
        // the episode looked like it only had one usable server.
        if (playback != null) {
            cache[link.url] = Cached(playback, System.currentTimeMillis())
            Timber.i("Stream: %s %s via %s", link.resolution, link.format.label, link.host.label)
        } else {
            cache.remove(link.url)
        }
        return playback
    }

    /** First candidate that actually resolves, used when no pick was made yet. */
    suspend fun pick(links: DownloadLinks?): Playback? {
        for (link in candidates(links).take(MAX_AUTO_ATTEMPTS)) {
            resolve(link)?.let { return it }
        }
        return null
    }

    /** Lower is better: the saved preference first, then a familiar resolution/host. */
    private fun rank(link: StreamHostLink, preference: QualityPreference?): Int {
        if (preference == null) return PREFERENCE_NONE
        val sameResolution = link.resolution == preference.resolution
        val sameHost = link.host == preference.host
        val sameFormat = link.format == preference.format
        return when {
            sameFormat && sameResolution && sameHost -> 0
            sameResolution && sameHost -> 1
            sameResolution && sameFormat -> 2
            sameResolution -> 3
            sameHost -> 4
            else -> PREFERENCE_NONE
        }
    }

    private fun resolutionRank(resolution: String): Int = when (resolution) {
        "720p" -> 0
        "1080p" -> 1
        "480p" -> 2
        "360p" -> 3
        else -> 4
    }

    /** MP4 plays everywhere; X265 files are the most likely to need a software decoder. */
    private fun formatRank(format: VideoFormat): Int = when (format) {
        VideoFormat.MP4 -> 0
        VideoFormat.MKV -> 1
        VideoFormat.X265 -> 2
    }

    private companion object {
        const val CACHE_TTL_MS = 5 * 60 * 1000L
        const val MAX_AUTO_ATTEMPTS = 3
        const val PREFERENCE_NONE = 5

        /** MEGA files are encrypted; PikPak and Transfer.it have no resolver at all. */
        val STREAMABLE_HOSTS: Set<Host> = Host.entries
            .filter { it.isDownloadable && it != Host.MEGA }
            .toSet()
    }
}
