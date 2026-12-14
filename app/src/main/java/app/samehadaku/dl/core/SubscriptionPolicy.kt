package app.samehadaku.dl.core

/**
 * Pure rules for the optional automatic unsubscribe of a finished anime.
 *
 * A subscription only counts as finished when the user set how many episodes the
 * anime will have, every one of them has been downloaded, and the folder holds
 * no episode file anymore. That last check means the user already watched the
 * episodes and Smart Storage removed them, so nothing is lost by stopping the
 * follow.
 */
object SubscriptionPolicy {

    fun normalizeTotalEpisodes(totalEpisodes: Int): Int = totalEpisodes.coerceIn(0, 5000)

    fun isFinished(
        totalEpisodes: Int,
        lastEpisode: Int,
        remainingFiles: Int,
    ): Boolean {
        val total = normalizeTotalEpisodes(totalEpisodes)
        if (total <= 0) return false
        if (lastEpisode < total) return false
        return remainingFiles <= 0
    }

    /** Short label used in the subscription list, e.g. `Ep 7/12`. */
    fun progressLabel(lastEpisode: Int, totalEpisodes: Int): String {
        val total = normalizeTotalEpisodes(totalEpisodes)
        return if (total <= 0) "Ep $lastEpisode" else "Ep $lastEpisode/$total"
    }
}
