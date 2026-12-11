package app.samehadaku.dl.data.parser

import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.TargetLink
import app.samehadaku.dl.domain.model.VideoFormat

/**
 * Pure-Kotlin port of find_target_links()/find_target_link().
 */
object HostSelector {

    fun findTargets(
        links: DownloadLinks,
        format: String,
        resolution: String,
        preferredHost: String,
    ): List<TargetLink> {
        val preferred = mutableListOf<TargetLink>()
        val others = mutableListOf<TargetLink>()
        val seen = linkedSetOf<String>()

        for ((formatKey, resolutions) in links.data) {
            if (!formatKey.label.contains(format, ignoreCase = true)) continue
            for ((resolutionKey, hosts) in resolutions) {
                if (!resolutionKey.contains(resolution, ignoreCase = true)) continue
                for ((host, url) in hosts) {
                    if (!seen.add(url)) continue
                    val target = TargetLink(host, url)
                    if (host.label.contains(preferredHost, ignoreCase = true)) {
                        preferred.add(target)
                    } else {
                        others.add(target)
                    }
                }
            }
        }
        return preferred + others
    }

    /** True when any format of [links] publishes [resolution]. */
    fun resolutionAvailable(links: DownloadLinks, resolution: String): Boolean =
        links.data.values.any { resolutions ->
            resolutions.keys.any { it.equals(resolution, ignoreCase = true) }
        }

    fun findFirst(
        links: DownloadLinks,
        format: String,
        resolution: String,
        preferredHost: String,
    ): String? = findTargets(links, format, resolution, preferredHost).firstOrNull()?.url

    /**
     * Every quality candidate in the order the user expects:
     *  1. the configured format,
     *  2. MKV at the same resolution,
     *  3. MP4 at the same resolution,
     *  4. any remaining format at the same resolution.
     *
     * The resolution never changes here. A configured 480p download must not silently
     * become 720p just because another host offers it. Within each format the preferred
     * host is tried first, then the other hosts for that same quality.
     */
    fun findCandidates(
        links: DownloadLinks,
        format: VideoFormat,
        resolution: String,
        preferredHost: Host,
    ): List<Selection> {
        val order = linkedSetOf(format).apply {
            add(VideoFormat.MKV)
            add(VideoFormat.MP4)
            add(VideoFormat.X265)
            addAll(links.formats())
        }
        return order.mapNotNull { candidateFormat ->
            val entry = links.data[candidateFormat]
                ?.entries
                ?.firstOrNull { it.key.equals(resolution, ignoreCase = true) }
                ?: return@mapNotNull null
            if (entry.value.isEmpty()) return@mapNotNull null
            Selection(
                format = candidateFormat,
                resolution = entry.key,
                targets = orderedTargets(entry.value, preferredHost),
                adjusted = candidateFormat != format,
            )
        }
    }

    /**
     * Quality used when the user has not locked a format/resolution yet, so automatic
     * downloads do not fall back to whatever the site happens to list first:
     * X265 480p, then MKV 480p, then MP4 480p. When nothing publishes 480p the next
     * resolution above it is used (lowest first), and 360p stays the last resort.
     */
    fun bestAvailable(links: DownloadLinks, preferredHost: Host): Selection? {
        fun entry(format: VideoFormat, resolution: String): Map.Entry<String, Map<Host, String>>? =
            links.data[format]
                ?.entries
                ?.firstOrNull { it.key.equals(resolution, ignoreCase = true) }
                ?.takeIf { it.value.isNotEmpty() }

        for ((format, resolution) in PREFERRED_QUALITIES) {
            val found = entry(format, resolution) ?: continue
            return Selection(
                format = format,
                resolution = found.key,
                targets = orderedTargets(found.value, preferredHost, downloadableOnly = true),
                adjusted = false,
            )
        }

        fun numberOf(value: String): Int = value.filter(Char::isDigit).toIntOrNull() ?: 0
        val published = links.data.values.flatMap { it.keys }.distinct()
        val higher = published.filter { numberOf(it) > 480 }.sortedBy(::numberOf)
        val rest = published
            .filter { it !in higher && it != LOWEST_RESOLUTION && numberOf(it) != 480 }
            .sortedByDescending(::numberOf)
        val orderedResolutions = higher + rest + published.filter { it == LOWEST_RESOLUTION }
        val formatOrder = PREFERRED_QUALITIES.map { it.first } + links.formats()

        for (candidateResolution in orderedResolutions) {
            for (candidateFormat in formatOrder) {
                val hosts = links.data[candidateFormat]
                    ?.entries
                    ?.firstOrNull { it.key.equals(candidateResolution, ignoreCase = true) }
                    ?.value
                    ?.takeIf { it.isNotEmpty() }
                    ?: continue
                return Selection(
                    format = candidateFormat,
                    resolution = candidateResolution,
                    targets = orderedTargets(hosts, preferredHost, downloadableOnly = true),
                    adjusted = true,
                )
            }
        }
        return null
    }

    /** First candidate from [findCandidates], kept for callers that only need one. */
    fun findBestTargets(
        links: DownloadLinks,
        format: VideoFormat,
        resolution: String,
        preferredHost: Host,
    ): Selection? = findCandidates(links, format, resolution, preferredHost).firstOrNull()

