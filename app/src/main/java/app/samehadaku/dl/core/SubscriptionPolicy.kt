package app.samehadaku.dl.core

import kotlin.math.floor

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
        availableEpisodeNumbers: Iterable<Double>,
    ): Int {
        parseTotalEpisodes(siteTotal).takeIf { it > 0 }?.let { return it }
        normalizeTotalEpisodes(aniListTotal ?: 0).takeIf { it > 0 }?.let { return it }
        if (!seriesFinished) return 0
        return availableEpisodeNumbers.asSequence()
            .filter { it > 0.0 && it.isFinite() }
            .maxOrNull()
            ?.let { floor(it).toInt() }
            ?.let(::normalizeTotalEpisodes)
            ?: 0
    }

    /** Counts the distinct numbered episodes the source currently lists. */
    fun availableEpisodeCount(episodeNumbers: Iterable<Double>): Int = episodeNumbers.asSequence()
        .filter { it > 0.0 && it.isFinite() }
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
     * every episode through that number. New records keep exact completed numbers,
     * including fractional specials such as `12.5`.
     */
    fun normalizeDownloadedEpisodes(episodes: Iterable<Double>?, lastEpisode: Double): Set<Double> {
        if (episodes == null) return EpisodeNumbers.through(lastEpisode)
        return episodes
            .filter { it.isFinite() && it >= 1.0 && it <= EpisodeNumbers.MAX_TRACKED }
            .toSet()
    }

    fun hasAllEpisodes(totalEpisodes: Int, downloadedEpisodes: Set<Double>): Boolean {
        val total = normalizeTotalEpisodes(totalEpisodes)
        if (total <= 0) return false
        return (1..total).all { it.toDouble() in downloadedEpisodes }
    }

    fun isFinished(
        totalEpisodes: Int,
        lastEpisode: Double,
        remainingFiles: Int,
    ): Boolean {
        val total = normalizeTotalEpisodes(totalEpisodes)
        if (total <= 0) return false
        if (!lastEpisode.isFinite() || lastEpisode < total.toDouble()) return false
        return remainingFiles <= 0
    }

    /** Short label used in the subscription list, e.g. `Ep 7/12` or `Ep 12.5/12`. */
    fun progressLabel(lastEpisode: Double, totalEpisodes: Int): String {
        val total = normalizeTotalEpisodes(totalEpisodes)
        val label = EpisodeNumbers.format(lastEpisode)
        return if (total <= 0) "Ep $label" else "Ep $label/$total"
    }

    private val TOTAL_EPISODES = Regex("\\b(\\d{1,4})\\b")
    private val NEGATED_COMPLETION = Regex(
        "\\b(?:belum|tidak|bukan|not|never|incomplete|unfinished)\\b",
    )
    private val COMPLETION = Regex("\\b(?:tamat|selesai|complete|completed|finished|ended)\\b")
}
