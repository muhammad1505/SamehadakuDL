package app.samehadaku.dl.domain.model

/**
 * Where an episode can be watched without downloading it.
 *
 * [playUrl] is what the in-app web player opens: the site's own embed when the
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
)