    private fun orderedTargets(
        hosts: Map<Host, String>,
        preferredHost: Host,
        downloadableOnly: Boolean = false,
    ): List<TargetLink> {
        val usable = if (downloadableOnly) {
            hosts.filterKeys { host -> host.isDownloadable }.ifEmpty { hosts }
        } else {
            hosts
        }
        return usable.entries
            .sortedBy { entry -> if (entry.key == preferredHost) 0 else 1 }
            .map { entry -> TargetLink(entry.key, entry.value) }
    }

    data class Selection(
        val format: VideoFormat,
        val resolution: String,
        val targets: List<TargetLink>,
        /** True when the configured format was not available at this resolution. */
        val adjusted: Boolean,
    )

    /**
     * Fallback when the requested resolution is published by no format at all.
     *
     * Resolution is chosen before format: a higher resolution is preferred over a
     * lower one (480p -> 720p -> 1080p), then lower resolutions from the highest
     * down, and 360p only as the very last resort because of its poor picture.
     * Within the chosen resolution the configured format comes first, then MKV, MP4.
     */
    fun findNearestTargets(
        links: DownloadLinks,
        format: VideoFormat,
        resolution: String,
        preferredHost: Host,
    ): NearestTargets? {
        val requested = resolution.filter(Char::isDigit).toIntOrNull() ?: 0
        fun numberOf(value: String): Int = value.filter(Char::isDigit).toIntOrNull() ?: 0
        val formatOrder = linkedSetOf<VideoFormat>().apply {
            add(format)
            add(VideoFormat.MKV)
            add(VideoFormat.MP4)
            addAll(links.formats())
        }

        val published = links.data.values.flatMap { it.keys }.distinct()
        val ordered = published
            .filter { it != LOWEST_RESOLUTION && numberOf(it) >= requested }
            .sortedBy(::numberOf) +
            published
                .filter { it != LOWEST_RESOLUTION && numberOf(it) < requested }
                .sortedByDescending(::numberOf) +
            published.filter { it == LOWEST_RESOLUTION }

        for (candidateResolution in ordered) {
            for (candidateFormat in formatOrder) {
                val hosts = links.data[candidateFormat]
                    ?.entries
                    ?.firstOrNull { it.key.equals(candidateResolution, ignoreCase = true) }
                    ?.value
                    ?: continue
                if (hosts.isEmpty()) continue
                return NearestTargets(
                    format = candidateFormat,
                    resolution = candidateResolution,
                    targets = orderedTargets(hosts, preferredHost),
                )
            }
        }
        return null
    }

    /**
     * Every candidate to try once all links at [resolution] are dead. The requested
     * resolution is excluded because callers have already tried it. Higher resolutions
     * come first (720p, 1080p, ...), then lower ones from the highest down, with 360p
     * kept as the very last resort. At each resolution the configured format is tried
     * before MKV, MP4, X265, and the remaining formats.
     */
    fun findFallbackCandidates(
        links: DownloadLinks,
        format: VideoFormat,
        resolution: String,
        preferredHost: Host,
    ): List<Selection> {
        val orderedResolutions = fallbackResolutionOrder(
            links.data.values.flatMap { it.keys },
            resolution,
        )
        val formatOrder = linkedSetOf(format).apply {
            add(VideoFormat.MKV)
            add(VideoFormat.MP4)
            add(VideoFormat.X265)
            addAll(links.formats())
        }

        return buildList {
            for (candidateResolution in orderedResolutions) {
                for (candidateFormat in formatOrder) {
                    val entry = links.data[candidateFormat]
                        ?.entries
                        ?.firstOrNull { it.key.equals(candidateResolution, ignoreCase = true) }
                        ?: continue
                    if (entry.value.isEmpty()) continue
                    add(
                        Selection(
                            format = candidateFormat,
                            resolution = entry.key,
                            targets = orderedTargets(entry.value, preferredHost),
                            adjusted = true,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Resolution order shared by the download queue when links come from several
     * mirrors. The requested resolution is skipped, higher ones come first, then
     * lower ones from the highest down, and 360p stays last.
     */
    fun fallbackResolutionOrder(
        resolutions: Collection<String>,
        requestedResolution: String,
    ): List<String> {
        fun numberOf(value: String): Int = value.filter(Char::isDigit).toIntOrNull() ?: 0
        val requested = numberOf(requestedResolution)
        val published = resolutions.distinct()
        return published
            .filter { numberOf(it) > requested }
            .sortedBy(::numberOf) +
            published
                .filter { it != LOWEST_RESOLUTION && numberOf(it) < requested }
                .sortedByDescending(::numberOf) +
            published.filter { it == LOWEST_RESOLUTION && numberOf(it) != requested }
    }

    data class NearestTargets(
        val format: VideoFormat,
        val resolution: String,
        val targets: List<TargetLink>,
    )

    /** Download order when nothing was picked manually. */
    private val PREFERRED_QUALITIES = listOf(
        VideoFormat.X265 to "480p",
        VideoFormat.MKV to "480p",
        VideoFormat.MP4 to "480p",
    )

    /** Only tried when nothing better exists; picture quality is visibly worse. */
    private const val LOWEST_RESOLUTION = "360p"
}
