package app.samehadaku.dl.core

/** Rules for the cached weekly release schedule shown on the Jadwal screen. */
object ReleaseSchedulePolicy {

    /**
     * A cached schedule is shown immediately while a fresh copy is fetched in the
     * background. After a week the data is too old to display without a warning,
     * so it is ignored and the screen waits for the network again.
     */
    const val cacheMaxAgeMs = 7L * 24L * 60L * 60L * 1000L

    /** Allows for a small clock adjustment between saving and reading the cache. */
    const val clockToleranceMs = 5L * 60L * 1000L

    fun isCacheUsable(savedAt: Long, now: Long): Boolean =
        savedAt > 0L &&
            savedAt <= now + clockToleranceMs &&
            now - savedAt <= cacheMaxAgeMs
}
