package app.samehadaku.dl.domain.model

/**
 * Where an episode can be watched without downloading it.
 *
 * [directUrl] is a real video file from one of the download hosts the app already
 * supports (Pixeldrain, kDrive, Google Drive, ...), resolved through the same
 * [app.samehadaku.dl.data.host.HostResolverRegistry] the downloader uses. When it is
 * present the player runs natively instead of a WebView.
 * [playUrl] is the fallback the web player opens: the site's own embed when the
 * episode page exposes one, otherwise the episode page itself (Kuramanime renders
 * the player with hls.js, so the page has to run to play at all).
 * [pageUrl] is always the episode page, used for "buka di browser".
 * [embedded] tells the player whether [playUrl] is a bare embed (cleaner, no site
 * chrome) or the full page.
 */
data class StreamSource(
    val playUrl: String,
    val pageUrl: String,
    val embedded: Boolean,
    val directUrl: String? = null,
    val directHeaders: Map<String, String> = emptyMap(),
    val hostLabel: String? = null,
)
