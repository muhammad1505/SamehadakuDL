package app.samehadaku.dl.data.stream

import app.samehadaku.dl.data.host.HostResolverRegistry
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import app.samehadaku.dl.domain.model.QualityPreference
import app.samehadaku.dl.domain.model.VideoFormat
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Turns the download-host links of an episode into one direct video URL the native
 * player can open.
 *
 * Streaming used to be a WebView on the episode page, which shows the whole site
 * instead of the video. The download hosts already have resolvers
 * ([HostResolverRegistry]), so the same servers the downloader uses are reused here:
 * Pixeldrain, Google Drive, kDrive/kTurbo, Dropbox, MediaFire, Gofile, Acefile, ... .
 *
 * Only a few candidates are tried because every resolve is a network round trip; the
 * saved quality preference decides which one goes first, and [MEGA] is skipped since
 * its files are AES-CTR encrypted and cannot be handed to ExoPlayer.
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

    suspend fun pick(links: DownloadLinks?): Playback? {
        if (links == null || links.isEmpty) return null
        val preference = runCatching { settings.currentQualityPreference() }.getOrNull()
        var attempts = 0
        for (candidate in order(links, preference)) {
            if (attempts >= MAX_RESOLVE_ATTEMPTS) break
            attempts++
            val result = try {
                hosts.resolve(candidate.host, candidate.url)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.d(error, "Stream: %s gagal di-resolve", candidate.host.label)
                continue
            }
            if (result is HostResolveResult.Success) {
                Timber.i(
                    "Stream: %s %s via %s",
                    candidate.resolution,
                    candidate.format.label,
                    candidate.host.label,
                )
                return Playback(
                    url = result.directUrl,
                    headers = result.headers,
                    host = candidate.host,
                    resolution = candidate.resolution,
                )
            }
        }
        return null
    }

    private data class Candidate(
        val format: VideoFormat,
        val resolution: String,
        val host: Host,
        val url: String,
    )

    private fun order(links: DownloadLinks, preference: QualityPreference?): List<Candidate> {
        val candidates = mutableListOf<Candidate>()
        for ((format, resolutions) in links.data) {
            for ((resolution, hosts) in resolutions) {
                for ((host, url) in hosts) {
                    if (!STREAMABLE_HOSTS.contains(host)) continue
                    candidates += Candidate(format, resolution, host, url)
                }
            }
        }
        return candidates.sortedWith(
            compareBy<Candidate> { rank(it, preference) }
                .thenBy { resolutionRank(it.resolution) }
                .thenBy { formatRank(it.format) },
        )
    }

    /** Lower is better: the saved preference first, then a familiar resolution/host. */
    private fun rank(candidate: Candidate, preference: QualityPreference?): Int {
        if (preference == null) return PREFERENCE_NONE
        val sameResolution = candidate.resolution == preference.resolution
        val sameHost = candidate.host == preference.host
        val sameFormat = candidate.format == preference.format
        return when {
            sameFormat && sameResolution && sameHost -> 0
            sameResolution && sameHost -> 1
            sameResolution && sameFormat -> 2
            sameResolution -> 3
            sameHost -> 4
            else -> PREFERENCE_NONE
        }
    }

    private fun resolutionRank(resolution: String): Int =
        when (resolution) {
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
        const val MAX_RESOLVE_ATTEMPTS = 4
        const val PREFERENCE_NONE = 5

        /** MEGA files are encrypted; PikPak and Transfer.it have no resolver at all. */
        val STREAMABLE_HOSTS: Set<Host> = Host.entries
            .filter { it.isDownloadable && it != Host.MEGA }
            .toSet()
    }
}
