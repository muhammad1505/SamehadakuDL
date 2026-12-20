package app.samehadaku.dl.domain.model

/**
 * An anime the user follows. [lastEpisode] is the highest episode that has been
 * downloaded successfully (or was set manually), so "Lanjutkan" only fetches
 * episodes newer than that.
 */
data class Subscription(
    val name: String,
    val animeUrl: String,
    val slug: String,
    val lastEpisode: Int,
    /** Site-reported or manually entered episode total. 0 means unknown. */
    val totalEpisodes: Int = 0,
    /** True only after the site reports completion or the user confirms a total. */
    val seriesFinished: Boolean = false,
    /** Episode numbers successfully downloaded, kept to avoid treating gaps as complete. */
    val downloadedEpisodes: Set<Int> = emptySet(),
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    /** Site this anime page belongs to, derived from the stored URL. */
    val site: SourceSite
        get() = SourceSite.fromUrl(animeUrl)
}

/** Format/resolution/host the user picked last; reused for later downloads. */
data class QualityPreference(
    val format: VideoFormat,
    val resolution: String,
    val host: Host,
)
