package app.samehadaku.dl.domain.model

/** One anime card produced by a site-wide search (Samehadaku or Kuramanime). */
data class AnimeSearchResult(
    val title: String,
    val url: String,
    val slug: String,
    val type: String? = null,
    val episodeLabel: String? = null,
    /** Poster already present in the card; avoids re-reading the anime page for a cover. */
    val imageUrl: String? = null,
    /** Site that produced this card, shown so mixed results stay distinguishable. */
    val source: String? = null,
)
