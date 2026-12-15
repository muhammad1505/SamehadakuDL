package app.samehadaku.dl.core

/**
 * Bounds for the poster cache shared by every screen.
 *
 * A process-wide bitmap cache used to grow for as long as the app stayed alive:
 * every poster ever opened was kept twice (image URL + slug alias) until Android
 * killed the process. The memory budget keeps the working set small, while the
 * decode cap stops a large legacy cache file from being expanded to full size.
 */
object CoverImagePolicy {
    /** Largest edge of a decoded poster; cards render well below this at 3x. */
    const val MAX_DIMENSION = 512

    /** Total bytes the in-memory poster LruCache may hold, aliases included. */
    const val MEMORY_CACHE_BYTES = 24 * 1024 * 1024

    /** Failed poster keys remembered to avoid re-requesting them right away. */
    const val MAX_MISSES = 512

    fun sampleSize(
        width: Int,
        height: Int,
        maxDimension: Int = MAX_DIMENSION,
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sample = 1L
        val cap = maxDimension.toLong()
        while (width.toLong() > cap * sample || height.toLong() > cap * sample) {
            if (sample >= Int.MAX_VALUE / 2L) break
            sample *= 2L
        }
        return sample.toInt()
    }
}
