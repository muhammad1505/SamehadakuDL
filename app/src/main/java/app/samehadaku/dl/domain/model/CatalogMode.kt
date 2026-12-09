package app.samehadaku.dl.domain.model

/**
 * Home catalog tabs. Both feeds live on Kuramanime and use the same card markup,
 * so only the list URL changes between them.
 */
enum class CatalogMode(
    val label: String,
    val heading: String,
    val description: String,
    val path: String,
) {
    LATEST(
        label = "Anime Terbaru",
        heading = "Anime Terbaru",
        description = "Episode yang baru tayang",
        path = "/quick/ongoing?order_by=updated",
    ),
    POPULAR(
        label = "Anime Populer",
        heading = "Anime Populer",
        description = "Paling banyak ditonton",
        path = "/anime?order_by=most_viewed",
    ),
}
