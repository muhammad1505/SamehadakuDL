package app.samehadaku.dl.domain.model

/**
 * Newest episodes of an anime, read without walking the whole episode history.
 * [hasMore] tells the caller that older episodes exist and can be read next.
 */
data class EpisodePreview(
    val episodes: List<Episode>,
    val hasMore: Boolean,
)
