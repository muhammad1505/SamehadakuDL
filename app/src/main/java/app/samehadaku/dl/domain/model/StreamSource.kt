package app.samehadaku.dl.domain.model

/**
 * Where an episode can be watched without downloading it.
 *
 * [hosts] are the download-host links the site lists for the episode; each one is a
 * real video file once its host resolver runs, so the player screen lets the user pick
 * a server instead of guessing one.
 *
 * [playUrl] is the site's own embed when the episode page exposes one, used only when
 * no host can be played. [pageUrl] is always the episode page, used for
 * "buka di browser".
 */
data class StreamSource(
    val playUrl: String,
    val pageUrl: String,
    val embedded: Boolean,
    val hosts: List<StreamHostLink> = emptyList(),
) {
    val hasHosts: Boolean get() = hosts.isNotEmpty()
}

/** One playable candidate: a download host, its quality, and the page that hosts it. */
data class StreamHostLink(
    val host: Host,
    val format: VideoFormat,
    val resolution: String,
    val url: String,
) {
    val label: String get() = "${host.label} • $resolution ${format.label}"
}
