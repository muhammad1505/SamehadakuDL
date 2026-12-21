package app.samehadaku.dl.core

/**
 * Pure rules for the optional automatic unsubscribe of a finished anime.
 *
 * A subscription only counts as finished when the site or user confirms completion,
 * every episode has been downloaded, and the folder holds
 * no episode file anymore. That last check means the user already watched the
 * episodes and Smart Storage removed them, so nothing is lost by stopping the
 * follow.
 */
object SubscriptionPolicy {

    fun normalizeTotalEpisodes(totalEpisodes: Int): Int = totalEpisodes.coerceIn(0, 5000)

    /** Parses a numeric episode count from values such as `12`, `12 episode`, or `12 eps`. */
    fun parseTotalEpisodes(value: String?): Int = value
        ?.let { TOTAL_EPISODES.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
        ?.let(::normalizeTotalEpisodes)
        ?: 0

    /** Uses a declared season total; an available-list maximum is a total only after completion. */
    fun detectedTotalEpisodes(
        siteTotal: String?,
        aniListTotal: Int?,
        seriesFinished: Boolean,
        availableEpisodeNumbers: Iterable<Int>,
    ): Int {
        parseTotalEpisodes(siteTotal).takeIf { it > 0 }?.let { return it }
        normalizeTotalEpisodes(aniListTotal ?: 0).takeIf { it > 0 }?.let { return it }
        if (!seriesFinished) return 0
        return availableEpisodeNumbers.asSequence()
            .filter { it > 0 }
            .maxOrNull()
            ?.let(::normalizeTotalEpisodes)
            ?: 0
    }

    /** Counts the distinct numbered episodes the source currently lists. */
    fun availableEpisodeCount(episodeNumbers: Iterable<Int>): Int = episodeNumbers.asSequence()
        .filter { it > 0 }
        .distinct()
        .count()
        .let(::normalizeTotalEpisodes)

    /** Only a clear terminal status may enable automatic unsubscribe from site metadata. */
    fun isCompletedStatus(status: String?): Boolean {
        val value = status.orEmpty().trim().lowercase()
        if (value.isBlank() || NEGATED_COMPLETION.containsMatchIn(value)) return false
        return COMPLETION.containsMatchIn(value)
    }

    /**
     * Keeps known totals when fresh metadata is missing and keeps a manually
     * confirmed total even when a site later reports a different number.
     */
    fun mergeTotalEpisodes(
        existingTotal: Int,
        detectedTotal: Int,
        existingFinished: Boolean,
    ): Int {
        val existing = normalizeTotalEpisodes(existingTotal)
        val detected = normalizeTotalEpisodes(detectedTotal)
        if (existingFinished && existing > 0) return existing
        return detected.takeIf { it > 0 } ?: existing
    }

    /**
     * Old records only kept the highest downloaded episode, which was understood as
     * every episode through that number. New records keep exact completed numbers.
     */
    fun normalizeDownloadedEpisodes(episodes: Iterable<Int>?, lastEpisode: Int): Set<Int> {
        if (episodes == null) return episodeRange(lastEpisode)
        return episodes.filter { it in 1..MAX_TRACKED_EPISODE }.toSet()
    }

    fun hasAllEpisodes(totalEpisodes: Int, downloadedEpisodes: Set<Int>): Boolean {
        val total = normalizeTotalEpisodes(totalEpisodes)
        if (total <= 0) return false
        return (1..total).all { it in downloadedEpisodes }
    }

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

    private val TOTAL_EPISODES = Regex("\\b(\\d{1,4})\\b")
    private val NEGATED_COMPLETION = Regex(
        "\\b(?:belum|tidak|bukan|not|never|incomplete|unfinished)\\b",
    )
    private val COMPLETION = Regex("\\b(?:tamat|selesai|complete|completed|finished|ended)\\b")

    private fun episodeRange(lastEpisode: Int): Set<Int> =
        (1..lastEpisode.coerceIn(0, MAX_TRACKED_EPISODE)).toSet()

    private const val MAX_TRACKED_EPISODE = 5000
}
