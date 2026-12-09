package app.samehadaku.dl.domain.model

/**
 * Home catalog tabs. Each mode names the matching list on both sites; the
 * repository merges them so Samehadaku and Kuramanime appear side by side.
 */
enum class CatalogMode(
    val label: String,
    val heading: String,
    val description: String,
    val kuramanimePath: String,
    val samehadakuOrder: String,
) {
    LATEST(
        label = "Anime Terbaru",
        heading = "Anime Terbaru",
        description = "Episode yang baru tayang",
        kuramanimePath = "/quick/ongoing?order_by=updated",
        samehadakuOrder = "update",
    ),
    POPULAR(
        label = "Anime Populer",
        heading = "Anime Populer",
        description = "Paling banyak ditonton",
        kuramanimePath = "/anime?order_by=most_viewed",
        samehadakuOrder = "popular",
    ),
}
